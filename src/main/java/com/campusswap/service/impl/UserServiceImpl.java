package com.campusswap.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.campusswap.dto.UpdateUserDTO;
import com.campusswap.dto.UserLoginDTO;
import com.campusswap.dto.UserRegisterDTO;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.JwtUtil;
import com.campusswap.utils.Result;
import com.campusswap.vo.*;
import com.campusswap.entity.User;
import com.campusswap.entity.Item;
import com.campusswap.entity.TradeOrder;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IUserService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static com.campusswap.utils.RedisConstants.*;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;
import static java.util.concurrent.TimeUnit.MINUTES;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private JwtUtil jwtUtil;

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private TradeOrderMapper tradeOrderMapper;

    /** 密码哈希器：注册入库、登录校验、历史明文透明升级共用 */
    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    /** 连续登录失败次数阈值，达到后锁定 */
    private static final int MAX_LOGIN_FAIL_COUNT = 5;
    /** 登录锁定时长（分钟） */
    private static final long LOGIN_LOCK_MINUTES = 15L;

    /**
     * 用户登录
     * @param userLoginDTO
     * @return
     */
    @Override
    public Result login(UserLoginDTO userLoginDTO) {
        String nickname = userLoginDTO.getNickname();
        String studentNo = userLoginDTO.getStudentNo();
        User user = null;

        // ① Redis 优先：nickname / studentNo 两个 key 都试
        if (nickname != null && !nickname.isEmpty()) {
            String userJson = stringRedisTemplate.opsForValue().get(USER_KEY + "nick:" + nickname);
            if (userJson != null && !userJson.isEmpty()) {
                user = JSONUtil.toBean(userJson, User.class);
            }
        }
        if (user == null && studentNo != null && !studentNo.isEmpty()) {
            String userJson = stringRedisTemplate.opsForValue().get(USER_KEY + "no:" + studentNo);
            if (userJson != null && !userJson.isEmpty()) {
                user = JSONUtil.toBean(userJson, User.class);
            }
        }
        // ② Redis miss → DB 查询兜底：先按学号精确查，再按昵称查，避免 OR + one() 多结果异常
        if (user == null) {
            boolean hasNick = nickname != null && !nickname.trim().isEmpty();
            boolean hasNo = studentNo != null && !studentNo.trim().isEmpty();
            if (!hasNick && !hasNo) {
                return Result.fail("昵称或学号不能为空");
            }
            if (hasNo) {
                user = this.lambdaQuery().eq(User::getStudentNo, studentNo.trim()).one();
            }
            if (user == null && hasNick) {
                user = this.lambdaQuery().eq(User::getNickname, nickname.trim()).one();
            }
        }
        return doLogin(user, userLoginDTO);
    }

    /**
     * 用户注册
     * @param userRegisterDTO
     * @return
     */
    @Transactional
    @Override
    public Result register(UserRegisterDTO userRegisterDTO) {
        if (userRegisterDTO == null) {
            return Result.fail("请求参数不能为空");
        }
        String studentNo = userRegisterDTO.getStudentNo() == null ? "" : userRegisterDTO.getStudentNo().trim();
        String nickname = userRegisterDTO.getNickname() == null ? "" : userRegisterDTO.getNickname().trim();
        String password = userRegisterDTO.getPasswordHash() == null ? "" : userRegisterDTO.getPasswordHash();
        if (studentNo.isEmpty() || nickname.isEmpty() || password.isEmpty()) {
            return Result.fail("学号、昵称、密码不能为空");
        }
        if (studentNo.length() > 20) {
            return Result.fail("学号长度不能超过 20 位");
        }
        if (nickname.length() > 20) {
            return Result.fail("昵称长度不能超过 20 个字符");
        }
        if (password.length() < 8 || password.length() > 32) {
            return Result.fail("密码长度需为 8~32 位");
        }
        if (this.lambdaQuery().eq(User::getStudentNo, studentNo).one() != null) {
            return Result.fail("学号已被注册");
        }
        if (this.lambdaQuery().eq(User::getNickname, nickname).one() != null) {
            return Result.fail("昵称已被使用");
        }
        User user = new User();
        BeanUtil.copyProperties(userRegisterDTO, user);
        user.setStudentNo(studentNo);
        user.setNickname(nickname);
        // 密码统一以 BCrypt 哈希入库，不再保存明文
        user.setPasswordHash(PASSWORD_ENCODER.encode(password));
        this.save(user);

        // 签发 JWT 并写入 Redis 白名单（登出/封禁可即时撤销）
        String token = jwtUtil.issue(user.getId());
        cacheUser(user);

        UserRegisterVO vo = new UserRegisterVO();
        BeanUtils.copyProperties(user, vo);
        vo.setToken(token);
        return Result.ok(vo);
    }

    /**
     * 用户登出
     * @return
     */
    @Override
    public Result logout() {
        String token = BaseContext.getToken();
        if (token == null) {
            return Result.fail("未登录,无法登出");
        }
        Long userId = BaseContext.getUserId();
        User user = this.getById(userId);
        if (user != null) {
            // 登出只清缓存，不再写库（最后登录时间在登录成功时记录）
            evictUserCache(user);
        } else {
            stringRedisTemplate.delete(USER_KEY + userId);
        }
        // 删除 JWT 白名单，令牌立即失效
        jwtUtil.revoke(token);
        BaseContext.close();
        return Result.ok();
    }
    /**
     * 获取用户信息
     * @return
     */

    @Override
    public Result getUserInfo() {
        Long userId = BaseContext.getUserId();
        User user = getUserFromCacheOrDb(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        UserInfoVo vo = new UserInfoVo();
        BeanUtils.copyProperties(user, vo);
        return Result.ok(vo);
    }
    /**
     * 更新用户信息
     * @param updateUserDTO
     * @return
     */

    @Transactional
    @Override
    public Result updateUserInfo(UpdateUserDTO updateUserDTO) {
        Long userId = BaseContext.getUserId();
        User oldUser = this.lambdaQuery().eq(User::getId, userId).one();
        if (oldUser == null) {
            return Result.fail("用户不存在");
        }
        String newNickname = updateUserDTO.getNickname();
        if (newNickname == null || newNickname.isEmpty()) {
            return Result.fail("昵称不能为空");
        }
        Long count = this.lambdaQuery().eq(User::getNickname, newNickname)
                .ne(User::getId, userId)
                .count();
        if (count > 0) {
            return Result.fail("昵称已存在");
        }
        boolean updateSuccess = this.lambdaUpdate()
                .set(User::getNickname, newNickname)
                .set(User::getAvatarUrl, updateUserDTO.getAvatar())
                .set(User::getBio, updateUserDTO.getBio())
                .set(User::getCampus, updateUserDTO.getCampus())
                .eq(User::getId, userId)
                .update();
        if (!updateSuccess) {
            return Result.fail("修改失败");
        }
        //   事务提交后执行，确保缓存更新
        afterCommit(() -> {
                    evictUserCache(oldUser);
        });
        User updatedUser = this.getById(userId);
        UpdateUserInfoVo vo = new UpdateUserInfoVo();
        BeanUtils.copyProperties(updatedUser, vo);
        return Result.ok(vo);
    }
    /**
     * 获取其他用户信息
     * @param userId
     * @return
     */

    @Override
    public Result getOtherUserInfo(Long userId) {
        User user = getUserFromCacheOrDb(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        OtherUserInfoVo vo = new OtherUserInfoVo();
        vo.setId(user.getId());
        vo.setNickname(user.getNickname());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setCampus(user.getCampus());
        vo.setBio(user.getBio());
        vo.setCreditScore(user.getCreditScore());
        vo.setCreatedAt(user.getCreatedAt());
        // 学号脱敏、手机号不下发、不下发 token
        vo.setStudentNo(maskStudentNo(user.getStudentNo()));
        // 按该用户作为卖家统计在售商品数与已完成订单数
        vo.setOnSaleCount(itemMapper.selectCount(new LambdaQueryWrapper<Item>()
                .eq(Item::getSellerId, userId)
                .eq(Item::getStatus, "ON_SALE")));
        vo.setSoldCount(tradeOrderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getSellerId, userId)
                .eq(TradeOrder::getStatus, "COMPLETED")));
        return Result.ok(vo);
    }

    /**
     * 处理用户登录逻辑
     * @param user
     * @param userLoginDTO
     * @return
     */
    private Result doLogin(User user, UserLoginDTO userLoginDTO) {
        if (user == null) {
            return Result.fail("用户不存在,请先注册账号");
        }
        // 封禁状态与锁定状态以数据库为准：Redis 用户缓存里可能仍是封禁前的旧数据
        User fresh = this.getById(user.getId());
        if (fresh == null) {
            return Result.fail("用户不存在,请先注册账号");
        }
        // 15 分钟锁定窗口内的登录直接拒绝，不再校验密码
        if (fresh.getLockedUntil() != null && fresh.getLockedUntil().isAfter(LocalDateTime.now())) {
            return Result.fail("密码错误次数过多，账号已锁定，请 15 分钟后再试");
        }
        if (!passwordMatches(userLoginDTO.getPasswordHash(), fresh)) {
            int failCount = (fresh.getLoginFailCount() == null ? 0 : fresh.getLoginFailCount()) + 1;
            var failUpdate = this.lambdaUpdate().eq(User::getId, fresh.getId());
            if (failCount >= MAX_LOGIN_FAIL_COUNT) {
                // 连续失败达到阈值：锁定 15 分钟并重置计数
                failUpdate.set(User::getLoginFailCount, 0)
                        .set(User::getLockedUntil, LocalDateTime.now().plusMinutes(LOGIN_LOCK_MINUTES));
            } else {
                failUpdate.set(User::getLoginFailCount, failCount);
            }
            failUpdate.update();
            evictUserCache(fresh);
            if (failCount >= MAX_LOGIN_FAIL_COUNT) {
                return Result.fail("密码错误次数过多，账号锁定 15 分钟");
            }
            return Result.fail("密码错误,请重新输入");
        }
        if ("BANNED".equals(fresh.getStatus())) {
            return Result.fail("账号已被封禁，请联系管理员");
        }
        if ("DELETED".equals(fresh.getStatus())) {
            return Result.fail("账号已注销");
        }
        // 登录成功：清零失败计数、清除锁定并记录最后登录时间
        LocalDateTime now = LocalDateTime.now();
        this.lambdaUpdate().eq(User::getId, fresh.getId())
                .set(User::getLoginFailCount, 0)
                .set(User::getLockedUntil, null)
                .set(User::getLastLoginAt, now)
                .update();
        fresh.setLoginFailCount(0);
        fresh.setLockedUntil(null);
        fresh.setLastLoginAt(now);
        // 先清旧缓存（昵称/学号 key 可能指向旧对象），再缓存数据库最新对象
        evictUserCache(fresh);
        String token = jwtUtil.issue(fresh.getId());
        cacheUser(fresh);
        UserLoginVO vo = new UserLoginVO();
        BeanUtils.copyProperties(fresh, vo);
        vo.setToken(token);
        return Result.ok(vo);
    }

    /**
     * 校验密码：BCrypt 直接匹配；历史明文匹配成功后透明升级为 BCrypt
     */
    private boolean passwordMatches(String rawPassword, User user) {
        if (rawPassword == null || user.getPasswordHash() == null) {
            return false;
        }
        String stored = user.getPasswordHash();
        if (stored.startsWith("$2a$") || stored.startsWith("$2b$") || stored.startsWith("$2y$")) {
            return PASSWORD_ENCODER.matches(rawPassword, stored);
        }
        if (!stored.equals(rawPassword)) {
            return false;
        }
        // 历史明文账号：登录成功后顺手升级为 BCrypt，避免继续以明文保存
        String encoded = PASSWORD_ENCODER.encode(rawPassword);
        this.lambdaUpdate().eq(User::getId, user.getId())
                .set(User::getPasswordHash, encoded).update();
        user.setPasswordHash(encoded);
        evictUserCache(user);
        return true;
    }

    /**
     * 学号脱敏：保留前 4 位与后 4 位
     */
    private String maskStudentNo(String studentNo) {
        if (studentNo == null) {
            return null;
        }
        int len = studentNo.length();
        if (len <= 4) {
            return "****";
        }
        if (len <= 8) {
            return studentNo.substring(0, 2) + "****";
        }
        return studentNo.substring(0, 4) + "****" + studentNo.substring(len - 4);
    }

    /**
     * 将用户信息缓存到Redis中
     * @param user
     */
    private void cacheUser(User user) {
        String json = JSONUtil.toJsonStr(user);
        stringRedisTemplate.opsForValue().set(
                USER_KEY + user.getId(), json, TOKEN_TIME, MINUTES);
        if (user.getNickname() != null) {
            stringRedisTemplate.opsForValue().set(
                    USER_KEY + "nick:" + user.getNickname(), json, TOKEN_TIME, MINUTES);
        }
        if (user.getStudentNo() != null) {
            stringRedisTemplate.opsForValue().set(
                    USER_KEY + "no:" + user.getStudentNo(), json, TOKEN_TIME, MINUTES);
        }
    }

    /**
     * 从Redis中删除用户信息
     * @param user
     */
    private void evictUserCache(User user) {
        stringRedisTemplate.delete(USER_KEY + user.getId());
        if (user.getNickname() != null) {
            stringRedisTemplate.delete(USER_KEY + "nick:" + user.getNickname());
        }
        if (user.getStudentNo() != null) {
            stringRedisTemplate.delete(USER_KEY + "no:" + user.getStudentNo());
        }
    }
    /**
     * 从Redis中获取用户信息，如果不存在则从数据库中获取
     * @param userId
     * @return
     */
    private User getUserFromCacheOrDb(Long userId) {
        String userJson = stringRedisTemplate.opsForValue().get(USER_KEY + userId);
        if (userJson != null && !userJson.isEmpty()) {
            return JSONUtil.toBean(userJson, User.class);
        }
        User user = this.getById(userId);
        if (user != null) {
            cacheUser(user);
        }
        return user;
    }
}