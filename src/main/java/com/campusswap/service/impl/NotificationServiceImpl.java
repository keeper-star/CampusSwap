package com.campusswap.service.impl;

import com.campusswap.utils.BaseContext;
import com.campusswap.utils.Result;
import com.campusswap.vo.NotificationVo;
import com.campusswap.entity.Notification;
import com.campusswap.mapper.NotificationMapper;
import com.campusswap.service.INotificationService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * <p>
 * 站内通知 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements INotificationService {


    /**
     * 获取通知
     * @param page
     * @param size
     * @param type
     * @param readFlag
     * @return
     */
    @Override
    public Result getNotification(Integer page, Integer size, String type, Boolean readFlag) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        page=page==null?1:page;
        size=size==null?20:size;
        PageHelper.startPage(page, size);
        Page<Notification> notifications = (Page<Notification>) this.lambdaQuery()
                        .eq(Notification::getUserId, userId)
                        .eq(type != null && !type.isEmpty(), Notification::getType, type)
                        .eq(readFlag != null , Notification::getReadFlag, readFlag)
                        .orderByDesc(Notification::getCreatedAt).list();
        Long total = notifications.getTotal();
        List<NotificationVo> notificationVoList = notifications.stream().map(notification ->
        {
            NotificationVo notificationVo = new NotificationVo();
            BeanUtils.copyProperties(notification, notificationVo);
            return notificationVo;
        }).toList();
        return Result.ok(notificationVoList, total);
    }

    /**
     * 获取未读通知数量
     * @return
     */
    @Override
    public Result getUnreadCount() {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        Long count = this.lambdaQuery()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, false)
                .eq(Notification::getDeleted, false)
                .count();
        HashMap<String, Object> map = new HashMap<>();
        map.put("unread", count);
        return Result.ok(map);
    }

    /**
     * 标记单条通知为已读
     */
    @Override
    public Result readNotification(Long notificationId) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        if (notificationId == null) {
            return Result.fail("通知 ID 不能为空");
        }
        Notification notification = this.getById(notificationId);
        if (notification == null || (notification.getDeleted()!=null && notification.getDeleted())) {
            return Result.fail("通知不存在");
        }
        if(!userId.equals(notification.getUserId())){
            return Result.fail("您没有权限操作该通知");
        }
        notification.setReadFlag(true);
        notification.setUpdatedAt(LocalDateTime.now());
        this.updateById(notification);
        return Result.ok();
    }

    /**
     * 标记所有通知为已读
     * @return
     */
    @Override
    public Result readAllNotifications() {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        Long count = this.lambdaQuery().eq(Notification::getUserId, userId)
                .eq(Notification::getReadFlag, false)
                .count();
        if (count > 0) {
            this.lambdaUpdate()
                    .eq(Notification::getUserId, userId)
                    .eq(Notification::getReadFlag, false)
                    .update(new Notification().setReadFlag(true).setUpdatedAt(LocalDateTime.now()));
        }
        // 9.4 契约：data 为 {"updated": n}，0 表示本来就没有未读
        HashMap<String, Object> map = new HashMap<>();
        map.put("updated", count);
        return Result.ok(map);
    }

    /**
     * 删除单条通知
     * @param notificationId
     * @return
     */
    @Override
    public Result deleteNotification(Long notificationId) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        if (notificationId == null) {
            return Result.fail("通知 ID 不能为空");
        }
        Notification notification = this.getById(notificationId);
        if (notification == null || (notification.getDeleted()!=null && notification.getDeleted())) {
            return Result.fail("通知不存在");
        }
        if(!userId.equals(notification.getUserId())){
            return Result.fail("您没有权限操作该通知");
        }
        // 逻辑删除：@TableLogic 字段会被 updateById 忽略，必须走 removeById
        this.removeById(notificationId);
        return Result.ok();
    }
}