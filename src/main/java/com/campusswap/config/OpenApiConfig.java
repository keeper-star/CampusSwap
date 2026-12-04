package com.campusswap.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI 3 / Swagger UI 配置。
 *
 * <p>访问地址：http://localhost:8080/api/v1/swagger-ui/index.html
 * （context-path 为 /api/v1，因此 server 也配置为 /api/v1，
 * 保证「Try it out」发起的请求带正确的前缀）。</p>
 */
@Configuration
public class OpenApiConfig {

    /** Bearer 认证方案名，需与 SecurityRequirement 中的 key 一致 */
    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI campusSwapOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CampusSwap 校园二手交易平台服务")
                        .description("校园二手交易平台后端 REST API。除登录、注册、商品浏览等公开接口外，"
                                + "其余接口需在 Authorize 中填入登录返回的 JWT（Bearer）后调用。")
                        .version("v1"))
                .servers(List.of(new Server().url("/api/v1").description("本地 / 默认部署")))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .name("Authorization")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("填入登录接口返回的 token，无需手动加 Bearer 前缀")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
