package com.campusswap.service;

import com.campusswap.utils.Result;
import com.campusswap.entity.Notification;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 站内通知 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface INotificationService extends IService<Notification> {

    /**
     * 获取通知
     * @param page
     * @param size
     * @param type
     * @param readFlag
     * @return
     */
    Result getNotification(Integer page, Integer size, String type, Boolean readFlag);

    /**
     * 获取未读通知数量
     * @return
     */
    Result getUnreadCount();

    /**
     * 标记单条通知为已读
     * @param notificationId
     * @return
     */
    Result readNotification(Long notificationId);

    /**
     * 标记所有通知为已读
     * @return
     */
    Result readAllNotifications();

    /**
     * 删除单条通知
     * @param notificationId
     * @return
     */
    Result deleteNotification(Long notificationId);
}