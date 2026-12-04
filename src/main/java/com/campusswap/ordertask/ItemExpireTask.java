package com.campusswap.ordertask;

import com.campusswap.entity.Item;
import com.campusswap.mapper.ItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.campusswap.utils.RedisConstants.COMMODITY_KEY;
import static com.campusswap.utils.RedisConstants.FAVORITE_KEY;
import static com.campusswap.utils.RedisConstants.MY_COMMODITY_KEY;

/**
 * 商品过期任务：上架满 60 天（expire_at 到期）的商品自动下架
 */
@Slf4j
@Component
public class ItemExpireTask {

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 每小时第 5 分钟扫描一次过期商品，置为 EXPIRED 并清理缓存
     */
    @Scheduled(cron = "0 5 * * * ?")
    public void expireItems() {
        LocalDateTime now = LocalDateTime.now();
        List<Item> expiredItems = itemMapper.selectList(new LambdaQueryWrapper<Item>()
                .eq(Item::getStatus, "ON_SALE")
                .isNotNull(Item::getExpireAt)
                .lt(Item::getExpireAt, now)
                .select(Item::getId, Item::getSellerId));
        if (expiredItems.isEmpty()) {
            return;
        }
        List<Long> ids = expiredItems.stream().map(Item::getId).toList();
        // 带上状态条件，避免把期间被卖家下架/售出的商品覆盖成 EXPIRED
        int rows = itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .in(Item::getId, ids)
                .eq(Item::getStatus, "ON_SALE")
                .set(Item::getStatus, "EXPIRED")
                .set(Item::getUpdatedAt, now));
        log.info("商品过期下架数量: {}", rows);
        if (rows == 0) {
            return;
        }
        // 失效商品详情缓存与卖家「我的商品」列表缓存
        ids.forEach(itemId -> stringRedisTemplate.delete(COMMODITY_KEY + itemId));
        expiredItems.stream().map(Item::getSellerId).filter(Objects::nonNull).distinct().forEach(sellerId -> {
            Set<String> keys = new HashSet<>();
            try (var cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                    .match(MY_COMMODITY_KEY + sellerId + ":*")
                    .build())) {
                cursor.forEachRemaining(keys::add);
            }
            if (!keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
            }
        });
        // 收藏列表只展示公开状态，过期后需要同步失效所有用户的收藏列表缓存
        Set<String> favoriteKeys = new HashSet<>();
        try (var cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                .match(FAVORITE_KEY + "*:p*")
                .count(200)
                .build())) {
            cursor.forEachRemaining(favoriteKeys::add);
        }
        if (!favoriteKeys.isEmpty()) {
            stringRedisTemplate.delete(favoriteKeys);
        }
    }
}
