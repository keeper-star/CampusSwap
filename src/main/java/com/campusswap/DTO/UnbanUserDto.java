package com.campusswap.dto;

import lombok.Data;

/**
 * 解封用户请求体
 * reason: 解封说明（可选）
 */
@Data
public class UnbanUserDto {

    private String reason;
}
