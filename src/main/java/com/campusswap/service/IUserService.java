package com.campusswap.service;

import com.campusswap.dto.UpdateUserDTO;
import com.campusswap.dto.UserLoginDTO;
import com.campusswap.dto.UserRegisterDTO;
import com.campusswap.utils.Result;
import com.campusswap.entity.User;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 用户 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IUserService extends IService<User> {

    Result login(UserLoginDTO userDTO);

    Result register(UserRegisterDTO userRegisterDTO);

    Result logout();

    Result getUserInfo();

    Result updateUserInfo(UpdateUserDTO updateUserDTO);

    Result getOtherUserInfo(Long userId);
}