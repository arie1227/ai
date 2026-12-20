package ecsite.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import ecsite.model.CartItem;

@Mapper
public interface CartMapper {

    List<CartItem> listByUser(@Param("userId") long userId);

    int sumQuantity(@Param("userId") long userId);

    CartItem findByIdAndUser(@Param("id") long id, @Param("userId") long userId);

    CartItem findByUserAndProduct(@Param("userId") long userId, @Param("productId") long productId);

    void insert(CartItem item);

    void updateQuantity(@Param("id") long id, @Param("quantity") int quantity);

    void delete(@Param("id") long id);

    void deleteByUser(@Param("userId") long userId);
}
