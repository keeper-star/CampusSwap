package com.campusswap;

import io.swagger.annotations.Api;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * CampusSwap 校园二手交易平台启动类。
 */
@EnableScheduling
@SpringBootApplication
@Api(tags = "校园二手交易平台服务")
@MapperScan("com.campusswap.mapper")
public class CampusSwapApplication {
    public static void main(String[] args) {
        SpringApplication.run(CampusSwapApplication.class, args);
    }
}
