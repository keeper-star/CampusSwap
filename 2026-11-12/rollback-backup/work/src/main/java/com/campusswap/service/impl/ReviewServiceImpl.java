package com.campusswap.service.impl;

import com.campusswap.entity.Review;
import com.campusswap.mapper.ReviewMapper;
import com.campusswap.service.IReviewService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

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

}
