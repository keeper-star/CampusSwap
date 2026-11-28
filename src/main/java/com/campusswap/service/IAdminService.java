package com.campusswap.service;

import com.campusswap.DTO.AuditItemDto;
import com.campusswap.DTO.BanUserDto;
import com.campusswap.DTO.HandleReportDto;
import com.campusswap.DTO.UnbanUserDto;
import com.campusswap.Utils.Result;

/**
 * <p>
 * 管理模块 服务类
 * </p>
 */
public interface IAdminService {

    /**
     * 待审核商品队列
     */
    Result getPendingItems(Integer page, Integer size);

    /**
     * 审核商品
     */
    Result auditItem(Long id, AuditItemDto dto);

    /**
     * 举报处理队列
     */
    Result getReports(String status, Integer page, Integer size);

    /**
     * 处理举报
     */
    Result handleReport(Long id, HandleReportDto dto);

    /**
     * 用户列表
     */
    Result getUsers(String keyword, String status, Integer page, Integer size);

    /**
     * 封禁用户
     */
    Result banUser(Long id, BanUserDto dto);

    /**
     * 解封用户
     */
    Result unbanUser(Long id, UnbanUserDto dto);
}
