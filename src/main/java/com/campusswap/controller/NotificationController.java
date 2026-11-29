package com.campusswap.controller;


import com.campusswap.utils.Result;
import com.campusswap.service.INotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 站内通知 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    @Autowired
    private INotificationService notificationService;
    /**
     * 获取通知
     * @return
     */
    @GetMapping
    public Result getNotification(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size
            , @RequestParam(required = false) String type, @RequestParam(required = false) Boolean readFlag) {
        return notificationService.getNotification(page, size, type, readFlag);
    }

    /**
     * 获取未读通知数量
     */
    @GetMapping("/unread-count")
    public Result getUnreadCount() {
        return notificationService.getUnreadCount();
    }

    /**
     * 标记单条通知为已读
     */
    @PostMapping("/{notificationId}/read")
    public Result readNotification(@PathVariable Long notificationId) {
        return notificationService.readNotification(notificationId);
    }

    /**
     * 标记所有通知为已读
     */
    @PostMapping("/read-all")
    public Result readAllNotifications() {
        return notificationService.readAllNotifications();
    }

    /**
     * 删除单条通知
    */
    @DeleteMapping("/{notificationId}")
    public Result deleteNotification(@PathVariable Long notificationId) {
        return notificationService.deleteNotification(notificationId);
    }
}