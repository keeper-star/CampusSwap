package com.campusswap.config;

import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.JwtUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 解析 Authorization: Bearer <JWT>，把 userId 写入 BaseContext。
 * 公开接口允许匿名访问；其余接口无 token / token 失效时返回 40101。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Resource
    private JwtUtils jwtUtils;

    @Resource
    private ObjectMapper objectMapper;

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    /** 无需登录即可访问的 (method, pattern) 组合；method 为 * 表示任意方法。 */
    private static final String[][] PUBLIC_RULES = {
            {"POST", "/auth/login"},
            {"POST", "/auth/register"},
            {"POST", "/auth/logout"},
            {"GET", "/categories"},
            {"GET", "/commodities"},
            {"GET", "/commodities/*"},
            {"GET", "/commodities/*/reviews"},
            {"GET", "/users/*"},
            {"GET", "/users/*/reviews"},
            {"GET", "/imgs/**"},
            {"*", "/error"},
    };

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7).trim();
        } else {
            token = null;
        }
        Long userId = jwtUtils.parseUserId(token);
        BaseContext.saveUserId(userId);
        BaseContext.saveToken(token);

        if (isPublic(request) || userId != null) {
            return true;
        }
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 40101);
        body.put("message", "未登录或 Token 失效");
        body.put("data", null);
        response.getWriter().write(objectMapper.writeValueAsString(body));
        return false;
    }

    private boolean isPublic(HttpServletRequest request) {
        String path = request.getServletPath();
        String method = request.getMethod();
        // /users/me 需要登录，不能被 /users/* 放行
        if ("GET".equals(method) && "/users/me".equals(path)) {
            return false;
        }
        for (String[] rule : PUBLIC_RULES) {
            if (("*".equals(rule[0]) || rule[0].equals(method)) && MATCHER.match(rule[1], path)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        BaseContext.close();
    }
}
