package com.campusswap.OrderTask;

import cn.hutool.core.lang.UUID;
import com.campusswap.Utils.TransactionAfterCommitUtil;
import com.campusswap.entity.TradeOrder;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import lombok.extern.slf4j.Slf4j;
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
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.campusswap.Utils.RedisConstants.*;

@Slf4j
@Component
public class orderTask {

    @Autowired
    private TradeOrderMapper tradeOrderMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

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
            List<Long> orderIds = orders.stream().map(TradeOrder::getId).toList();
            List<Long> itemIds = orders.stream().map(TradeOrder::getItemId).toList();
            List<Long> sellerIds = orders.stream().map(TradeOrder::getSellerId).distinct().toList();
            List<Long> buyerIds = orders.stream().map(TradeOrder::getBuyerId).distinct().toList();

            int count = tradeOrderMapper.batchCancelOrder(orderIds, "超时未支付，系统取消");
            itemMapper.batchRestoreStatus(itemIds);

            log.info("超时自动取消订单数量: {}", count);

            cleaned(itemIds, sellerIds, buyerIds);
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
            List<Long> orderIds = orders.stream().map(TradeOrder::getId).toList();
            List<Long> itemIds = orders.stream().map(TradeOrder::getItemId).toList();
            List<Long> sellerIds = orders.stream().map(TradeOrder::getSellerId).distinct().toList();
            List<Long> buyerIds = orders.stream().map(TradeOrder::getBuyerId).distinct().toList();
            int count = tradeOrderMapper.batchCancelOrderCompleted(orderIds, "未确认收货，系统取消");
            itemMapper.batchRestoreStatusCompleted(itemIds);

            log.info("未确认收货自动取消订单数量: {}", count);

            cleaned(itemIds, sellerIds, buyerIds);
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
        TransactionAfterCommitUtil.afterCommit(() -> {
            // 删除商品缓存
            itemIds.forEach(itemId -> {
                stringRedisTemplate.delete(COMMODITY_KEY + itemId);
            });
            // 删除卖家商品缓存
            sellerIds.forEach(sellerId -> {
                HashSet<String> keys = new HashSet<>();
                stringRedisTemplate.scan(ScanOptions.scanOptions()
                        .match(MY_COMMODITY_KEY + sellerId + ":*")
                        .build()
                ).forEachRemaining(keys::add);
                if (!keys.isEmpty()) {
                    stringRedisTemplate.delete(keys);
                }
            });
            // 删除买家收藏缓存
            buyerIds.forEach(buyerId -> {
                HashSet<String> keys = new HashSet<>();
                stringRedisTemplate.scan(ScanOptions.scanOptions()
                        .match(FAVORITE_KEY + buyerId + ":*")
                        .build()
                ).forEachRemaining(keys::add);
                if (!keys.isEmpty()) {
                    stringRedisTemplate.delete(keys);
                }
            });
        });
    }


}