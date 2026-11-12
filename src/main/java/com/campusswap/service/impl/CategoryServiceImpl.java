package com.campusswap.service.impl;

import com.campusswap.entity.Category;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.service.ICategoryService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 商品分类 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements ICategoryService {

}
