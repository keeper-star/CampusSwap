package com.campusswap.Utils;

import com.campusswap.entity.User;
import com.campusswap.mapper.UserMapper;

/**
 * 当前登录用户快捷访问。
 */
public final class Auths {

    private Auths() {
    }

    public static Long id() {
        return BaseContext.getUserId();
    }

    public static Long requireId() {
        Long id = BaseContext.getUserId();
        if (id == null) {
            throw BizException.unauthorized("未登录或 Token 失效");
        }
        return id;
    }

    public static User requireUser(UserMapper mapper) {
        User u = mapper.selectById(requireId());
        if (u == null) {
            throw BizException.unauthorized("用户不存在");
        }
        return u;
    }

    public static void requireAdmin(User u) {
        if (!"ADMIN".equals(u.getRole()) && !"SUPER_ADMIN".equals(u.getRole())) {
            throw BizException.forbidden("无权限执行该操作");
        }
    }
}
