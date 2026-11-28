package com.campusswap.service;

import com.campusswap.entity.AdminLog;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 管理操作审计日志 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IAdminLogService extends IService<AdminLog> {

    /**
     * 写入一条管理审计日志
     * @param action 动作，如 AUDIT_ITEM/BAN_USER/HANDLE_REPORT
     * @param targetType 目标类型：ITEM/USER/MESSAGE/REPORT/CATEGORY
     * @param targetId 目标 ID
     * @param detail 操作详情快照
     */
    void record(String action, String targetType, Long targetId, String detail);
}
