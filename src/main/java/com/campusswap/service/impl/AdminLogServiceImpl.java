package com.campusswap.service.impl;

import com.campusswap.utils.BaseContext;
import com.campusswap.entity.AdminLog;
import com.campusswap.mapper.AdminLogMapper;
import com.campusswap.service.IAdminLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * <p>
 * 管理操作审计日志 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
@Tag(name = "管理操作审计日志服务")
public class AdminLogServiceImpl extends ServiceImpl<AdminLogMapper, AdminLog> implements IAdminLogService {


    /**
     * 记录管理操作日志
     * @param action 动作，如 AUDIT_ITEM/BAN_USER/HANDLE_REPORT
     * @param targetType 目标类型：ITEM/USER/MESSAGE/REPORT/CATEGORY
     * @param targetId 目标 ID
     * @param detail 操作详情快照
     */
    @Override
    public void record(String action, String targetType, Long targetId, String detail) {
        AdminLog log = new AdminLog();
        log.setAdminId(BaseContext.getUserId());
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        // detail 列是 MySQL JSON 类型，必须存入合法 JSON 字符串
        if (detail == null) {
            log.setDetail(null);
        } else {
            String escaped = detail.replace("\\", "\\\\").replace("\"", "\\\"");
            log.setDetail("\"" + escaped + "\"");
        }
        log.setDeleted(false);
        log.setCreatedAt(LocalDateTime.now());
        log.setUpdatedAt(LocalDateTime.now());
        this.save(log);
    }
}