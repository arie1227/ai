package ecsite.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import ecsite.model.User;

@Mapper
public interface UserMapper {

    /** 無ければ null。 */
    User findById(@Param("id") long id);

    User findByEmail(@Param("email") String email);

    boolean existsByEmail(@Param("email") String email);

    void insert(User user);
}
