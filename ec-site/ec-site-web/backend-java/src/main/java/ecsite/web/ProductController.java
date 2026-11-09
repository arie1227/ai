package ecsite.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ecsite.apperr.ApiException;
import ecsite.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;

/** A-05〜A-07：カテゴリ一覧、商品検索、商品詳細。 */
@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    /** A-05 GET /api/categories */
    @GetMapping("/categories")
    public List<ProductService.CategoryView> categories() {
        return products.categories();
    }

    /** A-06 GET /api/products */
    @GetMapping("/products")
    public ProductService.ProductPage search(HttpServletRequest request) {
        Validators.KeywordResult k = Validators.validateKeyword(request.getParameter("keyword"));
        if (!k.error().isEmpty()) {
            throw ApiException.validation(java.util.Map.of("keyword", k.error()));
        }
        return products.search(k.keyword(), request.getParameter("categoryId"), request.getParameter("page"));
    }

    /** A-07 GET /api/products/:id */
    @GetMapping("/products/{id}")
    public ProductService.ProductDetail detail(@PathVariable("id") String rawId) {
        ProductService.ProductDetail p = products.detail(Requests.pathId(rawId));
        if (p == null) {
            throw ApiException.notFound();
        }
        return p;
    }
}
