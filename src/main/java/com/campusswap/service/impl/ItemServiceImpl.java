package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.DTO.ItemDto;
import com.campusswap.DTO.ItemPublishDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.OssUtil;
import com.campusswap.Utils.Result;
import com.campusswap.VO.ItemPublishVo;
import com.campusswap.VO.UpdateItemVo;
import com.campusswap.entity.*;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IItemService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.campusswap.Utils.RedisConstants.*;

@Service
public class ItemServiceImpl extends ServiceImpl<ItemMapper, Item> implements IItemService {
    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private ItemImageMapper itemImageMapper;

    @Value("${spring.oss.bucket}")
    private String ossBucket;

    @Value("${spring.oss.endpoint}")
    private String ossEndpoint;

    @Value("${spring.oss.access-key-id}")
    private String ossAccessKeyId;

    @Value("${spring.oss.access-key-secret}")
    private String ossAccessKeySecret;

    @Autowired
    private UserMapper userMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private FavoriteMapper favoriteMapper;

    /**
     * 根据条件查询商品列表
     * @param itemDto
     * @return
     */
    @Override
    public Result getCommodities(ItemDto itemDto) {

        int page = itemDto.getPage() == null ? 1 : itemDto.getPage();
        int size = itemDto.getSize() == null ? 12 : itemDto.getSize();

        // ① ✅ 统一构造包含完整查询条件的缓存 Key
        String categoryId = itemDto.getCategoryId() == null ? "all" : itemDto.getCategoryId();
        String cacheKey = COMMODITY_KEY + categoryId + ":p" + page + ":s" + size;

        // ② Redis 查询
        String itemsJson = stringRedisTemplate.opsForValue().get(cacheKey);
        List<Item> itemsList = JSONUtil.toList(itemsJson, Item.class);
        if (itemsList != null && !itemsList.isEmpty()) {
            long total = new PageInfo<>(itemsList).getTotal();
            return Result.ok(itemsList, total);
        }

        // ③ ✅ PageHelper 在 Redis 未命中之后
        PageHelper.startPage(page, size);

        // ④ DB 查询 + 填充
        Page<Item> items = itemMapper.getCommoditiesByCondition(itemDto);
        fillImages(items);
        fillSellers(items);
        long total = new PageInfo<>(items).getTotal();

        // ⑤ ✅ 写缓存（Key 和 ① 完全一致，加 TTL）
        stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(items), COMMODITY_TIME, TimeUnit.MINUTES);

