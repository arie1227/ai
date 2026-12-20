package ecsite.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.databind.ObjectMapper;

import ecsite.apperr.ApiException;
import ecsite.model.CartItem;
import ecsite.model.Product;
import ecsite.service.CartService;
import ecsite.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;

/** A-08〜A-11：カートの参照・追加・数量変更・削除（要ログイン）。 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService carts;
    private final ProductService products;
    private final ObjectMapper mapper;

    public CartController(CartService carts, ProductService products, ObjectMapper mapper) {
        this.carts = carts;
        this.products = products;
        this.mapper = mapper;
    }

    /** A-08 GET /api/cart */
    @GetMapping
    public CartService.CartView cart(HttpServletRequest request) {
        return carts.cart(Requests.requireUser(request).id);
    }

    /** A-09 POST /api/cart/items。SC-02 2.2 の順（商品 404 → 数量 400 → 1商品の上限 → 在庫）で検査する。 */
    @PostMapping("/items")
    public ResponseEntity<Map<String, Integer>> addItem(HttpServletRequest request) {
        long userId = Requests.requireUser(request).id;
        JsonBody body = JsonBody.read(request, mapper);

        Long productId = JsonBody.integer(body.raw("productId"));
        if (productId == null) {
            throw ApiException.notFound();
        }
        Product p = products.findPublished(productId);
        if (p == null) {
            throw ApiException.notFound();
        }
        Long qty = JsonBody.integer(body.raw("quantity"));
        if (!Validators.validQuantity(qty)) {
            throw ApiException.validation(Map.of("quantity", "数量は1〜10の整数で選択してください"));
        }
        int cartQuantity = carts.add(userId, p, qty.intValue());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("cartQuantity", cartQuantity));
    }

    /** A-10 PATCH /api/cart/items/:cartItemId。SC-03 2.2 の順で検査する。 */
    @PatchMapping("/items/{cartItemId}")
    public CartService.CartView updateItem(@PathVariable("cartItemId") String rawId, HttpServletRequest request) {
        long userId = Requests.requireUser(request).id;
        CartItem item = findItem(userId, rawId);
        JsonBody body = JsonBody.read(request, mapper);
        Long qty = JsonBody.integer(body.raw("quantity"));
        if (!Validators.validQuantity(qty)) {
            throw ApiException.validation(Map.of("quantity", Validators.MSG_QUANTITY_RANGE));
        }
        return carts.updateQuantity(userId, item, qty.intValue());
    }

    /** A-11 DELETE /api/cart/items/:cartItemId */
    @DeleteMapping("/items/{cartItemId}")
    public CartService.CartView deleteItem(@PathVariable("cartItemId") String rawId, HttpServletRequest request) {
        long userId = Requests.requireUser(request).id;
        return carts.delete(userId, findItem(userId, rawId));
    }

    /** ユーザーのカート明細。無ければ 404。 */
    private CartItem findItem(long userId, String rawId) {
        CartItem item = carts.findItem(userId, Requests.pathId(rawId));
        if (item == null) {
            throw ApiException.notFound();
        }
        return item;
    }
}
