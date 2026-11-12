package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Review;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.ReviewMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 评价，路径与 openapi.json 对齐：/orders/{orderId}/reviews、/commodities/{id}/reviews、/users/{userId}/reviews
 */
@RestController
public class ReviewController {

    @Resource
    private ReviewMapper reviewMapper;

    @Resource
    private TradeOrderMapper orderMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private VoUtil voUtil;

    @PostMapping("/orders/{orderId}/reviews")
    public Result create(@PathVariable Long orderId, @RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!me.equals(o.getBuyerId()) && !me.equals(o.getSellerId())) {
            throw BizException.forbidden("无权评价该订单");
        }
        if (!"COMPLETED".equals(o.getStatus())) {
            throw BizException.conflict("订单完成后才能评价");
        }
        long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, orderId).eq(Review::getReviewerId, me));
        if (exists > 0) {
            throw BizException.conflict("已评价过该订单");
        }
        Integer rating = body.get("rating") == null ? null : Integer.valueOf(String.valueOf(body.get("rating")));
        if (rating == null || rating < 1 || rating > 5) {
            throw BizException.badRequest("评分需为 1~5");
        }
        boolean buyerSide = me.equals(o.getBuyerId());
        Review r = new Review()
                .setOrderId(orderId)
                .setItemId(o.getItemId())
                .setReviewerId(me)
                .setRevieweeId(buyerSide ? o.getSellerId() : o.getBuyerId())
                .setRole(buyerSide ? "BUYER_TO_SELLER" : "SELLER_TO_BUYER")
                .setRating(rating)
                .setTags(body.get("tags") == null ? "" : String.valueOf(body.get("tags")))
                .setContent(body.get("content") == null ? "" : String.valueOf(body.get("content")))
                .setAnonymous(Boolean.parseBoolean(String.valueOf(body.get("anonymous"))))
                .setStatus("VISIBLE")
                .setDeleted(false);
        reviewMapper.insert(r);
        refreshUserRating(r.getRevieweeId());
        return Result.ok(voUtil.reviewVO(r));
    }

    @GetMapping("/orders/{orderId}/reviews")
    public Result byOrder(@PathVariable Long orderId) {
        Long me = Auths.requireId();
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!me.equals(o.getBuyerId()) && !me.equals(o.getSellerId())) {
            throw BizException.forbidden("无权查看该订单评价");
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (Review r : reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, orderId).orderByDesc(Review::getCreatedAt))) {
            records.add(voUtil.reviewVO(r));
        }
        return Result.ok(records);
    }

    @GetMapping("/commodities/{id}/reviews")
    public Result byCommodity(@PathVariable Long id,
                              @RequestParam(defaultValue = "1") long page,
                              @RequestParam(defaultValue = "20") long size) {
        Page<Review> p = reviewMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)),
                new LambdaQueryWrapper<Review>().eq(Review::getItemId, id)
                        .eq(Review::getStatus, "VISIBLE").orderByDesc(Review::getCreatedAt));
        return Result.ok(pageVO(p));
    }

    @GetMapping("/users/{userId}/reviews")
    public Result byUser(@PathVariable Long userId,
                         @RequestParam(defaultValue = "1") long page,
                         @RequestParam(defaultValue = "20") long size) {
        Page<Review> p = reviewMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)),
                new LambdaQueryWrapper<Review>().eq(Review::getRevieweeId, userId)
                        .eq(Review::getStatus, "VISIBLE").orderByDesc(Review::getCreatedAt));
        return Result.ok(pageVO(p));
    }

    private Map<String, Object> pageVO(Page<Review> p) {
        List<Map<String, Object>> records = new ArrayList<>();
        for (Review r : p.getRecords()) {
            records.add(voUtil.reviewVO(r));
        }
        return VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records);
    }

    private void refreshUserRating(Long userId) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            return;
        }
        List<Review> reviews = reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                .eq(Review::getRevieweeId, userId).eq(Review::getStatus, "VISIBLE"));
        if (reviews.isEmpty()) {
            return;
        }
        int sum = 0;
        for (Review r : reviews) {
            sum += r.getRating() == null ? 0 : r.getRating();
        }
        u.setRatingCount(reviews.size());
        u.setRatingAvg(BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(reviews.size()), 1, RoundingMode.HALF_UP));
        userMapper.updateById(u);
    }

    private static long clamp(long size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
