package com.campusswap.service;

import com.campusswap.Utils.Result;
import com.campusswap.entity.Favorite;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 收藏 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IFavoriteService extends IService<Favorite> {
    /**
     * 收藏商品
     */
    Result favoriteCommodity(Long commodityId);

    /**
     * 取消收藏商品
     */
    Result cancelFavoriteCommodity(Long commodityId);

    /**
     * 获取收藏的商品
     */
    Result getFavoriteCommodities(Integer page, Integer size);
}
