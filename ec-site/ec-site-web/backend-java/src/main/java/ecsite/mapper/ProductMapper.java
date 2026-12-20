package ecsite.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import ecsite.model.Category;
import ecsite.model.Product;

@Mapper
public interface ProductMapper {

    List<Category> listCategories();

    /** pattern は LIKE のエスケープ済み（%…%）。null ならキーワード条件なし。 */
    long count(@Param("pattern") String pattern, @Param("categoryId") Long categoryId);

    List<Product> list(@Param("pattern") String pattern, @Param("categoryId") Long categoryId,
            @Param("offset") int offset, @Param("limit") int limit);

    /** 公開中の商品（カテゴリ名つき）。無い・非公開なら null。 */
    Product findPublished(@Param("id") long id);

    /** version による楽観ロックで在庫を減らし、更新行数を返す（0 は他の取引が先に更新）。 */
    int decrementStock(@Param("id") long id, @Param("quantity") int quantity, @Param("version") int version,
            @Param("now") LocalDateTime now);
}
