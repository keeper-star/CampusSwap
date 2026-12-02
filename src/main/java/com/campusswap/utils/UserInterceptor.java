package com.campusswap.utils;

import cn.hutool.json.JSONUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;
import java.util.Set;

/**
 * 登录态拦截器。
 *
 * 公开接口在这里按「路径 + HTTP 方法」判定，而不是用 excludePathPatterns：
 * 后者只按路径排除，不区分方法，会把 GET /commodities 与 POST /commodities
 * 一并放行，造成匿名发布 / 修改 / 删除商品。
 */
@Component
public class UserInterceptor implements HandlerInterceptor {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /** 匿名可调用的接口：仅登录、注册（且仅 POST） */
    private static final Set<String> PUBLIC_POST_PATHS = Set.of("/auth/login", "/auth/register");

    /** 匿名可读的接口：仅 GET，浏览分类 / 商品 / 用户主页 / 评价 */
    private static final List<String> PUBLIC_GET_PATTERNS = List.of(
            "/categories",
            "/commodities",
            "/commodities/*",
            "/commodities/*/reviews",
            "/users/*",
            "/users/*/reviews");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (isPublic(request)) {
            return true;
        }
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(JSONUtil.toJsonStr(Result.fail("请先登录")));
            return false;
        }
        return true;
    }

    /**
     * 是否为无需登录的请求。
     * requestURI 带 context-path（/api/v1），这里先剥掉再和模式匹配。
     */
    private boolean isPublic(HttpServletRequest request) {
        String method = request.getMethod();
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length()) : uri;

        // 预检请求不携带业务数据，交给 Spring MVC 默认处理即可
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        // /users/me/** 属于个人数据，必须登录，避免被 /users/* 误放行
        if (path.startsWith("/users/me")) {
            return false;
        }
        if ("POST".equalsIgnoreCase(method)) {
            return PUBLIC_POST_PATHS.contains(path);
        }
        if ("GET".equalsIgnoreCase(method)) {
            return PUBLIC_GET_PATTERNS.stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
        }
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        BaseContext.close();
    }
}
