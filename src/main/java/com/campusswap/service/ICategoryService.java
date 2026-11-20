package com.campusswap.service;

import com.campusswap.DTO.ItemDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Category;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 商品分类 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface ICategoryService extends IService<Category> {

    Result getCategories();


}