        return Result.ok(items, total);
    }

    /**
     * 根据id获取商品详情
     * @param id
     * @return
     */
    @Override
    public Result getCommodityById(Long id) {
        String cacheKey = COMMODITY_KEY + id;
        // 从缓存中查询商品详情
        String itemJson = stringRedisTemplate.opsForValue().get(cacheKey);
        Item item=null;
        if(itemJson != null) {
            item = JSONUtil.toBean(itemJson, Item.class);
        }
        else {
            // 如果缓存中不存在，则从数据库中查询
            item = this.lambdaQuery().eq(Item::getId, id).eq(Item::getDeleted, 0).one();
            if(item == null) {
                return Result.fail("商品不存在");
            }
            List<Item> list = new ArrayList<>();
            list.add(item);
            fillImages(list);
            fillSellers(list);
            stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(item), COMMODITY_TIME, TimeUnit.MINUTES);
        }

        //收藏状态
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            item.setFavorited(false);
            return Result.ok(item);
        }
        String favoriteKey = FAVORITE_KEY + userId + ":" + id;
        String isFavorite = stringRedisTemplate.opsForValue().get(favoriteKey);
        if("1".equals(isFavorite)){
            item.setFavorited(true);
        }
        else if ("0".equals(isFavorite)) {
            item.setFavorited(false);     // ✅ 否定标记短路，不查 DB
        }else {
            boolean exists = favoriteMapper.exists(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, userId)
                    .eq(Favorite::getItemId, id)
                    .eq(Favorite::getDeleted, false));
            if(exists){
                item.setFavorited(true);
                stringRedisTemplate.opsForValue().set(favoriteKey, "1");
            }else {
                item.setFavorited(false);
                stringRedisTemplate.opsForValue().set(favoriteKey, "0");
            }
        }
        return Result.ok(item);
    }

    /**
     * 发布商品
     * @param itemPublishDto
     * @return
     */
    @Transactional
    @Override
    public Result publishCommodity(ItemPublishDto itemPublishDto) {
        List<String> images = itemPublishDto.getImages();
        if (images == null || images.isEmpty()) {
            return Result.fail("至少上传一张图片");
        }
        String coverUrl = images.get(0);
        if (coverUrl == null || coverUrl.trim().isEmpty()) {
            return Result.fail("请上传商品封面");
        }
        // 保存商品信息
        Long userId = BaseContext.getUserId();
        String userName = itemMapper.getUserNameByUserId(userId);
        String categoryId = itemPublishDto.getCategoryId();
        if (categoryId == null || categoryId.trim().isEmpty()) {
            return Result.fail("请选择商品分类");
        }
        String categoryName = itemMapper.getCategoryById(categoryId);
        if (categoryName == null || categoryName.trim().isEmpty()) {
            return Result.fail("请选择商品分类");
        }

        Item item = new Item();
        item.setSellerId(userId);
        item.setTitle(itemPublishDto.getTitle());
        item.setDescription(itemPublishDto.getDescription());
        item.setPrice(itemPublishDto.getPrice());
        item.setOriginalPrice(itemPublishDto.getOriginalPrice());
        try {
            item.setCategoryId(Long.valueOf(categoryId));
        } catch (NumberFormatException e) {
            return Result.fail("商品分类格式错误");
        }
        item.setCondition(itemPublishDto.getCondition());
        item.setCampus(itemPublishDto.getCampus());
        item.setTradeMode(itemPublishDto.getTradeMode());
        item.setLocation(itemPublishDto.getLocation());
        item.setCoverUrl(coverUrl);
        this.save(item);
        afterCommit(() -> {
            stringRedisTemplate.opsForValue().set(COMMODITY_KEY + item.getId(), JSONUtil.toJsonStr(item), COMMODITY_TIME, TimeUnit.MINUTES);
            stringRedisTemplate.delete(MY_COMMODITY_KEY + userId + ":*");
            Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + item.getCategoryId() + ":*");
            if (listKeys != null && !listKeys.isEmpty()) {
                stringRedisTemplate.delete(listKeys);
            }
        });
        // 保存图片信息
        List<ItemImage> imgList = new ArrayList<>();
        for (int i = 0; i < images.size(); i++) {
            ItemImage img = new ItemImage();
            img.setItemId(item.getId());
            img.setUrl(images.get(i));
            img.setSort(i);
            imgList.add(img);
        }
        itemImageMapper.insertImages(imgList);
        // 构建返回结果对象
        ItemPublishVo vo = new ItemPublishVo();
        vo.setSellerId(userId);
        vo.setSellerNickname(userName);
        vo.setCategoryId(Long.valueOf(categoryId));
        vo.setCategoryName(categoryName);
        vo.setImages(images);
        BeanUtils.copyProperties(itemPublishDto, vo);
        vo.setCoverUrl(coverUrl);
        return Result.ok(vo);
    }

    /**
     * 更新商品
     * @param id
     * @param itemPublishDto
     * @return
     */
    @Transactional
    @Override
    public Result updateCommodity(Long id, ItemPublishDto itemPublishDto) {
        Long userId = BaseContext.getUserId();
        Item item = this.getById(id);
        // 校验商品是否存在
        if (item == null) {
            return Result.fail("商品不存在");
        }
        // 更新商品信息
        itemMapper.updateCommodityById(id, itemPublishDto);
        // 查旧图片信息
        List<ItemImage> oldImages = itemImageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                .eq(ItemImage::getItemId, id).eq(ItemImage::getDeleted, false));
        // 删除旧图片信息
        itemImageMapper.deleteByItemId(id);

        // 保存新图片信息到item_image表中
        List<String> images = itemPublishDto.getImages();
        if (images == null || images.isEmpty()) {
            return Result.fail("至少上传一张图片");
        }
        List<ItemImage> imgList = new ArrayList<>();
        for (int i = 0; i < images.size(); i++) {
            ItemImage img = new ItemImage();
            img.setItemId(id);
            img.setUrl(images.get(i));
            img.setSort(i);
            imgList.add(img);
        }
        itemImageMapper.insertImages(imgList);

        // 更新商品封面
        this.lambdaUpdate().eq(Item::getId, id).set(Item::getCoverUrl, images.get(0)).update();

        // 构建返回结果对象
        item=this.getById(id);
        Long categoryId = item.getCategoryId(); // 获取商品分类ID
        UpdateItemVo updateItemVo = new UpdateItemVo();
        BeanUtils.copyProperties(item, updateItemVo);

        afterCommit(() -> {
            for (ItemImage oldImg : oldImages) {
                OssUtil.deleteOssFile(ossBucket, ossEndpoint, ossAccessKeyId, ossAccessKeySecret, oldImg.getUrl());
            }
            stringRedisTemplate.delete(COMMODITY_KEY + id);
            stringRedisTemplate.delete(MY_COMMODITY_KEY + userId + ":*");
            Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + categoryId + ":*");
            if (listKeys != null && !listKeys.isEmpty()) {
                stringRedisTemplate.delete(listKeys);
            }
        });
        return Result.ok(updateItemVo);
    }

    /**
     * 更新商品状态
     * @param id
     * @return
     */
    @Transactional
    @Override
    public Result updateCommodityStatus(Long id, String status) {
        Long userId = BaseContext.getUserId();
        // 校验商品是否存在
        Item item = this.getById(id);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        // 校验状态值
        switch (status) {
            case "ON_SALE":
            case "OFF_SHELF":
            case "SOLD":
                break;
            default:
                return Result.fail("状态值无效，可选：ON_SALE / OFF_SHELF / SOLD");
        }
        // 更新商品状态
        this.lambdaUpdate().eq(Item::getId, id).set(Item::getStatus, status).update();
        afterCommit(() -> {
            stringRedisTemplate.delete(COMMODITY_KEY + id);
            stringRedisTemplate.delete(MY_COMMODITY_KEY + userId + ":*");
            Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + item.getCategoryId() + ":*");
            if (listKeys != null && !listKeys.isEmpty()) {
                stringRedisTemplate.delete(listKeys);
            }
        });
        return Result.ok();
    }

    /**
     * 删除商品
     * @param id
     * @return
     */
    @Transactional
    @Override
    public Result deleteCommodity(Integer id) {
        if (id == null) {
            return Result.fail("商品ID不能为空");
        }
        Long userId = BaseContext.getUserId();
        long idLong = id.longValue();

        Item item = this.lambdaQuery()
                .eq(Item::getId, idLong)
                .eq(Item::getDeleted, false)
                .one();
        if (item == null) {
            return Result.fail("商品不存在");
        }

        List<String> imageUrls = itemImageMapper.selectList(
                new LambdaQueryWrapper<ItemImage>()
                        .eq(ItemImage::getItemId, idLong)
                        .eq(ItemImage::getDeleted, false)
        ).stream().map(ItemImage::getUrl).toList();

        this.lambdaUpdate()
                .eq(Item::getId, idLong)
                .set(Item::getDeleted, true)
                .update();

        itemImageMapper.deleteByItemId(idLong);

        favoriteMapper.delete(
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getItemId, idLong)
        );

        Long categoryId = item.getCategoryId();
        afterCommit(() -> {
            for (String url : imageUrls) {
                OssUtil.deleteOssFile(ossBucket, ossEndpoint,
                        ossAccessKeyId, ossAccessKeySecret, url);
            }
            stringRedisTemplate.delete(COMMODITY_KEY + idLong);
            stringRedisTemplate.delete(MY_COMMODITY_KEY + userId + ":*");
            Set<String> listKeys = stringRedisTemplate.keys(COMMODITY_KEY + categoryId + ":*");
            if (listKeys != null && !listKeys.isEmpty()) {
                stringRedisTemplate.delete(listKeys);
            }
            Set<String> favKeys = stringRedisTemplate.keys(FAVORITE_KEY + "*:" + idLong);
            if (favKeys != null && !favKeys.isEmpty()) {
                stringRedisTemplate.delete(favKeys);
            }
        });
        return Result.ok();
    }

    /**
     * 获取我发布的商品列表
     */
    @Override
    public Result getMyCommodities(String status, Integer page, Integer size) {
        Long userId = BaseContext.getUserId();
        String cacheKey = MY_COMMODITY_KEY + userId + ":" + status + ":p" + page + ":s" + size;
        String commoditiesJson = stringRedisTemplate.opsForValue().get(cacheKey);
        if (commoditiesJson != null) {
            List<Item> items = JSONUtil.toList(commoditiesJson, Item.class);
            fillImages(items);
            return Result.ok(items, new PageInfo<>(items).getTotal());
        }
        PageHelper.startPage(page, size);
        Page<Item> items = itemMapper.getMyCommodities(userId, status);
        if(items == null)
        {
            return Result.fail("无上架商品");
        }
        long total = new PageInfo<>(items).getTotal();
        fillImages(items);
        stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(items), COMMODITY_TIME, TimeUnit.MINUTES);
        return Result.ok(items, total);
    }

    /**
     * 根据商品列表填充图片信息
     * @param items
     */
    private void fillImages(List<Item> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<Long> itemIds = items.stream().map(Item::getId).filter(java.util.Objects::nonNull).collect(Collectors.toList());
        Map<Long, List<String>> imageMap = new LinkedHashMap<>();
        if (!itemIds.isEmpty()) {
            List<ItemImage> rows = itemImageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                    .in(ItemImage::getItemId, itemIds)
                    .eq(ItemImage::getDeleted, false)
                    .orderByAsc(ItemImage::getSort)
                    .orderByAsc(ItemImage::getId));
            imageMap = rows.stream().collect(Collectors.groupingBy(ItemImage::getItemId,
                    LinkedHashMap::new, Collectors.mapping(ItemImage::getUrl, Collectors.toList())));
        }
        for (Item item : items) {
            List<String> images = imageMap.get(item.getId());
            if (images == null) {
                images = new ArrayList<>();
            }
            item.setImages(images);
            if (item.getCoverUrl() == null || item.getCoverUrl().trim().isEmpty()) {
                item.setCoverUrl(images.isEmpty() ? null : images.get(0));
            }
        }
    }

    /**
     * 批量填充卖家昵称与头像
     * @param items
     */
    private void fillSellers(List<Item> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        Set<Long> sellerIds = items.stream().map(Item::getSellerId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (sellerIds.isEmpty()) {
            return;
        }
        Map<Long, User> userMap = userMapper.selectBatchIds(sellerIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        for (Item item : items) {
            User seller = userMap.get(item.getSellerId());
            if (seller != null) {
                item.setSellerNickname(seller.getNickname());
                item.setAvatarUrl(seller.getAvatarUrl());
            }
        }
    }

    /**
     * 在事务提交后执行
     * @param action
     */
    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}