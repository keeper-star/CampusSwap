package com.campusswap.config;

import com.campusswap.utils.UserInterceptor;
import com.campusswap.utils.UserTokenFlush;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class JwtInterceptorConfig implements WebMvcConfigurer {

    @Autowired
    private UserTokenFlush userTokenFlush;

    @Autowired
    private UserInterceptor userInterceptor;

    /** Swagger UI / OpenAPI 文档资源，与业务路径无重叠，可匿名访问 */
    private static final String[] SWAGGER_PATHS = {
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/v3/api-docs",
            "/swagger-resources/**",
            "/webjars/**"
    };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 先解析并校验 token，把 userId / token 写入 BaseContext
        registry.addInterceptor(userTokenFlush)
                .addPathPatterns("/**")
                .excludePathPatterns(SWAGGER_PATHS);

        // 公开接口由 UserInterceptor 按「路径 + HTTP 方法」精确判定。
        // 不能用 excludePathPatterns：它只按路径排除，不区分方法，
        // 会把 GET /commodities 与 POST /commodities 一起放行，导致匿名发布商品。
        // 此处仅排除 Swagger 文档路径（与业务路径无重叠），安全判定逻辑保持不变。
        registry.addInterceptor(userInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(SWAGGER_PATHS);
    }

}