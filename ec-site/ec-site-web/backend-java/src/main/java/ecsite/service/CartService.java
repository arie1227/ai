package ecsite.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ecsite.apperr.ApiException;
import ecsite.mapper.CartMapper;
import ecsite.model.CartItem;
import ecsite.model.Product;

@Service
public class CartService {

    /** CartItemView.problem の値（A-08）。 */
    public static final String PROBLEM_UNPUBLISHED = "UNPUBLISHED";
    public static final String PROBLEM_OUT_OF_STOCK = "OUT_OF_STOCK";
    public static final String PROBLEM_INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";

    private final CartMapper carts;

    public CartService(CartMapper carts) {
        this.carts = carts;
    }

    public record CartItemView(long cartItemId, long productId, String productName, String imageUrl, int unitPrice,
            int quantity, int subtotal, boolean published, String problem, Integer stockQuantity) {
    }

    public record CartView(List<CartItemView> items, int totalQuantity, int subtotalAmount, boolean purchasable) {
    }

    /** 購入できない理由。購入できるなら null。 */
    public static String itemProblem(Product p, int quantity) {
        if (!p.isPublished) {
            return PROBLEM_UNPUBLISHED;
        }
        if (p.stockQuantity == 0) {
            return PROBLEM_OUT_OF_STOCK;
        }
        if (p.stockQuantity < quantity) {
            return PROBLEM_INSUFFICIENT_STOCK;
        }
        return null;
    }

    public static CartView buildCartView(List<CartItem> items) {
        List<CartItemView> views = new ArrayList<>(items.size());
        boolean purchasable = !items.isEmpty();
        int totalQuantity = 0;
        int subtotalAmount = 0;
        for (CartItem it : items) {
            Product p = it.product;
            int subtotal = p.price * it.quantity;
            String problem = itemProblem(p, it.quantity);
            Integer stock = null;
            if (problem != null) {
                purchasable = false;
                if (PROBLEM_INSUFFICIENT_STOCK.equals(problem)) {
                    stock = p.stockQuantity;
                }
            }
            views.add(new CartItemView(it.id, p.id, p.name, p.imageUrl, p.price, it.quantity, subtotal,
                    p.isPublished, problem, stock));
            totalQuantity += it.quantity;
            subtotalAmount += subtotal;
        }
        return new CartView(views, totalQuantity, subtotalAmount, purchasable);
    }

    public CartView cart(long userId) {
        return buildCartView(carts.listByUser(userId));
    }

    /** 公開中の商品 p を数量 quantity（検証済み 1〜10）でカートに追加し、カート内の合計数量を返す（A-09）。 */
    @Transactional
    public int add(long userId, Product p, int quantity) {
        CartItem existing = carts.findByUserAndProduct(userId, p.id);
        int inCart = existing == null ? 0 : existing.quantity;
        int total = inCart + quantity;
        if (total > ProductService.MAX_QUANTITY_PER_ITEM) {
            throw new ApiException(400, "CART_QUANTITY_LIMIT",
                    "1商品あたりの数量は10点までです（カート内: " + inCart + "点）");
        }
        if (total > p.stockQuantity) {
            throw new ApiException(400, "INSUFFICIENT_STOCK",
                    "在庫が不足しているためカートに追加できません（カート内: " + inCart + "点）");
        }
        if (existing != null) {
            carts.updateQuantity(existing.id, total);
        } else {
            CartItem item = new CartItem();
            item.userId = userId;
            item.productId = p.id;
            item.quantity = quantity;
            carts.insert(item);
        }
        return carts.sumQuantity(userId);
    }

    /** ユーザーのカート明細。無ければ null。 */
    public CartItem findItem(long userId, long cartItemId) {
        return carts.findByIdAndUser(cartItemId, userId);
    }

    /** 数量を変更する（A-10）。quantity は検証済み。 */
    public CartView updateQuantity(long userId, CartItem item, int quantity) {
        if (!item.product.isPublished) {
            throw new ApiException(400, "PRODUCT_UNPUBLISHED", "この商品は現在購入できません");
        }
        if (quantity > item.product.stockQuantity) {
            throw new ApiException(400, "INSUFFICIENT_STOCK",
                    "在庫が不足しています（在庫: " + item.product.stockQuantity + "点）");
        }
        carts.updateQuantity(item.id, quantity);
        return cart(userId);
    }

    public CartView delete(long userId, CartItem item) {
        carts.delete(item.id);
        return cart(userId);
    }
}
