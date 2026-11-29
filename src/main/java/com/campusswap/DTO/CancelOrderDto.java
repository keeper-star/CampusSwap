package com.campusswap.dto;

import lombok.Data;

/**
 * 取消订单请求体
 */
@Data
public class CancelOrderDto {
    private String reason;
}
