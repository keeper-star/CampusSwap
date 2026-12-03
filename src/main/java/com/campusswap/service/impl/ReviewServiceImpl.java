package com.campusswap.service.impl;

import com.campusswap.dto.ReviewDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.Result;
import com.campusswap.vo.ReviewVo;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.campusswap.utils.RedisConstants.USER_KEY;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;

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

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    /**
     * 提交评价
     */
    @Transactional
    @Override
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
        Long reviewerId;
        Long revieweeId;
        String role;
        if (userId.equals(tradeOrder.getSellerId())) {
            role = "SELLER_TO_BUYER";
            reviewerId = tradeOrder.getSellerId();
            revieweeId = tradeOrder.getBuyerId();
        } else {
            role = "BUYER_TO_SELLER";
            reviewerId = tradeOrder.getBuyerId();
            revieweeId = tradeOrder.getSellerId();
        }
        // 写入前先校验被评价人存在，避免留下孤儿评价
        User reviewee = userMapper.selectById(revieweeId);
        if (reviewee == null) {
            return Result.fail("被评价用户不存在");
        }
        // 同一订单、同一评价人只允许评价一次
        Long reviewed = this.lambdaQuery()
                .eq(Review::getOrderId, orderId)
                .eq(Review::getReviewerId, reviewerId)
                .eq(Review::getDeleted, false)
                .count();
        if (reviewed != null && reviewed > 0) {
            return Result.fail("您已评价过该订单");
        }
        User reviewer = userMapper.selectById(reviewerId);
        boolean anonymous = Boolean.TRUE.equals(reviewDto.getAnonymous());
        Review review = new Review();
        review.setOrderId(orderId);
        review.setItemId(tradeOrder.getItemId());
        review.setRole(role);
        review.setReviewerId(reviewerId);
        review.setRevieweeId(revieweeId);
        review.setRating(rating);
        review.setContent(reviewDto.getContent());
        // tags 为空时不写 "null" 字符串，保持列为 NULL
        review.setTags(reviewDto.getTags() == null ? null : Arrays.toString(reviewDto.getTags()));
        review.setAnonymous(anonymous);
        review.setDeleted(false);
        review.setStatus("VISIBLE");
        review.setCreatedAt(LocalDateTime.now());
        review.setUpdatedAt(LocalDateTime.now());
        this.save(review);
        ReviewVo reviewVo = new ReviewVo();
        BeanUtils.copyProperties(review, reviewVo);
        if (anonymous) {
            // 匿名评价不暴露真实昵称与头像
            reviewVo.setReviewerNickname("匿名用户");
            reviewVo.setReviewerAvatar(null);
        } else if (reviewer != null) {
            reviewVo.setReviewerNickname(reviewer.getNickname());
            reviewVo.setReviewerAvatar(reviewer.getAvatarUrl());
        }
        reviewVo.setTags(reviewDto.getTags());
        BigDecimal ratingAvg = reviewee.getRatingAvg();
        Integer ratingCount = reviewee.getRatingCount(); // 获取用户评价数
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
                    .add(BigDecimal.valueOf(rating))).divide(BigDecimal.valueOf(ratingCount + 1), 1, RoundingMode.HALF_UP);
        }
        reviewee.setRatingAvg(ratingAvg2);
        reviewee.setRatingCount(ratingCount + 1);
        userMapper.updateById(reviewee);
        // 评分变化后清理用户缓存，避免其他页面读到旧的平均星级
        afterCommit(() -> evictUserCache(reviewee));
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
        Page<Review> reviews = (Page<Review>) this.lambdaQuery().eq(Review::getRevieweeId, userId)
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
            if (Boolean.TRUE.equals(review.getAnonymous())) {
                // 匿名评价不暴露真实评价人信息
                reviewVo.setReviewerNickname("匿名用户");
                reviewVo.setReviewerAvatar(null);
            } else {
                User reviewer = userMap.get(review.getReviewerId());
                if (reviewer != null) {
                    reviewVo.setReviewerNickname(reviewer.getNickname());
                    reviewVo.setReviewerAvatar(reviewer.getAvatarUrl());
                }
            }
            reviewVo.setTags(parseTags(review.getTags()));
            // createdAt 两边都是 LocalDateTime，BeanUtils 已自动复制，无需手动处理
            return reviewVo;
        }).toList();
    }

    /**
     * 评价统计变化后清理被评价用户的缓存（id / nick / no 三类 key）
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

    /**
     * review.tags 存的是 Arrays.toString 的结果（形如 "[描述相符, 发货快]"），这里解析回数组
     */
    private String[] parseTags(String tags) {
        if (tags == null || tags.length() < 2 || "null".equals(tags.trim())) {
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