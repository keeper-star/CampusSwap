package com.campusswap.service.impl;

import com.campusswap.DTO.ItemDto;
import com.campusswap.Utils.Result;
import com.campusswap.VO.CategoryVo;
import com.campusswap.entity.Category;
import com.campusswap.entity.Item;
import com.campusswap.entity.ItemPage;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.service.ICategoryService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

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

    @Autowired
    private CategoryMapper categoryMapper;
    @Override
    public Result getCategories() {
        List<Category> categories = this.lambdaQuery().eq(Category::getStatus, "ENABLED").list();
        List<CategoryVo> categoryVoList = categories.stream().map(category -> {
            CategoryVo categoryVo = new CategoryVo();
            BeanUtils.copyProperties(category, categoryVo);
            return categoryVo;
        }).collect(Collectors.toList());
        return Result.ok(categoryVoList);
    }


}
