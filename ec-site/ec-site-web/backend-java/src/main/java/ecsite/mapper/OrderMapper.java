package ecsite.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import ecsite.model.Order;
import ecsite.model.OrderItem;

@Mapper
public interface OrderMapper {

    boolean existsByOrderNumber(@Param("orderNumber") String orderNumber);

    void insert(Order order);

    void insertItem(OrderItem item);

    /** 明細（items）つき。無ければ null。 */
    Order findByNumberAndUser(@Param("orderNumber") String orderNumber, @Param("userId") long userId);
}
