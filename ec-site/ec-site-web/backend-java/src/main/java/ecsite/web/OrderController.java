package ecsite.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;

import ecsite.apperr.ApiException;
import ecsite.service.OrderService;
import ecsite.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;

/** A-12〜A-14：注文画面、注文確定、注文確認（要ログイン）。 */
@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orders;
    private final ObjectMapper mapper;

    public OrderController(OrderService orders, ObjectMapper mapper) {
        this.orders = orders;
        this.mapper = mapper;
    }

    /** A-12 GET /api/checkout */
    @GetMapping("/checkout")
    public OrderService.CheckoutView checkout(HttpServletRequest request) {
        return orders.checkout(Requests.requireUser(request).id);
    }

    /** A-13 POST /api/orders。先に入力を検証し、カートの検査（409）は入力が正しいときだけ行う。 */
    @PostMapping("/orders")
    public ResponseEntity<Map<String, String>> createOrder(HttpServletRequest request) {
        long userId = Requests.requireUser(request).id;
        JsonBody body = JsonBody.read(request, mapper);
        // 型の誤りによる 400 は、入力チェックより先に出す（Go 版のバインドと同じ）
        String addressIdRaw = body.string("addressId");
        JsonBody newAddress = body.object("newAddress");
        String paymentMethodRaw = body.string("paymentMethod");
        String[] na = new String[7];
        String[] names = { "recipientName", "postalCode", "prefecture", "city", "addressLine", "building",
                "phoneNumber" };
        if (newAddress != null) {
            for (int i = 0; i < names.length; i++) {
                na[i] = newAddress.string(names[i]);
            }
        }

        Validators.FieldErrors fe = new Validators.FieldErrors();
        String paymentMethod = Validators.trim(paymentMethodRaw);
        boolean useNewAddress = false;
        long addressId = 0;
        OrderService.NewAddressInput newAddressInput = null;

        String addressIdTrimmed = Validators.trim(addressIdRaw);
        if (addressIdTrimmed.isEmpty()) {
            fe.add("addressId", "配送先を選択してください");
        } else if (addressIdTrimmed.equals("new")) {
            useNewAddress = true;
            for (int i = 0; i < na.length; i++) {
                if (na[i] == null) {
                    na[i] = "";
                }
            }
            newAddressInput = Validators.validateNewAddress(na[0], na[1], na[2], na[3], na[4], na[5], na[6], fe);
        } else {
            Long id = ProductService.parseLong(addressIdTrimmed);
            boolean owned = false;
            if (id != null && id > 0) {
                owned = orders.addressBelongsTo(userId, id);
            }
            if (!owned) {
                fe.add("addressId", "配送先を選択してください");
            }
            addressId = id == null ? 0 : id;
        }

        if (!Validators.validPaymentMethod(paymentMethod)) {
            fe.add("paymentMethod", "支払方法を選択してください");
        }
        if (!fe.isEmpty()) {
            throw ApiException.validation(fe.toMap());
        }

        String orderNumber = orders.placeOrder(userId,
                new OrderService.PlaceOrderInput(useNewAddress, addressId, newAddressInput, paymentMethod));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("orderNumber", orderNumber));
    }

    /** A-14 GET /api/orders/:orderNumber */
    @GetMapping("/orders/{orderNumber}")
    public OrderService.OrderView order(@PathVariable("orderNumber") String orderNumber, HttpServletRequest request) {
        OrderService.OrderView view = orders.order(Requests.requireUser(request).id, orderNumber);
        if (view == null) {
            throw ApiException.notFound();
        }
        return view;
    }
}
