package com.campusswap.service;

import com.campusswap.dto.ItemDto;
import com.campusswap.dto.ItemPublishDto;
import com.campusswap.utils.Result;
import com.campusswap.entity.Item;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 商品 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IItemService extends IService<Item> {

    Result getCommodities(ItemDto itemDto);

    Result getCommodityById(Long id);

    Result publishCommodity(ItemPublishDto itemPublishDto);

    Result updateCommodity(Long id, ItemPublishDto itemPublishDto);

    Result updateCommodityStatus(Long id, String status);

    Result deleteCommodity(Long id);

    Result getMyCommodities(String status, Integer page, Integer size);
}