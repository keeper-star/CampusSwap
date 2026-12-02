package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.dto.ItemDto;
import com.campusswap.dto.ItemPublishDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.OssUtil;
import com.campusswap.utils.Result;
import com.campusswap.vo.ItemPublishVo;
import com.campusswap.vo.UpdateItemVo;
import com.campusswap.entity.*;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IItemService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.aliyun.oss.OSS;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.campusswap.utils.RedisConstants.*;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;

import lombok.extern.slf4j.Slf4j;

@Slf4j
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

    @Resource
    private OSS ossClient;

    @Autowired
    private UserMapper userMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private FavoriteMapper favoriteMapper;

    @Autowired
    private TradeOrderMapper tradeOrderMapper;

    private static final DefaultRedisScript<Long> deleteLock;
    static {
        deleteLock = new DefaultRedisScript<>();
        deleteLock.setLocation(new ClassPathResource("deleteLock.lua"));
        deleteLock.setResultType(Long.class);
    }

    /**
     * 根据条件查询商品列表
     *
     * @param itemDto
     * @return
     */
    @Override
    public Result getCommodities(ItemDto itemDto) {

        int page = itemDto.getPage() == null ? 1 : itemDto.getPage();
        int size = itemDto.getSize() == null ? 12 : itemDto.getSize();

        PageHelper.startPage(page, size);

        // ④ DB 查询 + 填充
        Page<Item> items = itemMapper.getCommoditiesByCondition(itemDto);
        fillImages(items);
        fillSellers(items);
        long total = items.getTotal();

        return Result.ok(items, total);
    }

    /**
     * 根据id获取商品详情
     *
     * @param id
     * @return
     */
    @Override
    public Result getCommodityById(Long id) {
        String cacheKey = COMMODITY_KEY + id;
        // 从缓存中查询商品详情
        String itemJson = stringRedisTemplate.opsForValue().get(cacheKey);
        long ttl = COMMODITY_TIME + ThreadLocalRandom.current().nextLong(0, 60);  // +0~60秒随机
        Item item = null;
        if (itemJson != null) {
            if ("null".equals(itemJson)) {
                return Result.fail("商品不存在");  // 命中空值标记直接返回
            }
            item = JSONUtil.toBean(itemJson, Item.class);
        } else {
            // 如果缓存中不存在，则从数据库中查询
            Boolean locked = stringRedisTemplate.opsForValue()
                    .setIfAbsent(COMMODITY_LOCK + id, id.toString(), COMMODITY_LOCK_TIME, TimeUnit.SECONDS);
            if(locked != null && locked){    //抢锁成功
                try{
                    // 从数据库中查询商品详情
                    item = loadItemFromDb(id, cacheKey, ttl);
                    }
                finally {
                    Long result = stringRedisTemplate.execute(deleteLock,
                            Collections.singletonList(COMMODITY_LOCK + id),
                            id.toString());
                    if (result != null && result == 1) {
                        log.info("释放锁成功 {}", id);
                    } else {
                        log.info("释放锁失败 {}", id);
                    }
                }
            }
            else {
                // 未抢到锁时不阻塞请求线程，直接查库兜底（查不到由下方统一返回失败）
                item = loadItemFromDb(id, cacheKey, ttl);
            }
        }
        // 全局 null 防护
        if (item == null) {
            return Result.fail("商品不存在");
        }

        // 分类名称与进行中订单不写入缓存：订单状态随时变化，需按请求实时计算
        if (item.getCategoryId() != null) {
            item.setCategoryName(itemMapper.getCategoryById(String.valueOf(item.getCategoryId())));
        }
        item.setActiveOrderId(tradeOrderMapper.selectActiveOrderId(item.getId()));

        //收藏状态
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            item.setFavorited(false);
            return Result.ok(item);
        }
        String favoriteKey = FAVORITE_KEY + userId + ":" + id;
        String isFavorite = stringRedisTemplate.opsForValue().get(favoriteKey);
        if ("1".equals(isFavorite)) {
            // 正标记也回查 DB，避免标记与库不一致时出现“已收藏但收藏数 0”
            boolean exists = favoriteMapper.exists(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, userId)
                    .eq(Favorite::getItemId, id)
                    .eq(Favorite::getDeleted, false));
            if (exists) {
                item.setFavorited(true);
            } else {
                item.setFavorited(false);
                stringRedisTemplate.opsForValue().set(favoriteKey, "0");
            }
        } else if ("0".equals(isFavorite)) {
            item.setFavorited(false);     // ✅ 否定标记短路，不查 DB
        } else {
            boolean exists = favoriteMapper.exists(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, userId)
                    .eq(Favorite::getItemId, id)
                    .eq(Favorite::getDeleted, false));
            if (exists) {
                item.setFavorited(true);
                stringRedisTemplate.opsForValue().set(favoriteKey, "1", FAVORITE_TIME, TimeUnit.MINUTES);
            } else {
                item.setFavorited(false);
                stringRedisTemplate.opsForValue().set(favoriteKey, "0", FAVORITE_TIME, TimeUnit.MINUTES);
            }
        }
        return Result.ok(item);
    }

    /**
     * 从数据库中加载商品详情并写入缓存
     */
    private Item loadItemFromDb(Long id, String cacheKey, long ttl) {
        Item item = this.lambdaQuery().eq(Item::getId, id).eq(Item::getDeleted, 0).one();
        if (item == null) {
            stringRedisTemplate.opsForValue().set(cacheKey, "null", COMMODITY_LOCK_NULL_TIME, TimeUnit.MINUTES);
            return null;
        }
        List<Item> list = new ArrayList<>();
        list.add(item);
        fillImages(list);
        fillSellers(list);
        stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(item), ttl, TimeUnit.MINUTES);
        return item;
    }
    /**
     * 发布商品
     *
     * @param itemPublishDto
     * @return
     */
    @Transactional
    @Override
    public Result publishCommodity(ItemPublishDto itemPublishDto) {
        // 纵深防御：即使拦截器规则被绕过，也不允许匿名写入 seller_id 为 null 的脏数据
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            return Result.fail("请先登录");
        }
        List<String> images = itemPublishDto.getImages();
        if (images == null || images.isEmpty()) {
            return Result.fail("至少上传一张图片");
        }
        String coverUrl = images.get(0);
        if (coverUrl == null || coverUrl.trim().isEmpty()) {
            return Result.fail("请上传商品封面");
        }
        // 保存商品信息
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
        // 先审后发：发布后进入待审核状态，审核通过（8.2）才置 ON_SALE 上架
        item.setStatus("PENDING_REVIEW");
        this.save(item);
        afterCommit(() -> {
            // 先审后发：商品仍为待审核状态，不写入商品缓存（审核通过后由 auditItem 写入）
            // 仅清理"我的商品"缓存，让卖家自己的列表立即刷新出"待审核"状态
            HashSet<String> myCommodityKeys = new HashSet<>();
            stringRedisTemplate.scan(ScanOptions.scanOptions()
                    .match(MY_COMMODITY_KEY + userId + ":*")
                    .build()
            ).forEachRemaining(myCommodityKeys::add);
            if (!myCommodityKeys.isEmpty()) {
                stringRedisTemplate.delete(myCommodityKeys);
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
        vo.setId(item.getId());
        return Result.ok(vo);
    }


    /**
     * 更新商品
     *
     * @param id
     * @param itemPublishDto
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result updateCommodity(Long id, ItemPublishDto itemPublishDto) {
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            return Result.fail("请先登录");
        }
        Item item = this.getById(id);
        // 校验商品是否存在
        if (item == null) {
            return Result.fail("商品不存在");
        }
        if (!Objects.equals(item.getSellerId(), userId)) {
            return Result.fail("无权限更新");
        }
        // 校验前置：任何校验失败都不得产生写入或删除旧图
        List<String> images = itemPublishDto.getImages();
        if (images == null || images.isEmpty()) {
            return Result.fail("至少上传一张图片");
        }
        // 查旧图片信息
        List<ItemImage> oldImages = itemImageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                .eq(ItemImage::getItemId, id).eq(ItemImage::getDeleted, false));
        // 更新商品信息
        itemMapper.updateCommodityById(id, itemPublishDto);
        // 删除旧图片信息
        itemImageMapper.deleteByItemId(id);

        // 保存新图片信息到item_image表中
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
        item = this.getById(id);
        Long categoryId = item.getCategoryId(); // 获取商品分类ID
        UpdateItemVo updateItemVo = new UpdateItemVo();
        BeanUtils.copyProperties(item, updateItemVo);

        afterCommit(() -> {
            // 删除旧图片缓存
            for (ItemImage oldImg : oldImages) {
                OssUtil.deleteOssFile(ossClient, ossBucket, ossEndpoint, oldImg.getUrl());
            }
            // 删除商品缓存和用户商品缓存
            cleaned(id, userId);
        });
        return Result.ok(updateItemVo);
    }

    /**
     * 更新商品状态
     *
     * @param id
     * @return
     */
    @Transactional
    @Override
    public Result updateCommodityStatus(Long id, String status) {
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            return Result.fail("请先登录");
        }
        // 校验商品是否存在
        Item item = this.getById(id);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        if (!Objects.equals(item.getSellerId(), userId)) {
            return Result.fail("无权限更新状态");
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
            // 删除商品缓存和用户商品缓存
            cleaned(id, userId);
        });
        return Result.ok();
    }

    /**
     * 删除商品
     *
     * @param id
     * @return
     */
    @Transactional
    @Override
    public Result deleteCommodity(Long id) {
        if (id == null) {
            return Result.fail("商品ID不能为空");
        }
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            return Result.fail("请先登录");
        }
        Item item = this.lambdaQuery()
                .eq(Item::getId, id)
                .eq(Item::getDeleted, false)
                .one();
        if (item == null) {
            return Result.fail("商品不存在");
        }
        if (!Objects.equals(item.getSellerId(), userId)) {
            return Result.fail("无权限删除");
        }
        List<String> imageUrls = itemImageMapper.selectList(
                new LambdaQueryWrapper<ItemImage>()
                        .eq(ItemImage::getItemId, id)
                        .eq(ItemImage::getDeleted, false)
        ).stream().map(ItemImage::getUrl).toList();

        this.lambdaUpdate()
                .eq(Item::getId, id)
                .set(Item::getDeleted, true)
                .update();

        itemImageMapper.deleteByItemId(id);

        favoriteMapper.delete(
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getItemId, id )
        );
        afterCommit(() -> {
            // 删除图片缓存
            for (String url : imageUrls) {
                OssUtil.deleteOssFile(ossClient, ossBucket, ossEndpoint, url);
            }
            // 删除商品缓存和用户商品缓存
            cleaned(id, userId);
            // 删除收藏缓存
            HashSet<String> favKeys = new HashSet<>();
            stringRedisTemplate.scan(ScanOptions.scanOptions()
                    .match(FAVORITE_KEY + "*:" + id)
                    .build()
            ).forEachRemaining(favKeys::add);
            if (!favKeys.isEmpty()) {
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
        page = page != null ? page : 1;
        size = size != null ? size : 10;
        Long userId = BaseContext.getUserId();
        String cacheKey = MY_COMMODITY_KEY + userId + ":" + status + ":p" + page + ":s" + size;
        String pageJson = stringRedisTemplate.opsForValue().get(cacheKey);
        if (pageJson != null) {
            Map<?, ?> map = JSONUtil.toBean(pageJson, Map.class);
            @SuppressWarnings("unchecked")
            List<Item> items = JSONUtil.toList((String) JSONUtil.toJsonStr(map.get("records")), Item.class);
            long total = ((Number) map.get("total")).longValue();
            fillImages(items);
            return Result.ok(items, total);
        }
        PageHelper.startPage(page, size);
        Page<Item> items = itemMapper.getMyCommodities(userId, status);
        if (items == null) {
            return Result.fail("无上架商品");
        }
        long total = items.getTotal();
        fillImages(items);
        Map<String, Object> pageResult = new HashMap<>();
        pageResult.put("records", items);
        pageResult.put("total", total);
        afterCommit(() -> {
            // 缓存商品列表
            stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(pageResult), COMMODITY_TIME, TimeUnit.MINUTES);
        });
        return Result.ok(items, total);
    }

    /**
     * 删除商品缓存和用户商品缓存
     * @param idLong
     * @param userId
     */
    private void cleaned(long idLong, Long userId) {
        // 删除商品缓存
        stringRedisTemplate.delete(COMMODITY_KEY + idLong);
        // 删除用户商品缓存
        HashSet<String> myCommodityKeys = new HashSet<>();
        stringRedisTemplate.scan(ScanOptions.scanOptions()
                .match(MY_COMMODITY_KEY + userId + ":*")
                .build()
        ).forEachRemaining(myCommodityKeys::add);
        if (!myCommodityKeys.isEmpty()) {
            stringRedisTemplate.delete(myCommodityKeys);
        }
    }

    /**
     * 根据商品列表填充图片信息
     *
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
     *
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

}