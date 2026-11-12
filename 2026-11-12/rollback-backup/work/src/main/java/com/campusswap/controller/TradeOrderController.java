package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Item;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单，路径与 openapi.json 对齐：/orders、/orders/{orderId}/pay|cancel|confirm
 * 对外 4 状态（PENDING_PAYMENT/PAID/COMPLETED/CANCELLED）与库内 8 状态机在 VoUtil 中映射。
 */
@RestController
public class TradeOrderController {

    private static final DateTimeFormatter NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Resource
    private TradeOrderMapper orderMapper;

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private VoUtil voUtil;

    @PostMapping("/orders")
    @Transactional
    public Result create(@RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Long itemId = body.get("commodityId") == null ? null : Long.valueOf(String.valueOf(body.get("commodityId")));
        if (itemId == null) {
            throw BizException.badRequest("商品 ID 不能为空");
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            throw BizException.notFound("商品不存在");
        }
        if (me.equals(item.getSellerId())) {
            throw BizException.badRequest("不能购买自己发布的商品");
        }
        if (!"ON_SALE".equals(item.getStatus())) {
            throw BizException.conflict("商品当前不可购买");
        }
        long active = orderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getItemId, itemId)
                .in(TradeOrder::getStatus, List.of("PENDING_SELLER", "AGREED", "DELIVERED", "DISPUTED")));
        if (active > 0) {
            throw BizException.conflict("该商品已有进行中的订单");
        }

        TradeOrder o = new TradeOrder();
        o.setOrderNo("CS" + LocalDateTime.now().format(NO_FMT) + ThreadLocalRandom.current().nextInt(1000, 9999));
        o.setItemId(itemId);
        o.setBuyerId(me);
        o.setSellerId(item.getSellerId());
        o.setItemTitle(item.getTitle());
        o.setItemCover(item.getCoverUrl() == null ? "" : item.getCoverUrl());
        o.setPrice(item.getPrice());
        o.setStatus("PENDING_SELLER");
        o.setBuyerMessage(body.get("remark") == null ? null : String.valueOf(body.get("remark")));
        o.setAgreePlace(body.get("tradePlace") == null ? item.getLocation() : String.valueOf(body.get("tradePlace")));
        o.setConfirmDeadline(LocalDateTime.now().plusMinutes(30));
        o.setDeleted(false);
        orderMapper.insert(o);

        item.setStatus("RESERVED");
        itemMapper.updateById(item);

        Map<String, Object> data = voUtil.orderVO(o);
        data.put("expireAt", o.getConfirmDeadline());
        return Result.ok(data);
    }

    @GetMapping("/orders")
    public Result list(@RequestParam(defaultValue = "buyer") String role,
                       @RequestParam(required = false) String status,
                       @RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "20") long size) {
        Long me = Auths.requireId();
        LambdaQueryWrapper<TradeOrder> w = new LambdaQueryWrapper<>();
        if ("seller".equalsIgnoreCase(role)) {
            w.eq(TradeOrder::getSellerId, me);
        } else {
            w.eq(TradeOrder::getBuyerId, me);
        }
        if (status != null && !status.isBlank()) {
            switch (status) {
                case "PENDING_PAYMENT" -> w.in(TradeOrder::getStatus, List.of("PENDING_SELLER"));
                case "PAID" -> w.in(TradeOrder::getStatus, List.of("AGREED", "DELIVERED", "DISPUTED"));
                case "COMPLETED" -> w.in(TradeOrder::getStatus, List.of("COMPLETED"));
                case "CANCELLED" -> w.in(TradeOrder::getStatus, List.of("CANCELLED", "REJECTED", "EXPIRED"));
                default -> w.in(TradeOrder::getStatus, List.of(status));
            }
        }
        w.orderByDesc(TradeOrder::getCreatedAt);
        Page<TradeOrder> p = orderMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        List<Map<String, Object>> records = new ArrayList<>();
        for (TradeOrder o : p.getRecords()) {
            records.add(voUtil.orderVO(o));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @GetMapping("/orders/{orderId}")
    public Result detail(@PathVariable Long orderId) {
        Long me = Auths.requireId();
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!me.equals(o.getBuyerId()) && !me.equals(o.getSellerId())) {
            throw BizException.forbidden("无权查看该订单");
        }
        Map<String, Object> data = voUtil.orderVO(o);
        Item item = itemMapper.selectById(o.getItemId());
        data.put("commodityDescription", item == null ? null : item.getDescription());
        data.put("buyerAvatar", avatar(o.getBuyerId()));
        data.put("sellerAvatar", avatar(o.getSellerId()));
        return Result.ok(data);
    }

    @PostMapping("/orders/{orderId}/pay")
    public Result pay(@PathVariable Long orderId) {
        Long me = Auths.requireId();
        TradeOrder o = mustParticipant(orderId, me);
        if (!me.equals(o.getBuyerId())) {
            throw BizException.forbidden("只有买家可以支付");
        }
        if (!"PENDING_SELLER".equals(o.getStatus())) {
            throw BizException.conflict("当前状态不可支付");
        }
        o.setStatus("AGREED");
        orderMapper.updateById(o);
        return Result.ok(voUtil.orderVO(o));
    }

    @PostMapping("/orders/{orderId}/cancel")
    @Transactional
    public Result cancel(@PathVariable Long orderId, @RequestBody(required = false) Map<String, Object> body) {
        Long me = Auths.requireId();
        TradeOrder o = mustParticipant(orderId, me);
        if (!"PENDING_SELLER".equals(o.getStatus()) && !"AGREED".equals(o.getStatus())) {
            throw BizException.conflict("当前状态不可取消");
        }
        o.setStatus("CANCELLED");
        o.setCancelBy(me.equals(o.getBuyerId()) ? "BUYER" : "SELLER");
        o.setCancelReason(body == null || body.get("reason") == null ? "用户取消" : String.valueOf(body.get("reason")));
        orderMapper.updateById(o);

        Item item = itemMapper.selectById(o.getItemId());
        if (item != null && "RESERVED".equals(item.getStatus())) {
            item.setStatus("ON_SALE");
            itemMapper.updateById(item);
        }
        return Result.ok(voUtil.orderVO(o));
    }

    @PostMapping("/orders/{orderId}/confirm")
    @Transactional
    public Result confirm(@PathVariable Long orderId) {
        Long me = Auths.requireId();
        TradeOrder o = mustParticipant(orderId, me);
        if (!me.equals(o.getBuyerId())) {
            throw BizException.forbidden("只有买家可以确认收货");
        }
        if (!"AGREED".equals(o.getStatus()) && !"DELIVERED".equals(o.getStatus())) {
            throw BizException.conflict("当前状态不可确认收货");
        }
        o.setStatus("COMPLETED");
        o.setCompletedAt(LocalDateTime.now());
        orderMapper.updateById(o);

        Item item = itemMapper.selectById(o.getItemId());
        if (item != null) {
            item.setStatus("SOLD");
            item.setSoldAt(LocalDateTime.now());
            itemMapper.updateById(item);
        }
        User seller = userMapper.selectById(o.getSellerId());
        if (seller != null) {
            seller.setSoldCount((seller.getSoldCount() == null ? 0 : seller.getSoldCount()) + 1);
            userMapper.updateById(seller);
        }
        return Result.ok(voUtil.orderVO(o));
    }

    private TradeOrder mustParticipant(Long orderId, Long me) {
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!me.equals(o.getBuyerId()) && !me.equals(o.getSellerId())) {
            throw BizException.forbidden("无权操作该订单");
        }
        return o;
    }

    private String avatar(Long userId) {
        User u = userId == null ? null : userMapper.selectById(userId);
        return u == null ? null : u.getAvatarUrl();
    }

    private static long clamp(long size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
