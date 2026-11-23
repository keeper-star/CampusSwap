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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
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
        Item item = itemMapper.selectCommodityById(commodityId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        Long userId = BaseContext.getUserId();
        if(Objects.equals(stringRedisTemplate.opsForValue().get(FAVORITE_KEY + userId + ":" + commodityId), "1")) {
            return Result.fail("已收藏,请勿重复收藏");
        }
        Favorite favorite = favoriteMapper.selectCommodity(userId, commodityId);
        boolean countChanged;
        if (favorite != null ) {
            if(!favorite.getDeleted()){
                return Result.fail("已收藏,请勿重复收藏");
            }
            else {
                favorite.setDeleted(false);
                countChanged = favoriteMapper.updateCommodity(favorite) > 0;
            }
        }
        else {
            favorite = new Favorite();
            favorite.setUserId(userId);
            favorite.setItemId(commodityId);
            favorite.setDeleted(false);
            countChanged = favoriteMapper.insert(favorite) > 0;
        }
        // 仅在收藏状态真正翻转时更新计数
        if (countChanged) {
            itemMapper.incrementFavoriteCount(commodityId);
        }
        // 使用事务同步器确保Redis操作在事务提交后执行
        afterCommit(() -> {
            // 事务提交后再操作Redis，保证只在DB成功后执行
            stringRedisTemplate.opsForValue().set(FAVORITE_KEY + userId + ":" + commodityId, "1", FAVORITE_TIME, TimeUnit.MINUTES);
            stringRedisTemplate.delete(COMMODITY_KEY+ commodityId);
            // 同步清理商品列表缓存，避免 favoriteCount 读写不一致
            Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + "*:p*:s*");
            if (listKeys != null && !listKeys.isEmpty()) {
                stringRedisTemplate.delete(listKeys);
            }
            // 同步清理收藏列表缓存，保证收藏页立即反映变化
            Set<String> favoriteListKeys = stringRedisTemplate.keys(FAVORITE_KEY + userId + ":p*:s*");
            if (favoriteListKeys != null && !favoriteListKeys.isEmpty()) {
                stringRedisTemplate.delete(favoriteListKeys);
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
        Item item = itemMapper.selectCommodityById(commodityId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        Long userId = BaseContext.getUserId();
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
            // Redis不解析通配符，先取实际键集合再删除（覆盖收藏标记与收藏列表缓存）
            Set<String> favoriteKeys = stringRedisTemplate.keys(FAVORITE_KEY + userId + ":*");
            if (favoriteKeys != null && !favoriteKeys.isEmpty()) {
                stringRedisTemplate.delete(favoriteKeys);
            }
            stringRedisTemplate.delete(COMMODITY_KEY+ commodityId);
           // 同步清理商品列表缓存，避免 favoriteCount 读写不一致
           Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + "*:p*:s*");
           if (listKeys != null && !listKeys.isEmpty()) {
               stringRedisTemplate.delete(listKeys);
           }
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
        // 填充收藏商品列表中的 favoriteCount 字段
        favoriteVos.forEach(favoriteVo -> {
            favoriteVo.setFavoriteCount(itemMapper.getFavoriteCount(favoriteVo.getItemId()));
        });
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