package com.campusswap.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 配置OSS客户端
 */
@Configuration
public class OssConfig {

    @Value("${spring.oss.endpoint}")
    private String endpoint;

    @Value("${spring.oss.access-key-id}")
    private String accessKeyId;

    @Value("${spring.oss.access-key-secret}")
    private String accessKeySecret;

    private OSS ossClient;

    @Bean
    public OSS ossClient() {
        this.ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        return this.ossClient;
    }

    @PreDestroy
    public void shutdown() {
        if (ossClient != null) {
            ossClient.shutdown();
        }
    }
}