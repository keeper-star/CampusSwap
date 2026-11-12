package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Category;
import com.campusswap.mapper.CategoryMapper;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品分类：GET /categories（免登录）。
 */
@RestController
public class CategoryController {

    @Resource
    private CategoryMapper categoryMapper;

    @GetMapping("/categories")
    public Result list() {
        List<Category> list = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getStatus, "ENABLED")
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Category c : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("parentId", c.getParentId());
            m.put("level", c.getLevel());
            m.put("icon", c.getIconUrl());
            m.put("sort", c.getSort());
            m.put("itemCount", c.getItemCount());
            out.add(m);
        }
        return Result.ok(out);
    }
}
