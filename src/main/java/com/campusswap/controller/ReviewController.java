package com.campusswap.controller;

import com.campusswap.dto.ReviewDto;
import com.campusswap.utils.Result;
import com.campusswap.service.IReviewService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 评价 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
public class ReviewController {

    @Autowired
    private IReviewService reviewService;

    /**
     * 提交评价
     * @param orderId
     * @return
     */
    @PostMapping("/orders/{orderId}/reviews")
    public Result submitReview(@PathVariable Long orderId, @Valid @RequestBody ReviewDto reviewDto) {
        return reviewService.submitReview(orderId, reviewDto);
    }

    /**
     * 获取评价
     */
    @GetMapping("/orders/{orderId}/reviews")
    public Result  getReviews(@PathVariable Long orderId) {
        return reviewService.getReviews(orderId);
    }

    /**
     *  查看商品评价列表
     */
    @GetMapping("/commodities/{commodityId}/reviews")
    public Result getCommodityReviews(@PathVariable Long commodityId
            , @RequestParam Integer page, @RequestParam Integer size) {
        return reviewService.getCommodityReviews(commodityId, page, size);
    }

    /**
     *  查看用户评价列表
     */
    @GetMapping("/users/{userId}/reviews")
    public Result getUserReviews(@PathVariable Long userId
            , @RequestParam Integer page, @RequestParam Integer size) {
        return reviewService.getUserReviews(userId, page, size);
    }

}