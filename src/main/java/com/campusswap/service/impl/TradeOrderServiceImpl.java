package com.campusswap.service.impl;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.campusswap.dto.TradeOrderDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.OrderIdUtil;
import com.campusswap.utils.Result;
import com.campusswap.vo.NotificationVo;
import com.campusswap.vo.OrderPageVo;
import com.campusswap.vo.PayVo;
import com.campusswap.vo.TradeOrderVo;
import com.campusswap.websocket.ChatSocketHandler;
import com.campusswap.entity.Item;
import com.campusswap.entity.Notification;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.INotificationService;
import com.campusswap.service.ITradeOrderService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import jakarta.annotation.Nonnull;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static com.campusswap.utils.RedisConstants.*;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;

/**
 * <p>
 * 交易订单 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class TradeOrderServiceImpl extends ServiceImpl<TradeOrderMapper, TradeOrder> implements ITradeOrderService {

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private TradeOrderMapper tradeOrderMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private ChatSocketHandler chatSocketHandler;
    /**
     * 创建订单
     * @param tradeOrderDto
     * @return
     */
    @Transactional
    @Override
    public Result createOrder(TradeOrderDto tradeOrderDto) {
        // 获取当前用户ID
        Long userId = BaseContext.getUserId();
        // 获取商品ID
        Long commodityId = tradeOrderDto.getCommodityId();
        // 获取商品信息
        Item item = itemMapper.selectById(commodityId);
        // 判断商品是否存在且状态是否为上架
        if (item == null || !"ON_SALE".equals(item.getStatus())) {
            return Result.fail("商品不存在");
        }
        // 过期商品不允许下单（定时任务尚未下架的时间窗内也能拦住）
        if (item.getExpireAt() != null && item.getExpireAt().isBefore(LocalDateTime.now())) {
            return Result.fail("商品已过期");
        }
        // 判断用户是否为卖家
        Long sellerId = item.getSellerId();
        if (userId.equals(sellerId)) {
            return Result.fail( "不能购买自己的商品");
        }
        // 判断商品是否已被预定
        int rows = itemMapper.reserveItem(commodityId);
        if (rows == 0) {
            return Result.fail("商品已被预定");
        }
        Item itemNew = itemMapper.selectById(commodityId);  // 重新查最新数据
        // 创建订单VO
        TradeOrderVo tradeOrderVo = new TradeOrderVo();
        String orderNo = OrderIdUtil.generateOrderId(LocalDate.now());
        tradeOrderVo.setOrderNo(orderNo);
        tradeOrderVo.setBuyerId(userId);
        tradeOrderVo.setSellerId(sellerId);
        tradeOrderVo.setItemId(commodityId);
        tradeOrderVo.setPrice(itemNew.getPrice());
        tradeOrderVo.setStatus("PENDING_SELLER");
        tradeOrderVo.setConfirmDeadTime(LocalDateTime.now().plusHours(24).toString());
        TradeOrder tradeOrder = new TradeOrder();
        BeanUtils.copyProperties(tradeOrderVo, tradeOrder);
        tradeOrder.setConfirmDeadline(LocalDateTime.now().plusHours(24));
        tradeOrder.setCommodityTitle(itemNew.getTitle());
        tradeOrder.setCommodityCover(itemNew.getCoverUrl());
        tradeOrder.setAgreePlace(tradeOrderDto.getTradePlace());
        tradeOrder.setStatus("PENDING_SELLER");
        tradeOrder.setRemark(tradeOrderDto.getRemark());
        tradeOrder.setRole("buyer");
        // 进行中标记：同一商品只能存在一条 active_flag=1 的订单（配合唯一索引）
        tradeOrder.setActiveFlag(1);
        try {
            tradeOrderMapper.insert(tradeOrder);
        } catch (DuplicateKeyException e) {
            // 唯一索引兜底：并发下同一商品被重复下单，回滚商品预定状态
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            return Result.fail("商品已被预定");
        }
        tradeOrderVo.setId(tradeOrder.getId());
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            stringRedisTemplate.opsForValue().set(ORDER_KEY + tradeOrder.getId(),JSONUtil.toJsonStr(tradeOrder), ORDER_TIME, TimeUnit.MINUTES);
        });
        return Result.ok(tradeOrderVo);
    }

    /**
     * 获取订单
     * @param role
     * @param status
     * @return
     */
    @Override
    public Result getOrders(String role, String status, Integer page, Integer size) {
        // 处理分页参数
        page=page==null?1:page;
        size=size==null?10:size;
        // 处理状态
        if (status == null) {
            status = "";
        }
        boolean paidFilter = false;
        switch (status){
            case "PENDING_PAYMENT":
                status="PENDING_SELLER";
                break;
            case "PENDING_SHIP":
                status="AGREED";
                break;
            case "PAID":
                paidFilter = true;
                break;
        }
        // 获取当前用户ID
        Long userId = BaseContext.getUserId();
        // 构建Redis缓存键
        String orderKey = ORDER_LIST_KEY + BaseContext.getUserId() + ":" + role + ":" + status + ":" + page + ":" + size;
        // 从Redis缓存中获取订单列表（同时包含 records 与 total）
        String orderDetail = stringRedisTemplate.opsForValue().get(orderKey);
        if (orderDetail != null) {
            JSONObject cached = JSONUtil.parseObj(orderDetail);
            List<OrderPageVo> cachedList = cached.getJSONArray("records").toList(OrderPageVo.class);
            long cachedTotal = cached.getLong("total", (long) cachedList.size());
            return Result.ok(cachedList, cachedTotal);
        }
        // 开启分页
        PageHelper.startPage(page, size);
        // 分页查询订单
        var queryWrapper = this.lambdaQuery();
        // 根据角色过滤订单
        if ("seller".equals(role)) {
            queryWrapper.eq(TradeOrder::getSellerId, userId);
        } else {
            queryWrapper.eq(TradeOrder::getBuyerId, userId);
        }
        // 根据状态过滤订单
        if (paidFilter) {
            queryWrapper.in(TradeOrder::getStatus, List.of("DELIVERED"));
        } else if (status != null && !status.isEmpty()) {
            queryWrapper.eq(TradeOrder::getStatus, status);
        }
        // 执行分页查询
        Page<TradeOrder> tradeOrdersList = (Page<TradeOrder>) queryWrapper.orderByDesc(TradeOrder::getCreatedAt).list();
        long total = tradeOrdersList.getTotal();
        List<Long> tradeIdList = tradeOrdersList.stream().map(tradeOrder -> {
            Long tradeId = tradeOrder.getId();
            return tradeId;
        }).toList();
        if (tradeIdList.isEmpty()) {
            // 空列表时不能拼 WHERE id IN，直接返回空页
            return Result.ok(List.of(), total);
        }
        List <TradeOrder> tradeOrderList = tradeOrderMapper.getByCondition(tradeIdList);
        List<OrderPageVo> orderPageVoList = tradeOrderList.stream().map(tradeOrder -> {
            OrderPageVo orderPageVo = new OrderPageVo();
            BeanUtils.copyProperties(tradeOrder, orderPageVo);
            String status1 = getStatus(tradeOrder);
            orderPageVo.setStatus(status1);
            // 支付窗口：下单后 30 分钟
            if (tradeOrder.getCreatedAt() != null) {
                orderPageVo.setExpireAt(tradeOrder.getCreatedAt().plusMinutes(30));
            }
            return orderPageVo;
        }).toList();
        // 将订单列表（records + total）存入Redis缓存
        Map<String, Object> pageResult = new HashMap<>();
        pageResult.put("records", orderPageVoList);
        pageResult.put("total", total);
        afterCommit(() -> {
            stringRedisTemplate.opsForValue().set(orderKey, JSONUtil.toJsonStr(pageResult), ORDER_TIME, TimeUnit.MINUTES);
        });
        return Result.ok(orderPageVoList,total);
    }

    /**
     * 获取订单详情
     */
    @Override
    public Result getOrderDetail(Integer orderId) {
        if (orderId == null) {
            return Result.fail("订单ID不能为空");
        }
        // 先从Redis中获取订单详情
        String orderDetail = stringRedisTemplate.opsForValue().get(ORDER_DETAIL_KEY + orderId);
        if (orderDetail != null) {
            TradeOrder tradeOrder = JSONUtil.toBean(orderDetail, TradeOrder.class);
            // 缓存命中同样要做归属校验，不能绕过
            if (!isOrderParticipant(tradeOrder)) {
                return Result.fail("无权查看该订单");
            }
            tradeOrder.setStatus(getStatus(tradeOrder));
            return Result.ok(tradeOrder);
        }
        // 查询订单详情从数据库中获取
        List<Long> tradeIdList = List.of((long) orderId);
        List<TradeOrder> tradeOrderByCondition = tradeOrderMapper.getByCondition(tradeIdList);
        if (tradeOrderByCondition == null || tradeOrderByCondition.isEmpty()) {

            return Result.fail("订单不存在");
        }
        TradeOrder tradeOrder = tradeOrderByCondition.get(0);
        // 归属校验：只有买家或卖家本人可以查看
        if (!isOrderParticipant(tradeOrder)) {
            return Result.fail("无权查看该订单");
        }
        // 封装订单详情
        Long itemId = tradeOrder.getItemId();
        if(itemId == null){
            return Result.fail("商品不存在");
        }
        tradeOrder.setCommodityId(itemId);
        Item detailItem = itemMapper.selectById(itemId);
        if (detailItem != null) {
            tradeOrder.setTradeMode(detailItem.getTradeMode());
        }
        // 将订单详情存入Redis缓存
        afterCommit(() -> {
            stringRedisTemplate.opsForValue().set(ORDER_DETAIL_KEY + orderId, JSONUtil.toJsonStr(tradeOrder), ORDER_TIME, TimeUnit.MINUTES);
        });
        String status1 = getStatus(tradeOrder);
        tradeOrder.setStatus(status1);
        return Result.ok(tradeOrder);
    }

    /**
     * 判断当前登录用户是否为订单的买家或卖家
     */
    private boolean isOrderParticipant(TradeOrder tradeOrder) {
        Long userId = BaseContext.getUserId();
        if (userId == null || tradeOrder == null) {
            return false;
        }
        return userId.equals(tradeOrder.getBuyerId()) || userId.equals(tradeOrder.getSellerId());
    }

    /**
     * 获取订单状态
     * @param tradeOrder
     * @return
     */
    @Nonnull
    private static String getStatus(TradeOrder tradeOrder) {
        String status1 = tradeOrder.getStatus();
        status1 = switch (status1) {
            case "PENDING_SELLER" -> "PENDING_PAYMENT";
            case "AGREED" -> "PENDING_SHIP";
            case "DELIVERED" -> "PAID";
            default -> status1;
        };
        return status1;
    }

    /**
     * 模拟支付订单
     */
    @Transactional
    @Override
    public Result payOrder(Integer orderId) {
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!tradeOrder.getBuyerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!"PENDING_SELLER".equals(tradeOrder.getStatus()))
        {
            return Result.fail("订单状态异常");
        }
        // 买家付款后进入「待发货」，由卖家发货或拒绝发货
        PayVo payVo = new PayVo();
        tradeOrder.setStatus("AGREED");
        tradeOrder.setAgreeTime(LocalDateTime.now());
        int i = tradeOrderMapper.payOrderOptimistic(tradeOrder.getId(), BaseContext.getUserId());
        if(i == 0){
            TradeOrder tradeOrderForCheck = tradeOrderMapper.selectById(orderId);
            if (tradeOrderForCheck == null) {
                return Result.fail("订单不存在");
            }
            if (!BaseContext.getUserId().equals(tradeOrderForCheck.getBuyerId())) {
                return Result.fail("无权操作此订单");
            }
            // 状态不对：看看当前是什么状态，给出精准提示
            String status = tradeOrderForCheck.getStatus();
            if ("AGREED".equals(status)) {
                return Result.fail("订单已支付过");
            }
            if ("CANCELLED".equals(status)) {
                return Result.fail("订单已取消");
            }
            return Result.fail("订单当前状态不允许此操作，当前状态：" + status);
        }
        payVo.setId(orderId);
        payVo.setOrderNo(tradeOrder.getOrderNo());
        payVo.setStatus("PENDING_SHIP");
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            Long userId = tradeOrder.getSellerId();
            String content = "您的订单" + tradeOrder.getOrderNo() + "已支付，请尽快发货";
            notifyUser(tradeOrder, userId, content, "ORDER_PAID");
        });
        return Result.ok(payVo);
    }

    /**
     * 取消订单
     */
    @Transactional
    @Override
    public Result cancelOrder(Integer orderId,String cancelReason) {
        if (orderId == null) {
            return Result.fail("订单ID不能为空");
        }
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!BaseContext.getUserId().equals(tradeOrder.getBuyerId())) {
            return Result.fail("无权操作该订单");
        }
        if (!"PENDING_SELLER".equals(tradeOrder.getStatus()))
        {
            return Result.fail("订单状态异常");
        }
        // 先校验商品，再做更新：事务内任何失败都不能留下半成品数据
        Item item = itemMapper.selectById(tradeOrder.getItemId());
        if (item == null) {
            return Result.fail("商品不存在");
        }
        int i = tradeOrderMapper.cancelOrderOptimistic(tradeOrder.getId(), cancelReason);
        if(i == 0){
            return Result.fail("订单状态异常，请稍后重试");
        }
        // 只恢复商品状态字段，且仅当商品仍处于已预定时生效，避免整行覆盖
        itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, item.getId())
                .eq(Item::getStatus, "RESERVED")
                .set(Item::getStatus, "ON_SALE")
                .set(Item::getUpdatedAt, LocalDateTime.now()));
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            Long userId = tradeOrder.getSellerId();
            String content = "您的订单" + tradeOrder.getOrderNo() + "已取消，取消原因：" + cancelReason;
            notifyUser(tradeOrder, userId, content, "ORDER_CANCELLED");
        });
        return Result.ok();
    }

    /**
     * 确认收货
     */
    @Transactional
    @Override
    public Result confirmOrder(Integer orderId) {
        if (orderId == null) {
            return Result.fail("订单ID不能为空");
        }
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!tradeOrder.getBuyerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!"DELIVERED".equals(tradeOrder.getStatus()))
        {
            return Result.fail("订单状态异常");
        }
        // 先校验商品与卖家，再做任何写操作
        Long itemId = tradeOrder.getItemId();
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        User seller = userMapper.selectById(tradeOrder.getSellerId());
        if (seller == null) {
            return Result.fail("用户不存在");
        }
        int i = tradeOrderMapper.confirmOrderOptimistic(tradeOrder.getId());
        if(i == 0){
            return Result.fail("订单状态异常，请稍后重试");
        }
        // 只改商品状态字段：0 行说明被并发改过，必须抛异常回滚订单更新
        int itemRows = itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, itemId)
                .eq(Item::getStatus, "RESERVED")
                .set(Item::getStatus, "SOLD")
                .set(Item::getSoldAt, LocalDateTime.now())
                .set(Item::getUpdatedAt, LocalDateTime.now()));
        if (itemRows == 0) {
            throw new IllegalStateException("商品状态更新失败，回滚订单确认: orderId=" + orderId);
        }
        // 卖家信誉度加10、累计卖出数加1：数据库端原子自增，避免读改写丢失更新
        int userRows = userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, tradeOrder.getSellerId())
                .setSql("sold_count = COALESCE(sold_count, 0) + 1, credit_score = COALESCE(credit_score, 0) + 10"));
        if (userRows == 0) {
            throw new IllegalStateException("卖家统计更新失败，回滚订单确认: orderId=" + orderId);
        }
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            // 卖家统计已变化，缓存必须失效
            evictUserCache(seller);
            Long userId = tradeOrder.getSellerId();
            String content = "您的订单" + tradeOrder.getOrderNo() + "已确认收货";
            notifyUser(tradeOrder, userId, content, "ORDER_COMPLETED");
        });
        return Result.ok();
    }

    /**
     * 卖家发货
     */
    @Transactional
    @Override
    public Result shipOrder(Integer orderId) {
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!BaseContext.getUserId().equals(tradeOrder.getSellerId())) {
            return Result.fail("无权操作该订单");
        }
        if (!"AGREED".equals(tradeOrder.getStatus())) {
            return Result.fail("订单状态异常");
        }
        tradeOrder.setStatus("DELIVERED");
        tradeOrder.setReceiveDeadline(LocalDateTime.now().plusHours(48));
        int i = tradeOrderMapper.shipOrderOptimistic(tradeOrder.getId());
        if (i == 0) {
            return Result.fail("订单状态异常，请稍后重试");
        }
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            Long userId = tradeOrder.getBuyerId();
            String content = "您的订单" + tradeOrder.getOrderNo() + "已发货";
            notifyUser(tradeOrder, userId, content, "ORDER_SHIPPED");
        });
        return Result.ok();
    }



    /**
     * 卖家拒绝发货
     */
    @Transactional
    @Override
    public Result rejectOrder(Integer orderId, String rejectReason) {
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!BaseContext.getUserId().equals(tradeOrder.getSellerId())) {
            return Result.fail("无权操作该订单");
        }
        if (!"AGREED".equals(tradeOrder.getStatus())) {
            return Result.fail("订单状态异常");
        }

        // 先校验商品，再做任何写操作
        Item item = itemMapper.selectById(tradeOrder.getItemId());
        if (item == null) {
            return Result.fail("商品不存在");
        }
        int i = tradeOrderMapper.rejectOrderOptimistic(tradeOrder.getId(), rejectReason);
        if(i == 0){
            return Result.fail("订单状态异常，请稍后重试");
        }
        // 拒绝后商品重新上架：只改状态字段，并限定仍处于已预定
        itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                .eq(Item::getId, item.getId())
                .eq(Item::getStatus, "RESERVED")
                .set(Item::getStatus, "ON_SALE")
                .set(Item::getUpdatedAt, LocalDateTime.now()));
        deleteRedisData(tradeOrder);
        afterCommit(() -> {
            Long userId = tradeOrder.getBuyerId();
            String content = "您的订单" + tradeOrder.getOrderNo() + "已拒绝，拒绝原因：" + rejectReason;
            notifyUser(tradeOrder, userId, content, "ORDER_UPDATED");
        });
        return Result.ok();
    }

    /**
     * 通知用户订单状态更新
     * @param tradeOrder
     * @param userId
     * @param content
     * @param type
     */
    private void notifyUser(TradeOrder tradeOrder,Long userId,String content,String type) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setTitle("订单状态更新");
        notification.setContent(content);
        notification.setReadFlag(false);
        notification.setRefId(tradeOrder.getId());
        notification.setCreatedAt(LocalDateTime.now());
        notification.setUpdatedAt(LocalDateTime.now());
        notificationService.save(notification);
        NotificationVo notificationVo = new NotificationVo();
        BeanUtils.copyProperties(notification, notificationVo);
        Map<String, Object> map = new HashMap<>();
        map.put("type","NOTIFICATION");
        map.put("data",notificationVo);
        chatSocketHandler.sendToUser(userId, JSONUtil.toJsonStr(map));
    }


    /**
     * 删除订单相关缓存数据
     * @param tradeOrder
     */
    private void deleteRedisData(TradeOrder tradeOrder) {
        afterCommit(() -> {
            // 删除商品缓存
            stringRedisTemplate.delete(COMMODITY_KEY + tradeOrder.getItemId());

            // 删除买家收藏缓存
            cleanKeys(FAVORITE_KEY + tradeOrder.getBuyerId() + ":*");

            // 删除卖家商品缓存
            cleanKeys(MY_COMMODITY_KEY + tradeOrder.getSellerId() + ":*");

            // 删除订单缓存
            stringRedisTemplate.delete(ORDER_KEY + tradeOrder.getId());

            // 删除订单详情缓存
            stringRedisTemplate.delete(ORDER_DETAIL_KEY + tradeOrder.getId());

            // 删除买家订单列表缓存
            cleanKeys(ORDER_LIST_KEY + tradeOrder.getBuyerId() + ":*");

            // 删除卖家订单列表缓存
            cleanKeys(ORDER_LIST_KEY + tradeOrder.getSellerId() + ":*");
        });
    }
    private void cleanKeys(String pattern) {
        HashSet<String> keys = new HashSet<>();
        try (var cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                .match(pattern)
                .count(100)
                .build())) {
            cursor.forEachRemaining(keys::add);
        }
        if (!keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }

    /**
     * 用户统计（信誉度/卖出数）变化后清理用户缓存
     */
    private void evictUserCache(User user) {
        if (user == null || user.getId() == null) {
            return;
        }
        stringRedisTemplate.delete(USER_KEY + user.getId());
        if (user.getNickname() != null) {
            stringRedisTemplate.delete(USER_KEY + "nick:" + user.getNickname());
        }
        if (user.getStudentNo() != null) {
            stringRedisTemplate.delete(USER_KEY + "no:" + user.getStudentNo());
        }
    }
}