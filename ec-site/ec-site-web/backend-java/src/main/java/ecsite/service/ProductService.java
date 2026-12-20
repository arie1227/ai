package ecsite.service;

import java.util.List;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import ecsite.mapper.ProductMapper;
import ecsite.model.Product;

@Service
public class ProductService {

    public static final int PAGE_SIZE = 20;
    public static final int MAX_QUANTITY_PER_ITEM = 10;

    private static final Pattern INTEGER = Pattern.compile("[+-]?[0-9]+");

    private final ProductMapper products;

    public ProductService(ProductMapper products) {
        this.products = products;
    }

    public record CategoryView(long id, String name) {
    }

    public List<CategoryView> categories() {
        return products.listCategories().stream().map(c -> new CategoryView(c.id, c.name)).toList();
    }

    public record ProductSummary(long id, String name, int price, String imageUrl, boolean inStock) {
    }

    public record ProductPage(List<ProductSummary> items, long totalCount, int page, int totalPages) {
    }

    /** SC-01 の商品検索。keyword は trim・検証済み。categoryIdRaw と pageRaw は生のクエリ値で、不正な値は正規化する。 */
    public ProductPage search(String keyword, String categoryIdRaw, String pageRaw) {
        String pattern = keyword.isEmpty() ? null : "%" + escapeLike(keyword) + "%";
        Long categoryId = parseCategoryId(categoryIdRaw);

        long total = products.count(pattern, categoryId);
        int totalPages = (int) ((total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = normalizePage(pageRaw, totalPages);

        List<ProductSummary> items = products.list(pattern, categoryId, (page - 1) * PAGE_SIZE, PAGE_SIZE).stream()
                .map(p -> new ProductSummary(p.id, p.name, p.price, p.imageUrl, p.stockQuantity > 0))
                .toList();
        return new ProductPage(items, total, page, totalPages);
    }

    /** 空・数値以外は「指定なし」（null）。存在しないカテゴリ ID もそのまま返す。 */
    public static Long parseCategoryId(String raw) {
        return parseLong(raw);
    }

    /** 未指定・数値以外・1 未満・範囲外のページは 1 にする。 */
    public static int normalizePage(String raw, int totalPages) {
        Long page = parseLong(raw);
        if (page == null || page < 1 || page > totalPages) {
            return 1;
        }
        return page.intValue();
    }

    /** Go の strconv.ParseInt と同じく、半角の符号つき整数だけを受け付ける。 */
    public static Long parseLong(String raw) {
        if (raw == null || !INTEGER.matcher(raw).matches()) {
            return null;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** LIKE のワイルドカード（% _ \）をそのまま一致させるためにエスケープする。 */
    public static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public record ProductDetail(long id, String name, String description, int price, String imageUrl,
            String categoryName, boolean inStock, int maxQuantity) {
    }

    /** 公開中の商品。無い・非公開なら null。 */
    public Product findPublished(long id) {
        return products.findPublished(id);
    }

    public ProductDetail detail(long id) {
        Product p = findPublished(id);
        if (p == null) {
            return null;
        }
        return new ProductDetail(p.id, p.name, p.description, p.price, p.imageUrl, p.categoryName,
                p.stockQuantity > 0, Math.min(p.stockQuantity, MAX_QUANTITY_PER_ITEM));
    }
}
