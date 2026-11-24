package com.campusswap.OrderTask;

import com.campusswap.Utils.TransactionAfterCommitUtil;
import com.campusswap.entity.TradeOrder;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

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
    /**
     * 定时任务，取消超时未支付的订单
     */
    @Transactional
    @Scheduled(cron = "0 */10 * * * ?") // 每10分钟执行一次
    public void cancelOrder() {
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

        TransactionAfterCommitUtil.afterCommit(() -> {
            itemIds.forEach(itemId -> {
                stringRedisTemplate.delete(COMMODITY_KEY + itemId);
            });
            sellerIds.forEach(sellerId -> {
                Set<String> keys = stringRedisTemplate.keys(MY_COMMODITY_KEY + sellerId + ":*");
                if (keys != null) {
                    stringRedisTemplate.delete(keys);
                }
            });
            buyerIds.forEach(buyerId -> {
                Set<String> keys = stringRedisTemplate.keys(FAVORITE_KEY + buyerId + ":*");
                if (keys != null) {
                    stringRedisTemplate.delete(keys);
                }
            });
        });
    }

    /**
     * 定时任务，自动确认48小时后未确认收货的订单
     */
    @Transactional
    @Scheduled(cron = "0 0 */18 * * ?") // 每18小时执行一次
    public void cancelUnconfirmedOrder() {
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

        TransactionAfterCommitUtil.afterCommit(() -> {
            itemIds.forEach(itemId -> {
                stringRedisTemplate.delete(COMMODITY_KEY + itemId);
            });
            sellerIds.forEach(sellerId -> {
                Set<String> keys = stringRedisTemplate.keys(MY_COMMODITY_KEY + sellerId + ":*");
                if (keys != null) {
                    stringRedisTemplate.delete(keys);
                }
            });
            buyerIds.forEach(buyerId -> {
                Set<String> keys = stringRedisTemplate.keys(FAVORITE_KEY + buyerId + ":*");
                if (keys != null) {
                    stringRedisTemplate.delete(keys);
                }
            });
        });
    }


}