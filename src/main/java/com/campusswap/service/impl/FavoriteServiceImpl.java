package com.campusswap.service.impl;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.FavoriteVo;
import com.campusswap.entity.Favorite;
import com.campusswap.entity.Item;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.service.IFavoriteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Objects;

import static com.campusswap.Utils.RedisConstants.COMMODITY_KEY;
import static com.campusswap.Utils.RedisConstants.FAVORITE_KEY;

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
        Item item = itemMapper.selectById(commodityId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        Long userId = BaseContext.getUserId();
        if(Objects.equals(stringRedisTemplate.opsForValue().get(FAVORITE_KEY + userId + ":" + commodityId), "1")) {
            return Result.fail("已收藏,请勿重复收藏");
        }
        Favorite favorite = this.lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getItemId, commodityId).one();
        if (favorite != null && !favorite.getDeleted()) {
            return Result.fail("已收藏,请勿重复收藏");
        }
        if (favorite == null) {
            favorite = new Favorite();
            favorite.setUserId(userId);
            favorite.setItemId(commodityId);
            favorite.setDeleted(false);
            favoriteMapper.insert(favorite);
        } else {
            favorite.setDeleted(false);
            favoriteMapper.updateById(favorite);
        }
        itemMapper.updateFavoriteCount(commodityId, 1);
        // 使用事务同步器确保Redis操作在事务提交后执行
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 事务提交后再操作Redis，保证只在DB成功后执行
                stringRedisTemplate.opsForValue().set(FAVORITE_KEY + userId + ":" + commodityId, "1");
                stringRedisTemplate.delete(COMMODITY_KEY+ commodityId);
            }
        });
        return Result.ok();
    }

    /**
     * 取消收藏商品
     */
    @Transactional
    @Override
    public Result cancelFavoriteCommodity(Long commodityId) {
        Long userId = BaseContext.getUserId();
        Favorite favorite = this.lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getItemId, commodityId)
                .eq(Favorite::getDeleted, false).one();
        if (favorite == null) {
            return Result.fail("未收藏,无法取消收藏");
        }
        favoriteMapper.deleteById(favorite.getId());
        itemMapper.updateFavoriteCount(commodityId, -1);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                // 事务提交后再操作Redis，保证只在DB成功后执行
                stringRedisTemplate.delete(FAVORITE_KEY + userId + ":" + commodityId);
                stringRedisTemplate.delete(COMMODITY_KEY+ commodityId);
            }
        });
        return Result.ok();
    }

    /**
     * 获取收藏的商品列表
     */
    @Override
    public Result getFavoriteCommodities(Integer page, Integer size) {
        Long userId = BaseContext.getUserId();
        PageHelper.startPage(page, size);
        List<FavoriteVo> favoriteVos = favoriteMapper.getFavoriteCommodities(userId);
        return Result.ok(favoriteVos);
    }
}