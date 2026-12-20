package ecsite.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ecsite.apperr.ApiException;
import ecsite.mapper.AddressMapper;
import ecsite.mapper.CartMapper;
import ecsite.mapper.OrderMapper;
import ecsite.mapper.ProductMapper;
import ecsite.model.Address;
import ecsite.model.CartItem;
import ecsite.model.Order;
import ecsite.model.OrderItem;
import ecsite.model.Reference;

@Service
public class OrderService {

    public static final int FREE_SHIPPING_THRESHOLD = 5000;
    public static final int SHIPPING_FEE_AMOUNT = 500;
    private static final int ORDER_NUMBER_ATTEMPTS = 3;

    private final CartMapper carts;
    private final ProductMapper products;
    private final AddressMapper addresses;
    private final OrderMapper orders;

    public OrderService(CartMapper carts, ProductMapper products, AddressMapper addresses, OrderMapper orders) {
        this.carts = carts;
        this.products = products;
        this.addresses = addresses;
        this.orders = orders;
    }

    /** 商品合計が 5,000 円以上なら送料無料。 */
    public static int shippingFee(int subtotal) {
        return subtotal >= FREE_SHIPPING_THRESHOLD ? 0 : SHIPPING_FEE_AMOUNT;
    }

    public record LineItemView(String productName, int unitPrice, int quantity, int subtotal) {
    }

    public record AddressView(long id, String recipientName, String postalCode, String prefecture, String city,
            String addressLine, String building, String phoneNumber, boolean isDefault) {
    }

    public record CheckoutView(List<LineItemView> items, int subtotalAmount, int shippingFee, int totalAmount,
            List<AddressView> addresses, List<String> prefectures) {
    }

    /** 購入できるカートの内容を返す。空・購入不可なら 409。 */
    private List<CartItem> checkCart(long userId) {
        List<CartItem> items = carts.listByUser(userId);
        if (items.isEmpty()) {
            throw ApiException.cartEmpty();
        }
        if (!CartService.buildCartView(items).purchasable()) {
            throw ApiException.cartNotPurchasable();
        }
        return items;
    }

    private static List<LineItemView> lineItems(List<CartItem> items) {
        List<LineItemView> views = new ArrayList<>(items.size());
        for (CartItem it : items) {
            views.add(new LineItemView(it.product.name, it.product.price, it.quantity, it.product.price * it.quantity));
        }
        return views;
    }

    /** 注文画面の内容（A-12）。 */
    public CheckoutView checkout(long userId) {
        List<CartItem> items = checkCart(userId);
        CartService.CartView cart = CartService.buildCartView(items);
        int fee = shippingFee(cart.subtotalAmount());
        List<AddressView> addrs = addresses.listByUser(userId).stream()
                .map(a -> new AddressView(a.id, a.recipientName, a.postalCode, a.prefecture, a.city, a.addressLine,
                        a.building, a.phoneNumber, a.isDefault))
                .toList();
        return new CheckoutView(lineItems(items), cart.subtotalAmount(), fee, cart.subtotalAmount() + fee, addrs,
                Reference.PREFECTURES);
    }

    public boolean addressBelongsTo(long userId, long addressId) {
        return addresses.findByIdAndUser(addressId, userId) != null;
    }

    public record NewAddressInput(String recipientName, String postalCode, String prefecture, String city,
            String addressLine, String building, String phoneNumber) {
    }

    /** 入力チェック済みの注文入力。useNewAddress が true なら newAddress、false なら addressId を使う。 */
    public record PlaceOrderInput(boolean useNewAddress, long addressId, NewAddressInput newAddress,
            String paymentMethod) {
    }

    /** 1 トランザクションで注文を確定し、注文番号を返す（SC-04 3.3）。 */
    @Transactional
    public String placeOrder(long userId, PlaceOrderInput in) {
        // 在庫更新・注文日時・注文番号は同じ時刻にそろえる（0 時をまたいでも日付がずれない）
        Instant nowInstant = Instant.now();
        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, Times.JST);
        List<CartItem> items = checkCart(userId);
        int subtotal = CartService.buildCartView(items).subtotalAmount();

