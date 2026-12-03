package com.campusswap.controller;


import com.campusswap.dto.UpdateUserDTO;
import com.campusswap.dto.UserLoginDTO;
import com.campusswap.dto.UserRegisterDTO;
import com.campusswap.utils.Result;
import com.campusswap.service.IUserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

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
    public Result login(@Valid @RequestBody UserLoginDTO userLoginDTO) {
        return  userService.login(userLoginDTO);
    }

    /**
     * 用户注册
     */
    @PostMapping("/auth/register")
    public Result register(@Valid @RequestBody UserRegisterDTO userRegisterDTO) {
        return userService.register(userRegisterDTO);
    }

    /**
     * 用户登出
     */
    @PostMapping("/auth/logout")
    public Result logout() {
        return userService.logout();
    }

    /**
     * 获取当前用户信息
     */
    @GetMapping("/user/me")
    public Result getUserInfo() {
        return userService.getUserInfo();
    }

    /**
     * 修改用户信息
     */
    @PutMapping("/user/me")
    public Result updateUserInfo(@RequestBody UpdateUserDTO updateUserDTO) {
        return userService.updateUserInfo(updateUserDTO);
    }

    /**
     * 查看他人公开信息
     */
    @GetMapping("/users/{userId}")
    public Result getOtherUserInfo(@PathVariable("userId") Long userId) {
        return userService.getOtherUserInfo(userId);
    }
}