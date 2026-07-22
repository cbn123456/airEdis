package com.airedis.dao.mapper;

import com.airedis.entity.User;
import org.apache.ibatis.annotations.*;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface UserMapper {

    @Select("SELECT * FROM user WHERE engineer_id = #{engineerId} AND password = #{password} AND is_active = 1")
    User findByEngineerIdAndPassword(@Param("engineerId") String engineerId, @Param("password") String password);

    @Select("SELECT * FROM user WHERE user_id = #{userId}")
    User findById(@Param("userId") Integer userId);

    @Select("SELECT * FROM user ORDER BY user_id")
    List<User> findAll();

    @Insert("INSERT INTO user (real_name, role, engineer_id, password, phone, is_active) " +
            "VALUES (#{realName}, #{role}, #{engineerId}, #{password}, #{phone}, #{isActive})")
    @Options(useGeneratedKeys = true, keyProperty = "userId")
    int insert(User user);

    @Update("UPDATE user SET real_name=#{realName}, role=#{role}, engineer_id=#{engineerId}, " +
            "password=#{password}, phone=#{phone}, is_active=#{isActive} WHERE user_id=#{userId}")
    int update(User user);

    @Delete("DELETE FROM user WHERE user_id = #{userId}")
    int delete(@Param("userId") Integer userId);
}
