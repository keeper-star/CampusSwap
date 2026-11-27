package com.campusswap.service.impl;
import cn.hutool.json.JSONUtil;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.FavoriteVo;
import com.campusswap.entity.Favorite;
import com.campusswap.entity.Item;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.service.IFavoriteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import static com.campusswap.Utils.RedisConstants.*;
import static com.campusswap.Utils.TransactionAfterCommitUtil.afterCommit;

/**
 * <p>
 * 收藏 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class FavoriteServiceImpl extends ServiceImpl<FavoriteMapper, Favorite> implements IFavoriteService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private ItemMapper itemMapper;
    @Autowired
    private FavoriteMapper favoriteMapper;
    /**
     * 收藏商品
     */
    @Transactional
    @Override
    public Result favoriteCommodity(Long commodityId) {
        // 校验商品是否存在
        Item item = itemMapper.selectCommodityById(commodityId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        //  在缓存中校验用户是否已收藏该商品
        Long userId = BaseContext.getUserId();
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(FAVORITE_LOCK + userId + ":" + commodityId, "1", FAVORITE_LOCK_TIME, TimeUnit.SECONDS);
        if(success == null || !success) {
            return Result.fail("已收藏,请勿重复收藏");
        }
        // 数据库中校验用户是否已收藏该商品（逻辑删除的收藏记录）
        Favorite favorite = favoriteMapper.selectCommodity(userId, commodityId);
        if (favorite != null ) {
            if(!favorite.getDeleted()){
                return Result.fail("已收藏,请勿重复收藏");
            }
            else {
                // 恢复逻辑删除的收藏记录：必须真正落库，未更新到任何行则视为失败
                int rows = favoriteMapper.restoreById(favorite.getId());
                if (rows <= 0) {
                    return Result.fail("收藏状态异常,请稍后重试");
                }
                itemMapper.incrementFavoriteCount(commodityId);
            }
        }
        else {
            favorite = new Favorite();
            favorite.setUserId(userId);
            favorite.setItemId(commodityId);
            favorite.setDeleted(false);
            favoriteMapper.insert(favorite);
            itemMapper.incrementFavoriteCount(commodityId);
        }

        // 使用事务同步器确保Redis操作在事务提交后执行
        afterCommit(() -> {
            // 事务提交后再操作Redis，保证只在DB成功后执行
            stringRedisTemplate.opsForValue().set(FAVORITE_KEY + userId + ":" + commodityId, "1", FAVORITE_TIME, TimeUnit.MINUTES);
            cleaned(commodityId, userId);
        });
        return Result.ok();
    }

    /**
     * 清理商品缓存
     * @param commodityId
     * @param userId
     */
    private void cleaned(Long commodityId, Long userId) {
        // 同步清理商品详情缓存，避免 favoriteCount 读写不一致
        stringRedisTemplate.delete(COMMODITY_KEY+ commodityId);
        // 同步清理用户收藏列表缓存，避免 favoriteCount 读写不一致
        HashSet<String> favoriteListKeys = new HashSet<>();
        stringRedisTemplate.scan(ScanOptions.scanOptions()
                .match(FAVORITE_KEY + userId + ":*")
                .build()
        ).forEachRemaining(favoriteListKeys::add);
        if (!favoriteListKeys.isEmpty()) {
            stringRedisTemplate.delete(favoriteListKeys);
        }
    }

    /**
     * 取消收藏商品
     */
    @Transactional
    @Override
    public Result cancelFavoriteCommodity(Long commodityId) {
        Item item = itemMapper.selectCommodityById(commodityId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        Long userId = BaseContext.getUserId();
        //  在缓存中校验用户是否已收藏该商品
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent( CANCEL_FAVORITE_LOCK + userId + ":" + commodityId, "1", CANCEL_FAVORITE_LOCK_TIME, TimeUnit.SECONDS);
        if(success == null || !success) {
            return Result.fail("操作太频繁");
        }
        // 数据库中校验用户是否已收藏该商品（逻辑删除的收藏记录）
        Favorite favorite = favoriteMapper.selectCommodity(userId, commodityId);
        if (favorite == null) {
            return Result.fail("未收藏,无法取消收藏");
        }
        if(favorite.getDeleted()){
            return Result.fail("已取消收藏");
        }
        favorite.setDeleted(true);
        // 仅在取消状态真正生效时更新计数
        if (favoriteMapper.updateCommodity(favorite) > 0) {
            itemMapper.decrementFavoriteCount(commodityId);
        }
        afterCommit(()->{
           // 事务提交后再操作Redis，保证只在DB成功后执行
            // 同步清理商品详情缓存，避免 favoriteCount 读写不一致
            cleaned(commodityId, userId);
        });
       return Result.ok();
    }

    /**
     * 获取收藏的商品列表
     */
    @Override
    public Result getFavoriteCommodities(Integer page, Integer size) {
        page=page==null?1:page;
        size=size==null?10:size;
        Long userId = BaseContext.getUserId();
        String cacheKey = FAVORITE_KEY + userId + ":p" + page + ":s" + size;
        String commoditiesJson = stringRedisTemplate.opsForValue().get(cacheKey);
        if (commoditiesJson != null) {
            if (commoditiesJson.trim().startsWith("{")) {
                Map<?, ?> map = JSONUtil.toBean(commoditiesJson, Map.class);
                List<FavoriteVo> cachedVos = JSONUtil.toList((String) JSONUtil.toJsonStr(map.get("records")), FavoriteVo.class);
                long cachedTotal = ((Number) map.get("total")).longValue();
                return Result.ok(cachedVos, cachedTotal);
            }
            // 兼容旧格式缓存：仅数组、无 total
            List<FavoriteVo> cachedVos = JSONUtil.toList(commoditiesJson, FavoriteVo.class);
            return Result.ok(cachedVos, (long) cachedVos.size());
        }
        PageHelper.startPage(page, size);
        List<FavoriteVo> favoriteVos = favoriteMapper.getFavoriteCommodities(userId);
        long total = favoriteVos instanceof Page ? ((Page<FavoriteVo>) favoriteVos).getTotal() : favoriteVos.size();
        // 填充收藏商品列表中的 favoriteCount 字段（批量查询，避免逐条 N+1）
        List<Long> itemIds = favoriteVos.stream()
                .map(FavoriteVo::getItemId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (!itemIds.isEmpty()) {
            Map<Long, Long> favoriteCountMap = itemMapper.selectBatchIds(itemIds).stream()
                    .collect(Collectors.toMap(Item::getId,
                            item -> item.getFavoriteCount() == null ? 0L : item.getFavoriteCount().longValue(),
                            (a, b) -> a));
            favoriteVos.forEach(favoriteVo ->
                    favoriteVo.setFavoriteCount(favoriteCountMap.getOrDefault(favoriteVo.getItemId(), 0L)));
        }
        // 缓存收藏商品列表（records + total 一起存，保证分页 total 准确）
        Map<String, Object> pageResult = new HashMap<>();
        pageResult.put("records", favoriteVos);
        pageResult.put("total", total);
        afterCommit(() -> {
            stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(pageResult), FAVORITE_TIME, TimeUnit.MINUTES);
        });
        return Result.ok(favoriteVos, total);
    }
}