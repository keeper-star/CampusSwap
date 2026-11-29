package com.campusswap.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 他人主页可公开的信息：不含 token、手机号，学号做掩码
 */
@Data
public class OtherUserInfoVo {

    private Long id;

    private String nickname;

    private String avatarUrl;

    private String campus;

    private String bio;

    private Integer creditScore;

    /** 学号（脱敏后，如 2021****1234） */
    private String studentNo;

    private LocalDateTime createdAt;

    /** 在售商品数（按该用户作为卖家统计） */
    private Long onSaleCount;

    /** 已完成订单数（按该用户作为卖家统计） */
    private Long soldCount;
}
