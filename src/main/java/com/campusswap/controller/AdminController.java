package com.campusswap.controller;

import com.campusswap.DTO.AuditItemDto;
import com.campusswap.DTO.BanUserDto;
import com.campusswap.DTO.HandleReportDto;
import com.campusswap.DTO.UnbanUserDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.IAdminService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 管理模块 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private IAdminService adminService;

    /**
     * 待审核商品队列
     */
    @GetMapping("/commodities/pending")
    public Result getPendingItems(@RequestParam Integer page, @RequestParam Integer size) {
        return adminService.getPendingItems(page, size);
    }

    /**
     * 审核商品
     */
    @PostMapping("/commodities/{id}/audit")
    public Result auditItem(@PathVariable Long id, @RequestBody AuditItemDto dto) {
        return adminService.auditItem(id, dto);
    }

    /**
     * 举报处理队列
     */
    @GetMapping("/reports")
    public Result getReports(@RequestParam(required = false) String status,
                             @RequestParam Integer page, @RequestParam Integer size) {
        return adminService.getReports(status, page, size);
    }

    /**
     * 处理举报
     */
    @PostMapping("/reports/{id}/handle")
    public Result handleReport(@PathVariable Long id, @RequestBody HandleReportDto dto) {
        return adminService.handleReport(id, dto);
    }

    /**
     * 用户列表
     */
    @GetMapping("/users")
    public Result getUsers(@RequestParam(required = false) String keyword,
                           @RequestParam(required = false) String status,
                           @RequestParam Integer page, @RequestParam Integer size) {
        return adminService.getUsers(keyword, status, page, size);
    }

    /**
     * 封禁用户
     */
    @PostMapping("/users/{id}/ban")
    public Result banUser(@PathVariable Long id, @RequestBody BanUserDto dto) {
        return adminService.banUser(id, dto);
    }

    /**
     * 解封用户
     */
    @PostMapping("/users/{id}/unban")
    public Result unbanUser(@PathVariable Long id, @RequestBody UnbanUserDto dto) {
        return adminService.unbanUser(id, dto);
    }
}
