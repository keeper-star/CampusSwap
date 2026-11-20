package com.campusswap.mapper;

import com.campusswap.entity.User;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * <p>
 * 用户 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface UserMapper extends BaseMapper<User> {

    @Select("SELECT nickname FROM user WHERE id = #{sellerId}")
    String getUsernameById(Long sellerId);


    @Select("SELECT avatar_url FROM user WHERE id = #{sellerId}")
    String getAvatarUrlById(Long sellerId);

    @Select("SELECT nickname FROM user WHERE id = #{sellerId}")
    String getUserNameByUserId(Long sellerId);
}
