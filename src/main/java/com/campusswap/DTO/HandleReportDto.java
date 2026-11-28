package com.campusswap.DTO;

import lombok.Data;

/**
 * 处理举报请求体
 * status: ACCEPTED 受理 / REJECTED 驳回
 * handleAction: NONE / WARN / TAKE_DOWN / MUTE / BAN
 * handleNote: 处理说明
 */
@Data
public class HandleReportDto {

    private String status;

    private String handleAction;

    private String handleNote;
}
