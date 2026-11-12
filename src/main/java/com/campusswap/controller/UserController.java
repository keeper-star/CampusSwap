package com.campusswap.controller;


import com.campusswap.DTO.UserLoginDTO;
import com.campusswap.DTO.UserRegisterDTO;
import com.campusswap.Utils.Result;
import com.campusswap.service.IUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 用户 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/user")
public class UserController {

    @Autowired
    private IUserService userService;

    /**
     * 用户登录
     * @return
     */
    @PostMapping("/auth/login")
    public Result login(@RequestBody UserLoginDTO userLoginDTO) {
        return  userService.login(userLoginDTO);
    }

    /**
     * 用户注册
     */
    @PostMapping("/auth/register")
    public Result register(@RequestBody UserRegisterDTO userRegisterDTO) {
        return userService.register(userRegisterDTO);
    }
}
