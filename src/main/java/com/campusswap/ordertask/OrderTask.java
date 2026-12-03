package com.campusswap.ordertask;

import cn.hutool.core.lang.UUID;
import cn.hutool.json.JSONUtil;
import com.campusswap.utils.TransactionAfterCommitUtil;
import com.campusswap.vo.NotificationVo;
import com.campusswap.websocket.ChatSocketHandler;
import com.campusswap.entity.Notification;
import com.campusswap.entity.TradeOrder;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.service.INotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static com.campusswap.utils.RedisConstants.*;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;

@Slf4j
@Component
public class OrderTask {

    @Autowired
    private TradeOrderMapper tradeOrderMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private ChatSocketHandler chatSocketHandler;

    private static final DefaultRedisScript<Long> unlockScript;
    static {
        unlockScript = new DefaultRedisScript<>();
        unlockScript.setLocation(new org.springframework.core.io.ClassPathResource("unlockScript.lua"));
        unlockScript.setResultType(Long.class);
    }

    /**
     * 定时任务，取消超时未支付的订单
     */
    @Transactional
    @Scheduled(cron = "0 */10 * * * ?") // 每10分钟执行一次
    public void cancelOrder() {
        //  加锁，防止多个实例同时执行
        String lockValue = UUID.randomUUID().toString();
        Boolean locked = stringRedisTemplate.opsForValue()
                .setIfAbsent(ORDER_TASK_LOCK + "cancel", lockValue, ORDER_TASK_LOCK_TIME, TimeUnit.MINUTES);
        if (locked == null || !locked) {
            return;  // 其他实例已经在跑了
        }

        try {
            LocalDateTime timeout = LocalDateTime.now().minusMinutes(30);
            List<TradeOrder> orders = tradeOrderMapper.cancelOrder("PENDING_SELLER", timeout);
            if (orders.isEmpty()) {
                return;
            }
            // 逐单按状态条件更新：只有真正从 PENDING_SELLER 改为 CANCELLED 的订单才恢复商品、发通知
            List<TradeOrder> cancelledOrders = new ArrayList<>();
            for (TradeOrder order : orders) {
                if (tradeOrderMapper.systemCancelOrderOptimistic(order.getId(), "超时未支付，系统取消") > 0) {
                    cancelledOrders.add(order);
                }
            }
            if (cancelledOrders.isEmpty()) {
                return;
            }
            List<Long> itemIds = cancelledOrders.stream().map(TradeOrder::getItemId).distinct().toList();
            List<Long> sellerIds = cancelledOrders.stream().map(TradeOrder::getSellerId).distinct().toList();
            List<Long> buyerIds = cancelledOrders.stream().map(TradeOrder::getBuyerId).distinct().toList();

            itemMapper.batchRestoreStatus(itemIds);

            log.info("超时自动取消订单数量: {}", cancelledOrders.size());

            cleaned(itemIds, sellerIds, buyerIds);

            afterCommit(() -> {
                List<Notification> notificationList = cancelledOrders.stream().map(order -> {
                    Notification notification = new Notification();
                    notification.setUserId(order.getBuyerId());
                    notification.setType("ORDER_CANCELLED");
                    notification.setTitle("订单取消");
                    notification.setContent("您的订单" + order.getOrderNo() + "已超时未支付，系统已取消");
                    notification.setReadFlag(false);
                    notification.setRefId(order.getId());
                    notification.setCreatedAt(LocalDateTime.now());
                    notification.setUpdatedAt(LocalDateTime.now());
                    return notification;
                }).toList();
                notificationService.saveBatch(notificationList);
                List<NotificationVo> notificationVoList = notificationList.stream().map(notification -> {
                    NotificationVo notificationVo = new NotificationVo();
                    BeanUtils.copyProperties(notification, notificationVo);
                    return notificationVo;
                }).toList();
                for (int i = 0; i < notificationList.size(); i++) {
                    Map<String, Object> frame = new HashMap<>();
                    frame.put("type", "NOTIFICATION");
                    frame.put("data", notificationVoList.get(i));
                    chatSocketHandler.sendToUser(notificationList.get(i).getUserId(),
                            JSONUtil.toJsonStr(frame));
                }
            });
        }finally {
            // 释放锁
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        // 提交(status=0)或回滚(status=1)都释放锁
                        Long result = stringRedisTemplate.execute(unlockScript,
                                Collections.singletonList(ORDER_TASK_LOCK + "cancel"),
                                lockValue);
                        if (result != null && result == 1L) {
                            log.info("cancelOrder 释放锁成功");
                        } else {
                            log.warn("cancelOrder 释放锁失败：锁已过期或已被其他实例持有");
                        }
                    }
                });
            }
        }
    }

    /**
     * 定时任务，自动确认48小时后未确认收货的订单
     */
    @Transactional
    @Scheduled(cron = "0 0 */18 * * ?") // 每18小时执行一次
    public void cancelUnconfirmedOrder() {
        //  加锁，防止多个实例同时执行
        String lockValue = UUID.randomUUID().toString();
        Boolean locked = stringRedisTemplate.opsForValue()
                .setIfAbsent(ORDER_TASK_LOCK + "cancelUnconfirmed", lockValue, ORDER_TASK_LOCK_TIME_UNCONFIRMED, TimeUnit.MINUTES);
        if (locked == null || !locked) {
            return;  // 其他实例已经在跑了
        }

        try{
            LocalDateTime timeout = LocalDateTime.now();
            List<TradeOrder> orders = tradeOrderMapper.cancelUnconfirmedOrder("DELIVERED", timeout);

            if (orders.isEmpty()) {
                return;
            }
            // 逐单按状态条件更新：只有真正从 DELIVERED 改为 COMPLETED 的订单才更新商品、发通知
            List<TradeOrder> completedOrders = new ArrayList<>();
            for (TradeOrder order : orders) {
                if (tradeOrderMapper.systemConfirmOrderOptimistic(order.getId()) > 0) {
                    completedOrders.add(order);
                }
            }
            if (completedOrders.isEmpty()) {
                return;
            }
            List<Long> itemIds = completedOrders.stream().map(TradeOrder::getItemId).distinct().toList();
            List<Long> sellerIds = completedOrders.stream().map(TradeOrder::getSellerId).distinct().toList();
            List<Long> buyerIds = completedOrders.stream().map(TradeOrder::getBuyerId).distinct().toList();
            itemMapper.batchRestoreStatusCompleted(itemIds);

            log.info("未确认收货自动取消订单数量: {}", completedOrders.size());

            cleaned(itemIds, sellerIds, buyerIds);

            afterCommit(() -> {
                List<Notification> notificationList = completedOrders.stream().map(order -> {
                    Notification notification = new Notification();
                    notification.setUserId(order.getBuyerId());
                    notification.setType("ORDER_CONFIRMED");
                    notification.setTitle("订单确认");
                    notification.setContent("您的订单" + order.getOrderNo() + "已超时未确认收货，系统已自动确认");
                    notification.setReadFlag(false);
                    notification.setRefId(order.getId());
                    notification.setCreatedAt(LocalDateTime.now());
                    notification.setUpdatedAt(LocalDateTime.now());
                    return notification;
                }).toList();
                notificationService.saveBatch(notificationList);
                List<NotificationVo> notificationVoList = notificationList.stream().map(notification -> {
                    NotificationVo notificationVo = new NotificationVo();
                    BeanUtils.copyProperties(notification, notificationVo);
                    return notificationVo;
                }).toList();
                for (int i = 0; i < notificationList.size(); i++) {
                    Map<String, Object> frame = new HashMap<>();
                    frame.put("type", "NOTIFICATION");
                    frame.put("data", notificationVoList.get(i));
                    chatSocketHandler.sendToUser(notificationList.get(i).getUserId(),
                            JSONUtil.toJsonStr(frame));
                }
            });
        }
        finally {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        // 提交(status=0)或回滚(status=1)都释放锁
                        Long result = stringRedisTemplate.execute(unlockScript,
                                Collections.singletonList(ORDER_TASK_LOCK + "cancelUnconfirmed"),
                                lockValue);
                        if (result != null && result == 1L) {
                            log.info("cancelUnconfirmedOrder 释放锁成功");
                        } else {
                            log.warn("cancelUnconfirmedOrder 释放锁失败：锁已过期或已被其他实例持有");
                        }
                    }
                });
            }
        }
    }

    /**
     * 清理缓存
     * @param itemIds
     * @param sellerIds
     * @param buyerIds
     */
    private void cleaned(List<Long> itemIds, List<Long> sellerIds, List<Long> buyerIds) {
        afterCommit(() -> {
            // 删除商品缓存
            itemIds.forEach(itemId -> {
                stringRedisTemplate.delete(COMMODITY_KEY + itemId);
            });
            // 删除卖家商品缓存
            sellerIds.forEach(sellerId -> {
                HashSet<String> keys = new HashSet<>();
                try (var cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                        .match(MY_COMMODITY_KEY + sellerId + ":*")
                        .build())) {
                    cursor.forEachRemaining(keys::add);
                }
                if (!keys.isEmpty()) {
                    stringRedisTemplate.delete(keys);
                }
            });
            // 删除买家收藏缓存
            buyerIds.forEach(buyerId -> {
                HashSet<String> keys = new HashSet<>();
                try (var cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                        .match(FAVORITE_KEY + buyerId + ":*")
                        .build())) {
                    cursor.forEachRemaining(keys::add);
                }
                if (!keys.isEmpty()) {
                    stringRedisTemplate.delete(keys);
                }
            });
        });
    }


}