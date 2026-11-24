package com.campusswap.service.impl;

import com.campusswap.DTO.TradeOrderDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.OrderIdUtil;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.TransactionAfterCommitUtil;
import com.campusswap.VO.OrderPageVo;
import com.campusswap.VO.PayVo;
import com.campusswap.VO.TradeOrderVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.TradeOrder;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.service.ITradeOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static com.campusswap.Utils.RedisConstants.*;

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
        if (item == null || !item.getStatus().equals("ON_SALE")) {
            return Result.fail("商品不存在");
        }
        // 判断用户是否为卖家
        Long sellerId = item.getSellerId();
        if (userId.equals(sellerId)) {
            return Result.fail( "不能购买自己的商品");
        }
        // 创建订单VO
        TradeOrderVo tradeOrderVo = new TradeOrderVo();
        String orderNo = OrderIdUtil.generateOrderId(LocalDate.now());
        tradeOrderVo.setOrderNo(orderNo);
        tradeOrderVo.setBuyerId(userId);
        tradeOrderVo.setSellerId(sellerId);
        tradeOrderVo.setItemId(commodityId);
        tradeOrderVo.setPrice(item.getPrice());
        tradeOrderVo.setStatus("PENDING_SELLER");
        tradeOrderVo.setConfirmDeadTime(LocalDateTime.now().plusHours(24).toString());
        item.setStatus("RESERVED");
        itemMapper.updateById(item);
        TradeOrder tradeOrder = new TradeOrder();
        BeanUtils.copyProperties(tradeOrderVo, tradeOrder);
        tradeOrder.setConfirmDeadline(LocalDateTime.now().plusHours(24));
        tradeOrder.setCommodityTitle(item.getTitle());
        tradeOrder.setCommodityCover(item.getCoverUrl());
        tradeOrder.setAgreePlace(tradeOrderDto.getTradePlace());
        tradeOrder.setStatus("PENDING_SELLER");
        tradeOrder.setRemark(tradeOrderDto.getRemark());
        tradeOrder.setRole("buyer");
        tradeOrderMapper.insert(tradeOrder);
        tradeOrderVo.setId(tradeOrder.getId());
        deleteRedisData(tradeOrder);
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
        List <TradeOrder> tradeOrderList = tradeOrderMapper.getByCondition(tradeIdList);
        List<OrderPageVo> orderPageVoList = tradeOrderList.stream().map(tradeOrder -> {
            OrderPageVo orderPageVo = new OrderPageVo();
            BeanUtils.copyProperties(tradeOrder, orderPageVo);
            String status1 = orderPageVo.getStatus();
            status1 = switch (status1) {
                case "PENDING_SELLER" -> "PENDING_PAYMENT";
                case "AGREED" -> "PENDING_SHIP";
                case "DELIVERED" -> "PAID";
                default -> status1;
            };
            orderPageVo.setStatus(status1);
            return orderPageVo;
        }).toList();
        return Result.ok(orderPageVoList,total);
    }

    /**
     * 获取订单详情
     */
    @Override
    public Result getOrderDetail(Integer orderId) {
        List<Long> tradeIdList = List.of((long) orderId);
        TradeOrder tradeOrderByCondition = tradeOrderMapper.getByCondition(tradeIdList).get(0);
        if (tradeOrderByCondition == null) {
            return Result.fail("订单不存在");
        }
        String status1 = tradeOrderByCondition.getStatus();
        status1 = switch (status1) {
            case "PENDING_SELLER" -> "PENDING_PAYMENT";
            case "AGREED" -> "PENDING_SHIP";
            case "DELIVERED" -> "PAID";
            default -> status1;
        };
        tradeOrderByCondition.setCommodityId(tradeOrderByCondition.getItemId());
        Item detailItem = itemMapper.selectById(tradeOrderByCondition.getItemId());
        if (detailItem != null) {
            tradeOrderByCondition.setTradeMode(detailItem.getTradeMode());
        }
        tradeOrderByCondition.setStatus(status1);
        return Result.ok(tradeOrderByCondition);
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
        if (!tradeOrder.getStatus().equals("PENDING_SELLER"))
        {
            return Result.fail("订单状态异常");
        }
        // 买家付款后进入「待发货」，由卖家发货或拒绝发货
        tradeOrder.setStatus("AGREED");
        tradeOrder.setAgreeTime(LocalDateTime.now());
        tradeOrderMapper.updateById(tradeOrder);
        PayVo payVo = new PayVo();
        payVo.setId(orderId);
        payVo.setOrderNo(tradeOrder.getOrderNo());
        payVo.setStatus("PENDING_SHIP");
        deleteRedisData(tradeOrder);
        return Result.ok(payVo);
    }

    /**
     * 取消订单
     */
    @Transactional
    @Override
    public Result cancelOrder(Integer orderId,String cancelReason) {
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!tradeOrder.getBuyerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!tradeOrder.getStatus().equals("PENDING_SELLER"))
        {
            return Result.fail("订单状态异常");
        }
        Long itemId = tradeOrder.getItemId();
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        item.setStatus("ON_SALE");
        itemMapper.updateById(item);
        tradeOrder.setStatus("CANCELLED");
        tradeOrder.setCancelReason(cancelReason);
        tradeOrder.setCancelBy("BUYER");
        tradeOrderMapper.updateById(tradeOrder);
        deleteRedisData(tradeOrder);
        return Result.ok();
    }

    /**
     * 确认收货
     */
    @Transactional
    @Override
    public Result confirmOrder(Integer orderId) {
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!tradeOrder.getBuyerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!tradeOrder.getStatus().equals("DELIVERED"))
        {
            return Result.fail("订单状态异常");
        }
        tradeOrder.setStatus("COMPLETED");
        tradeOrder.setCompletedAt(LocalDateTime.now());
        tradeOrderMapper.updateById(tradeOrder);
        Long itemId = tradeOrder.getItemId();
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        item.setStatus("SOLD");
        item.setSoldAt(LocalDateTime.now());
        itemMapper.updateById(item);
        deleteRedisData(tradeOrder);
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
        if (!tradeOrder.getSellerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!tradeOrder.getStatus().equals("AGREED")) {
            return Result.fail("订单状态异常");
        }
        tradeOrder.setStatus("DELIVERED");
        tradeOrder.setReceiveDeadline(LocalDateTime.now().plusHours(48));
        tradeOrderMapper.updateById(tradeOrder);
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
        if (!tradeOrder.getSellerId().equals(BaseContext.getUserId())) {
            return Result.fail("无权操作该订单");
        }
        if (!tradeOrder.getStatus().equals("AGREED")) {
            return Result.fail("订单状态异常");
        }
        Item item = itemMapper.selectById(tradeOrder.getItemId());
        if (item == null) {
            return Result.fail("商品不存在");
        }
        // 拒绝后商品重新上架
        item.setStatus("ON_SALE");
        itemMapper.updateById(item);
        tradeOrder.setStatus("REJECTED");
        tradeOrder.setRejectReason(rejectReason);
        tradeOrder.setCancelBy("SELLER");
        tradeOrderMapper.updateById(tradeOrder);
        deleteRedisData(tradeOrder);
        return Result.ok();
    }

    /**
     * 删除订单相关缓存数据
     * @param tradeOrder
     */
    private void deleteRedisData(TradeOrder tradeOrder) {
        TransactionAfterCommitUtil.afterCommit(() -> {
            stringRedisTemplate.delete(COMMODITY_KEY + tradeOrder.getItemId());
            Set<String> keys = stringRedisTemplate.keys(FAVORITE_KEY + tradeOrder.getBuyerId() + ":*");
            if (keys != null) {
                stringRedisTemplate.delete(keys);
            }
            Set<String> myCommodityKeys = stringRedisTemplate.keys(MY_COMMODITY_KEY + tradeOrder.getSellerId() + ":*");
            if (myCommodityKeys != null) {
                stringRedisTemplate.delete(myCommodityKeys);
            }
        });
    }

}
