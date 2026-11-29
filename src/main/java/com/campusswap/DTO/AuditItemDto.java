package com.campusswap.dto;

import lombok.Data;

/**
 * 审核商品请求体
 * action: APPROVE 通过 / REJECT 驳回
 * reason: 驳回原因（action=REJECT 时必填）
 */
@Data
public class AuditItemDto {

    private String action;

    private String reason;
}
