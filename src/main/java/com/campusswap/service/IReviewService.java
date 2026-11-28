package com.campusswap.service;

import com.campusswap.DTO.ReviewDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Review;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 评价 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IReviewService extends IService<Review> {

    /**
     * 提交评价
     *
     * @param orderId
     * @param reviewDto
     * @return
     */
    Result submitReview(Long orderId, ReviewDto reviewDto);

    /**
     * 获取评价
     * @param orderId
     * @return
     */
    Result getReviews(Long orderId);

    /**
     * 获取商品评价
     * @param commodityId
     * @param page
     * @param size
     * @return
     */
    Result getCommodityReviews(Long commodityId, Integer page, Integer size);

    /**
     * 查看用户评价列表
     * @param userId
     * @param page
     * @param size
     * @return
     */
    Result getUserReviews(Long userId, Integer page, Integer size);
}
