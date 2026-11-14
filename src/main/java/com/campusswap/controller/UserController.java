package com.campusswap.controller;


import com.campusswap.DTO.UpdateUserDTO;
import com.campusswap.DTO.UserLoginDTO;
import com.campusswap.DTO.UserRegisterDTO;
import com.campusswap.Utils.Result;
import com.campusswap.service.IUserService;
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
