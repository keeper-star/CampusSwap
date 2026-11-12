package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Category;
import com.campusswap.entity.Favorite;
import com.campusswap.entity.Item;
import com.campusswap.entity.ItemImage;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 商品（commodities），路径与 openapi.json 对齐。
 */
@RestController
public class ItemController {

    private static final Set<String> CONDITIONS = Set.of("BRAND_NEW", "LIKE_NEW", "GOOD", "FAIR");
    private static final Set<String> TRADE_TYPES = Set.of("MEETUP", "DELIVERY");

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private ItemImageMapper itemImageMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private FavoriteMapper favoriteMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private VoUtil voUtil;

    @GetMapping("/commodities")
    public Result list(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) Long categoryId,
                       @RequestParam(required = false) BigDecimal minPrice,
                       @RequestParam(required = false) BigDecimal maxPrice,
                       @RequestParam(required = false) String condition,
                       @RequestParam(required = false) String campus,
                       @RequestParam(required = false) String tradeType,
                       @RequestParam(required = false) String sort,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "20") long size) {
        LambdaQueryWrapper<Item> w = new LambdaQueryWrapper<>();
        w.eq(Item::getStatus, "ON_SALE");
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            w.and(q -> q.like(Item::getTitle, k).or().like(Item::getDescription, k));
        }
        if (categoryId != null) {
            List<Long> ids = new ArrayList<>();
            ids.add(categoryId);
            for (Category child : categoryMapper.selectList(
                    new LambdaQueryWrapper<Category>().eq(Category::getParentId, categoryId))) {
                ids.add(child.getId());
            }
            w.in(Item::getCategoryId, ids);
        }
        if (minPrice != null) {
            w.ge(Item::getPrice, minPrice);
        }
        if (maxPrice != null) {
            w.le(Item::getPrice, maxPrice);
        }
        if (condition != null && !condition.isBlank()) {
            w.eq(Item::getCondition, condition);
        }
        if (campus != null && !campus.isBlank()) {
            w.eq(Item::getCampus, campus);
        }
        if (tradeType != null && !tradeType.isBlank()) {
            w.eq(Item::getTradeMode, tradeType);
        }
        if ("price_asc".equals(sort)) {
            w.orderByAsc(Item::getPrice);
        } else if ("price_desc".equals(sort)) {
            w.orderByDesc(Item::getPrice);
        } else if ("hot".equals(sort) || "views".equals(sort)) {
            w.orderByDesc(Item::getViewCount);
        } else {
            w.orderByDesc(Item::getCreatedAt);
        }

        Page<Item> p = itemMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        Set<Long> favorites = favoriteIds(p.getRecords());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Item it : p.getRecords()) {
            records.add(voUtil.commodityVO(it, favorites.contains(it.getId())));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @GetMapping("/commodities/{id}")
    public Result detail(@PathVariable Long id) {
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        it.setViewCount((it.getViewCount() == null ? 0 : it.getViewCount()) + 1);
        itemMapper.updateById(it);
        boolean favorited = false;
        Long me = Auths.id();
        if (me != null) {
            favorited = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, me).eq(Favorite::getItemId, id)) > 0;
        }
        return Result.ok(voUtil.commodityVO(it, favorited));
    }

    @PostMapping("/commodities")
    @Transactional
    public Result create(@RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Item it = new Item();
        apply(it, body, true);
        it.setSellerId(me);
        it.setStatus("ON_SALE");
        it.setCoverUrl("");
        it.setViewCount(0);
        it.setFavoriteCount(0);
        it.setReportCount(0);
        it.setViolationCount(0);
        it.setPublishedAt(LocalDateTime.now());
        it.setExpireAt(LocalDateTime.now().plusDays(60));
        it.setDeleted(false);
        itemMapper.insert(it);
        saveImages(it, body.get("images"));
        return Result.ok(voUtil.commodityVO(it, false));
    }

    @PutMapping("/commodities/{id}")
    @Transactional
    public Result update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Item it = mustOwn(id, me);
        if ("SOLD".equals(it.getStatus())) {
            throw BizException.conflict("已售出的商品不可编辑");
        }
        apply(it, body, false);
        itemMapper.updateById(it);
        if (body.containsKey("images")) {
            itemImageMapper.delete(new LambdaQueryWrapper<ItemImage>().eq(ItemImage::getItemId, id));
            saveImages(it, body.get("images"));
        }
        return Result.ok(voUtil.commodityVO(it, false));
    }

    @DeleteMapping("/commodities/{id}")
    public Result delete(@PathVariable Long id) {
        Long me = Auths.requireId();
        Item it = mustOwn(id, me);
        it.setStatus("DELETED");
        it.setDeleted(true);
        itemMapper.updateById(it);
        return Result.ok();
    }

    @PatchMapping("/commodities/{id}/status")
    public Result updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Item it = mustOwn(id, me);
        String status = body.get("status") == null ? null : String.valueOf(body.get("status"));
        if (!Set.of("ON_SALE", "OFF_SHELF").contains(status)) {
            throw BizException.badRequest("仅支持上架 ON_SALE / 下架 OFF_SHELF");
        }
        if ("SOLD".equals(it.getStatus()) || "DELETED".equals(it.getStatus())) {
            throw BizException.conflict("当前状态不允许该操作");
        }
        it.setStatus(status);
        if ("ON_SALE".equals(status) && it.getPublishedAt() == null) {
            it.setPublishedAt(LocalDateTime.now());
        }
        itemMapper.updateById(it);
        return Result.ok(voUtil.commodityVO(it, false));
    }

    @GetMapping("/users/me/commodities")
    public Result mine(@RequestParam(required = false) String status,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "20") long size) {
        Long me = Auths.requireId();
        LambdaQueryWrapper<Item> w = new LambdaQueryWrapper<Item>().eq(Item::getSellerId, me);
        if (status != null && !status.isBlank()) {
            w.eq(Item::getStatus, status);
        }
        w.orderByDesc(Item::getCreatedAt);
        Page<Item> p = itemMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Item it : p.getRecords()) {
            records.add(voUtil.commodityVO(it, false));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @PostMapping("/commodities/{id}/favorite")
    public Result favorite(@PathVariable Long id) {
        Long me = Auths.requireId();
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        long exists = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).eq(Favorite::getItemId, id));
        if (exists == 0) {
            favoriteMapper.insert(new Favorite().setUserId(me).setItemId(id).setDeleted(false));
            it.setFavoriteCount((it.getFavoriteCount() == null ? 0 : it.getFavoriteCount()) + 1);
            itemMapper.updateById(it);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("favorited", true);
        data.put("favoriteCount", it.getFavoriteCount());
        return Result.ok(data);
    }

    @DeleteMapping("/commodities/{id}/favorite")
    public Result unfavorite(@PathVariable Long id) {
        Long me = Auths.requireId();
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        int removed = favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).eq(Favorite::getItemId, id));
        if (removed > 0 && it.getFavoriteCount() != null && it.getFavoriteCount() > 0) {
            it.setFavoriteCount(it.getFavoriteCount() - 1);
            itemMapper.updateById(it);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("favorited", false);
        data.put("favoriteCount", it.getFavoriteCount());
        return Result.ok(data);
    }

    @GetMapping("/users/me/favorites")
    public Result myFavorites(@RequestParam(defaultValue = "1") long page,
                              @RequestParam(defaultValue = "20") long size) {
        Long me = Auths.requireId();
        Page<Favorite> fp = favoriteMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)),
                new LambdaQueryWrapper<Favorite>().eq(Favorite::getUserId, me)
                        .orderByDesc(Favorite::getCreatedAt));
        List<Map<String, Object>> records = new ArrayList<>();
        for (Favorite f : fp.getRecords()) {
            Item it = itemMapper.selectById(f.getItemId());
            if (it != null) {
                records.add(voUtil.commodityVO(it, true));
            }
        }
        return Result.ok(VoUtil.page(fp.getTotal(), fp.getPages(), fp.getCurrent(), fp.getSize(), records));
    }

    private Item mustOwn(Long id, Long me) {
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        if (!me.equals(it.getSellerId())) {
            throw BizException.forbidden("只能操作自己发布的商品");
        }
        return it;
    }

    private void apply(Item it, Map<String, Object> body, boolean creating) {
        if (body.containsKey("title")) {
            String title = str(body.get("title"));
            if (title == null || title.length() < 2 || title.length() > 40) {
                throw BizException.badRequest("标题需为 2~40 字");
            }
            it.setTitle(title);
        } else if (creating) {
            throw BizException.badRequest("标题不能为空");
        }
        if (body.containsKey("description")) {
            String desc = str(body.get("description"));
            if (desc == null || desc.length() < 10 || desc.length() > 1000) {
                throw BizException.badRequest("描述需为 10~1000 字");
            }
            it.setDescription(desc);
        } else if (creating) {
            throw BizException.badRequest("描述不能为空");
        }
        if (body.containsKey("price")) {
            BigDecimal price = decimal(body.get("price"));
            if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
                throw BizException.badRequest("价格必须大于 0");
            }
            it.setPrice(price);
        } else if (creating) {
            throw BizException.badRequest("价格不能为空");
        }
        if (body.containsKey("originalPrice")) {
            it.setOriginalPrice(decimal(body.get("originalPrice")));
        }
        if (body.containsKey("categoryId")) {
            Long categoryId = lng(body.get("categoryId"));
            if (categoryId == null || categoryMapper.selectById(categoryId) == null) {
                throw BizException.badRequest("分类不存在");
            }
            it.setCategoryId(categoryId);
        } else if (creating) {
            throw BizException.badRequest("分类不能为空");
        }
        if (body.containsKey("condition")) {
            String cond = str(body.get("condition"));
            if (!CONDITIONS.contains(cond)) {
                throw BizException.badRequest("成色取值不合法");
            }
            it.setCondition(cond);
        } else if (creating) {
            throw BizException.badRequest("成色不能为空");
        }
        if (body.containsKey("tradeType")) {
            String tt = str(body.get("tradeType"));
            if (!TRADE_TYPES.contains(tt)) {
                throw BizException.badRequest("交易方式取值不合法");
            }
            it.setTradeMode(tt);
        } else if (creating) {
            it.setTradeMode("MEETUP");
        }
        if (body.containsKey("campus")) {
            it.setCampus(defaultStr(body.get("campus")));
        } else if (creating) {
            it.setCampus("");
        }
        if (body.containsKey("tradePlace")) {
            it.setLocation(str(body.get("tradePlace")));
        }
    }

    private void saveImages(Item it, Object images) {
        if (!(images instanceof List<?> list) || list.isEmpty()) {
            return;
        }
        int sort = 0;
        String cover = it.getCoverUrl();
        for (Object o : list) {
            String url = o == null ? null : String.valueOf(o).trim();
            if (url == null || url.isEmpty()) {
                continue;
            }
            itemImageMapper.insert(new ItemImage().setItemId(it.getId()).setUrl(url).setSort(sort).setDeleted(false));
            if (sort == 0) {
                cover = url;
            }
            sort++;
        }
        if (cover != null && !cover.isBlank()) {
            it.setCoverUrl(cover);
            itemMapper.updateById(it);
        }
    }

    private Set<Long> favoriteIds(List<Item> items) {
        Set<Long> set = new HashSet<>();
        Long me = Auths.id();
        if (me == null || items.isEmpty()) {
            return set;
        }
        List<Long> ids = new ArrayList<>();
        for (Item it : items) {
            ids.add(it.getId());
        }
        for (Favorite f : favoriteMapper.selectList(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, me).in(Favorite::getItemId, ids))) {
            set.add(f.getItemId());
        }
        return set;
    }

    private static long clamp(long size) {
        return Math.min(Math.max(size, 1), 50);
    }

    private static String str(Object v) {
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String defaultStr(Object v) {
        String s = str(v);
        return s == null ? "" : s;
    }

    private static Long lng(Object v) {
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        return Long.valueOf(String.valueOf(v).trim());
    }

    private static BigDecimal decimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        return new BigDecimal(String.valueOf(v).trim());
    }
}
