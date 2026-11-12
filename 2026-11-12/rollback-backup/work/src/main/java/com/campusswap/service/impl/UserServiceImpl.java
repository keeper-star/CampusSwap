package com.campusswap.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.UUID;
import com.campusswap.DTO.UserLoginDTO;
import com.campusswap.DTO.UserRegisterDTO;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.UserLoginVO;
import com.campusswap.VO.UserRegisterVO;
import com.campusswap.entity.User;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IUserService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Generated;
import jakarta.annotation.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.concurrent.TimeUnit;

import static com.campusswap.Utils.RedisConstants.TOKEN_KEY;
import static java.util.concurrent.TimeUnit.HOURS;


/**
 * <p>
 * 用户 服务实现类
 * </p>
 *
 * @author
 * @since 2026-11-11
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 用户登录
     * @param userLoginDTO
     * @return
     */
    @Override
    public Result login(UserLoginDTO userLoginDTO) {

        // 根据学号或昵称从数据库中查询用户是否存在
        User user = this.lambdaQuery().
                eq(User::getStudentNo, userLoginDTO.getStudentNo()).
                or().eq(User::getNickname, userLoginDTO.getNickname()).one();
        if(user == null){
            return Result.fail("用户不存在,请先注册账号");
        }
        String passwordHash = user.getPasswordHash();
        if(!passwordHash.equals(userLoginDTO.getPasswordHash())){
            return Result.fail("密码错误,请重新输入");
        }
        UserLoginVO userLoginVO = new UserLoginVO();
        String token = UUID.randomUUID().toString(true);
        String key = TOKEN_KEY + token;
        stringRedisTemplate.opsForValue().set(key,user.getId().toString(),1,HOURS);
        BeanUtil.copyProperties(user,userLoginVO);
        userLoginVO.setToken(token);
        return Result.ok(userLoginVO);
    }

    /**
     * 用户注册
     */
    @Override
    public Result register(UserRegisterDTO userRegisterDTO) {

        if (this.lambdaQuery().eq(User::getStudentNo, userRegisterDTO.getStudentNo()).one() != null) {
            return Result.fail("学号已被注册");
        }
        if (this.lambdaQuery().eq(User::getNickname, userRegisterDTO.getNickname()).one() != null)
            return Result.fail("昵称已被使用");
        User user = new User();
        UserRegisterVO userRegisterVO = new UserRegisterVO();
        BeanUtil.copyProperties(userRegisterDTO,user);
        this.save(user);
        BeanUtil.copyProperties(user,userRegisterVO);
        String token= UUID.randomUUID().toString(true);
        String key=TOKEN_KEY + token;
        stringRedisTemplate.opsForValue().set(key,user.getId().toString(),1,HOURS);
        userRegisterVO.setToken(token);
        return Result.ok(userRegisterVO);
    }

    /**
     * 用户登出
     */
    @Override
    public Result logout() {
        String token = BaseContext.getToken();
        if (token == null) {
            return Result.fail("未登录,无法登出");
        }
        stringRedisTemplate.delete(TOKEN_KEY + token);
        BaseContext.close();
        return Result.ok();
    }

}
