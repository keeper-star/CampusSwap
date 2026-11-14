package com.campusswap.service;

import com.campusswap.DTO.UpdateUserDTO;
import com.campusswap.DTO.UserLoginDTO;
import com.campusswap.DTO.UserRegisterDTO;
import com.campusswap.Utils.Result;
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
