package com.campusswap.config;

import com.campusswap.Utils.UserInterceptor;
import com.campusswap.Utils.UserTokenFlush;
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
    public void addInterceptors(InterceptorRegistry registry) {

        registry.addInterceptor(userTokenFlush)
                .addPathPatterns("/**");

        registry.addInterceptor(userInterceptor)
                .excludePathPatterns("/api/v1/auth/register", "/api/v1/auth/login"
                        ,"/api/v1/categories","/api/v1/commodities","/api/v1/commodities/{id}",
                        "/api/v1/commodities/{id}/reviews","/api/v1/users/{userId}","/api/v1/users/{userId}/reviews");
    }

}
