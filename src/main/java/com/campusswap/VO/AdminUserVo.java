package com.campusswap.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户列表（管理端，含敏感字段）
 */
@Data
public class AdminUserVo {

    private Long id;
    private String studentNo;
    private String nickname;
    private String avatarUrl;
    private String campus;
    private String phone;
    private Integer creditScore;
    private String role;
    private String status;
    private Boolean identityVerified;
    private BigDecimal ratingAvg;
    private Integer ratingCount;
    private Integer soldCount;
    private LocalDateTime createdAt;
}
