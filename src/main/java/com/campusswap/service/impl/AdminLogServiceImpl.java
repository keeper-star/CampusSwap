package com.campusswap.service.impl;

import com.campusswap.Utils.BaseContext;
import com.campusswap.entity.AdminLog;
import com.campusswap.mapper.AdminLogMapper;
import com.campusswap.service.IAdminLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.swagger.annotations.Api;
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
@Api(tags = "管理操作审计日志服务")
public class AdminLogServiceImpl extends ServiceImpl<AdminLogMapper, AdminLog> implements IAdminLogService {


    @Override
    public void record(String action, String targetType, Long targetId, String detail) {
        AdminLog log = new AdminLog();
        log.setAdminId(BaseContext.getUserId());
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetail(detail);
        log.setDeleted(false);
        log.setCreatedAt(LocalDateTime.now());
        log.setUpdatedAt(LocalDateTime.now());
        this.save(log);
    }
}
