package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.Utils.Result;
import com.campusswap.VO.CategoryVo;
import com.campusswap.entity.Category;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.service.ICategoryService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.campusswap.Utils.RedisConstants.CATEGORY_KEY;
import static com.campusswap.Utils.RedisConstants.CATEGORY_TIME;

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

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Result getCategories() {

        String categoryList = stringRedisTemplate.opsForValue().get(CATEGORY_KEY);
        if (categoryList != null) {
            List<CategoryVo> list = JSONUtil.toList(categoryList, CategoryVo.class);
            return Result.ok(list);
        }
        List<Category> categories = this.lambdaQuery().eq(Category::getStatus, "ENABLED").list();
        List<CategoryVo> categoryVoList = categories.stream().map(category -> {
            CategoryVo categoryVo = new CategoryVo();
            BeanUtils.copyProperties(category, categoryVo);
            return categoryVo;
        }).collect(Collectors.toList());
        stringRedisTemplate.opsForValue().set(CATEGORY_KEY, JSONUtil.toJsonStr(categoryVoList), CATEGORY_TIME, TimeUnit.MINUTES);
        return Result.ok(categoryVoList);
    }


}
