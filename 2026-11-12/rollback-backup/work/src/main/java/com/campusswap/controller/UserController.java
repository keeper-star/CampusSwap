package com.campusswap.controller;


import cn.hutool.core.bean.BeanUtil;
import com.campusswap.DTO.UserLoginDTO;
import com.campusswap.DTO.UserRegisterDTO;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.UserRegisterVO;
import com.campusswap.entity.User;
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
     * 获取当前登录用户信息
     */
    @GetMapping("/users/me")
    public Result getUserInfo() {
        Long userId = BaseContext.getUserId();
        User user = userService.getById(userId);
        if(user == null){
            return Result.fail("用户不存在");
        }
        UserRegisterVO userRegisterVO = new UserRegisterVO();
        BeanUtil.copyProperties(user, userRegisterVO);
        return Result.ok(userRegisterVO);
    }
}
