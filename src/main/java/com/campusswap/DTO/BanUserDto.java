package com.campusswap.DTO;

import lombok.Data;

/**
 * 封禁用户请求体
 * reason: 封禁原因（必填）
 * durationDays: 封禁天数；不传表示永久
 */
@Data
public class BanUserDto {

    private String reason;

    private Integer durationDays;
}
