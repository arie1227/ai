package ecsite.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import ecsite.model.Address;

@Mapper
public interface AddressMapper {

    List<Address> listByUser(@Param("userId") long userId);

    Address findByIdAndUser(@Param("id") long id, @Param("userId") long userId);

    boolean hasDefault(@Param("userId") long userId);

    void insert(Address address);
}
