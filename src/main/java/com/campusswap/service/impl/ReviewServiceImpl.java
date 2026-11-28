package com.campusswap.service.impl;

import com.campusswap.DTO.ReviewDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.ReviewVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.Review;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.ReviewMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IReviewService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * <p>
 * 评价 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class ReviewServiceImpl extends ServiceImpl<ReviewMapper, Review> implements IReviewService {

    @Autowired
    private TradeOrderMapper tradeOrderMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ItemMapper itemMapper;
    /**
     * 提交评价
     */
    public Result submitReview(Long orderId, ReviewDto reviewDto) {
        if (orderId == null) {
            return Result.fail("订单ID不能为空");
        }
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail("用户未登录");
        }
        if (reviewDto == null){
            return Result.ok();
        }
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!tradeOrder.getBuyerId().equals(userId) && !tradeOrder.getSellerId().equals(userId)) {
            return Result.fail("无权限查看该订单的评价");
        }
        if (!tradeOrder.getStatus().equals("COMPLETED")) {
            return Result.fail("订单状态错误");
        }
        Integer rating = reviewDto.getRating();
        if (rating == null || rating < 1 || rating > 5) {
            return Result.fail("评分必须在 1 到 5 之间");
        }
        Review review = new Review();
        String reviewerNickname;
        String reviewerAvatar;
        review.setOrderId(orderId);
        review.setItemId(tradeOrder.getItemId());
        Long revieweeId; // 评价对象的 ID
        if (userId.equals(tradeOrder.getSellerId())) {
            review.setRole("SELLER_TO_BUYER");
            review.setReviewerId(tradeOrder.getSellerId());
            reviewerNickname = userMapper.selectById(tradeOrder.getSellerId()).getNickname();
            reviewerAvatar = userMapper.selectById(tradeOrder.getSellerId()).getAvatarUrl();
            revieweeId = tradeOrder.getBuyerId();
            review.setRevieweeId(revieweeId);
        } else {
            review.setRole("BUYER_TO_SELLER");
            review.setReviewerId(tradeOrder.getBuyerId());
            reviewerNickname = userMapper.selectById(tradeOrder.getBuyerId()).getNickname();
            reviewerAvatar = userMapper.selectById(tradeOrder.getBuyerId()).getAvatarUrl();
            revieweeId = tradeOrder.getSellerId();
            review.setRevieweeId(revieweeId);
        }
        review.setRating(rating);
        review.setContent(reviewDto.getContent());
        review.setTags(Arrays.toString(reviewDto.getTags()));
        review.setAnonymous(reviewDto.getAnonymous());
        review.setDeleted(false);
        review.setStatus("VISIBLE");
        review.setCreatedAt(LocalDateTime.now());
        review.setUpdatedAt(LocalDateTime.now());
        this.save(review);
        ReviewVo reviewVo = new ReviewVo();
        BeanUtils.copyProperties(review, reviewVo);
        reviewVo.setReviewerNickname(reviewerNickname);
        reviewVo.setReviewerAvatar(reviewerAvatar);
        User user = userMapper.selectById(revieweeId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        BigDecimal ratingAvg = user.getRatingAvg();
        Integer ratingCount = user.getRatingCount(); // 获取用户评价数
        if (ratingCount == null) {
            ratingCount = 0;
        }
        BigDecimal ratingAvg2;
        // 更新用户平均星级
        if(ratingAvg==null)
        {
            ratingAvg2 = BigDecimal.valueOf(rating);
        }
        else {
            ratingAvg2= (ratingAvg.multiply(BigDecimal.valueOf(ratingCount))
                    .add(BigDecimal.valueOf(rating))).divide(BigDecimal.valueOf(ratingCount + 1), 1, BigDecimal.ROUND_HALF_UP);
        }
        user.setRatingAvg(ratingAvg2);
        user.setRatingCount(ratingCount + 1);
        userMapper.updateById(user);
        return Result.ok(reviewVo);
    }

    /**
     * 获取评价
     */
    public Result getReviews(Long orderId) {
        if (orderId == null) {
            return Result.fail("订单ID不能为空");
        }
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null) {
            return Result.fail("用户未登录");
        }
        TradeOrder tradeOrder = tradeOrderMapper.selectById(orderId);
        if (tradeOrder == null) {
            return Result.fail("订单不存在");
        }
        if (!userId.equals(tradeOrder.getBuyerId()) && !userId.equals(tradeOrder.getSellerId())) {
            return Result.fail("无权限查看该订单的评价");
        }
        List<Review> reviews = this.lambdaQuery().eq(Review::getOrderId, orderId)
                .eq(Review::getDeleted, false)
                .eq(Review::getStatus, "VISIBLE")
                .list();
        return Result.ok(toReviewVos(reviews));
    }

    /**
     * 获取商品评价
     */
    public Result getCommodityReviews(Long itemId, Integer pageNum, Integer pageSize) {
        if (itemId == null) {
            return Result.fail("商品ID不能为空");
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        pageNum = pageNum == null ? 1 : pageNum;
        pageSize = pageSize == null ? 10 : pageSize;
        PageHelper.startPage(pageNum, pageSize);
        Page<Review> reviews = (Page<Review>) this.lambdaQuery().eq(Review::getItemId, itemId)
                .eq(Review::getDeleted, false)
                .eq(Review::getStatus, "VISIBLE")
                .list();
        return Result.ok(toReviewVos(reviews), reviews.getTotal());
    }

    /**
     * 查看用户评价列表
     */
    public Result getUserReviews(Long userId, Integer pageNum, Integer pageSize) {
        if (userId == null) {
            return Result.fail("用户ID不能为空");
        }
        pageNum = pageNum == null ? 1 : pageNum;
        pageSize = pageSize == null ? 10 : pageSize;
        PageHelper.startPage(pageNum, pageSize);
        Page<Review> reviews = (Page<Review>) this.lambdaQuery().eq(Review::getReviewerId, userId)
                .eq(Review::getDeleted, false)
                .eq(Review::getStatus, "VISIBLE")
                .list();
        return Result.ok(toReviewVos(reviews), reviews.getTotal());
    }

    /**
     * 组装 VO：批量补齐评价人昵称/头像，并把 tags 字符串解析成数组
     */
    private List<ReviewVo> toReviewVos(List<Review> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return List.of();
        }
        List<Long> reviewerIds = reviews.stream()
                .map(Review::getReviewerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, User> userMap = reviewerIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(reviewerIds).stream()
                    .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));
        return reviews.stream().map(review -> {
            ReviewVo reviewVo = new ReviewVo();
            BeanUtils.copyProperties(review, reviewVo);
            User reviewer = userMap.get(review.getReviewerId());
            if (reviewer != null) {
                reviewVo.setReviewerNickname(reviewer.getNickname());
                reviewVo.setReviewerAvatar(reviewer.getAvatarUrl());
            }
            reviewVo.setTags(parseTags(review.getTags()));
            // createdAt 两边都是 LocalDateTime，BeanUtils 已自动复制，无需手动处理
            return reviewVo;
        }).toList();
    }

    /**
     * review.tags 存的是 Arrays.toString 的结果（形如 "[描述相符, 发货快]"），这里解析回数组
     */
    private String[] parseTags(String tags) {
        if (tags == null || tags.length() < 2) {
            return new String[0];
        }
        String s = tags.substring(1, tags.length() - 1).trim();
        if (s.isEmpty()) {
            return new String[0];
        }
        return Arrays.stream(s.split("\\s*,\\s*"))
                .filter(t -> !t.isEmpty())
                .toArray(String[]::new);
    }
}
