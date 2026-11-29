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
    public void addInterceptors(InterceptorRegistry registry) {

        registry.addInterceptor(userTokenFlush)
                .addPathPatterns("/**");

        registry.addInterceptor(userInterceptor)
                .excludePathPatterns("/auth/register", "/auth/login",
                        "/categories", "/commodities", "/commodities/{id}",
                        "/commodities/{id}/reviews", "/users/{userId}", "/users/{userId}/reviews");
    }

}