        Address addr = shippingAddress(userId, in);

        for (CartItem it : items) {
            if (products.decrementStock(it.productId, it.quantity, it.product.version, now) == 0) {
                throw ApiException.orderConflict();
            }
        }

        int fee = shippingFee(subtotal);
        Order order = new Order();
        order.orderNumber = newOrderNumber(nowInstant);
        order.userId = userId;
        order.status = Order.STATUS_ORDERED;
        order.paymentMethod = in.paymentMethod();
        order.subtotalAmount = subtotal;
        order.shippingFee = fee;
        order.totalAmount = subtotal + fee;
        order.shippingRecipientName = addr.recipientName;
        order.shippingPostalCode = addr.postalCode;
        order.shippingPrefecture = addr.prefecture;
        order.shippingCity = addr.city;
        order.shippingAddressLine = addr.addressLine;
        order.shippingBuilding = addr.building;
        order.shippingPhoneNumber = addr.phoneNumber;
        order.orderedAt = now;
        orders.insert(order);

        for (CartItem it : items) {
            OrderItem oi = new OrderItem();
            oi.orderId = order.id;
            oi.productId = it.productId;
            oi.productName = it.product.name;
            oi.unitPrice = it.product.price;
            oi.quantity = it.quantity;
            oi.subtotal = it.product.price * it.quantity;
            orders.insertItem(oi);
        }
        carts.deleteByUser(userId);
        return order.orderNumber;
    }

    /** 新しい住所を保存する、または選択済みの登録住所を読む。 */
    private Address shippingAddress(long userId, PlaceOrderInput in) {
        if (!in.useNewAddress()) {
            Address addr = addresses.findByIdAndUser(in.addressId(), userId);
            if (addr == null) {
                throw ApiException.validation(Map.of("addressId", "配送先を選択してください"));
            }
            return addr;
        }
        NewAddressInput na = in.newAddress();
        Address addr = new Address();
        addr.userId = userId;
        addr.recipientName = na.recipientName();
        addr.postalCode = na.postalCode();
        addr.prefecture = na.prefecture();
        addr.city = na.city();
        addr.addressLine = na.addressLine();
        addr.building = na.building().isEmpty() ? null : na.building();
        addr.phoneNumber = na.phoneNumber();
        addr.isDefault = !addresses.hasDefault(userId);
        addresses.insert(addr);
        return addr;
    }

    private String newOrderNumber(Instant now) {
        for (int i = 0; i < ORDER_NUMBER_ATTEMPTS; i++) {
            String n = Times.formatOrderNumber(now, ThreadLocalRandom.current().nextInt(1000000));
            if (!orders.existsByOrderNumber(n)) {
                return n;
            }
        }
        throw new IllegalStateException("order number collided " + ORDER_NUMBER_ATTEMPTS + " times");
    }

    public record ShippingView(String recipientName, String postalCode, String prefecture, String city,
            String addressLine, String building, String phoneNumber) {
    }

    public record OrderView(String orderNumber, String orderedAt, String paymentMethod, ShippingView shipping,
            List<LineItemView> items, int subtotalAmount, int shippingFee, int totalAmount) {
    }

    /** ユーザーの注文（A-14）。無ければ null。 */
    public OrderView order(long userId, String orderNumber) {
        Order o = orders.findByNumberAndUser(orderNumber, userId);
        if (o == null) {
            return null;
        }
        List<LineItemView> items = o.items.stream()
                .map(i -> new LineItemView(i.productName, i.unitPrice, i.quantity, i.subtotal))
                .toList();
        return new OrderView(o.orderNumber, Times.asJstRfc3339(o.orderedAt), o.paymentMethod,
                new ShippingView(o.shippingRecipientName, o.shippingPostalCode, o.shippingPrefecture,
                        o.shippingCity, o.shippingAddressLine, o.shippingBuilding, o.shippingPhoneNumber),
                items, o.subtotalAmount, o.shippingFee, o.totalAmount);
    }
}
