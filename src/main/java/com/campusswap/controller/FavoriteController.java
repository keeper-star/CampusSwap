package com.campusswap.controller;

import com.campusswap.service.IFavoriteService;

import com.campusswap.Utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 收藏 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/favorite")
public class FavoriteController {

    @Autowired
    private IFavoriteService favoriteService;
    /**
     * 收藏商品
     */
    @PostMapping("/commodities/{commodityId}/favorite")
    public Result favoriteCommodity(@PathVariable Long commodityId) {
        return favoriteService.favoriteCommodity(commodityId);
    }

    /**
     * 取消收藏商品
     */
    @DeleteMapping("/commodities/{commodityId}/favorite")
    public Result cancelFavoriteCommodity(@PathVariable Long commodityId) {
        return favoriteService.cancelFavoriteCommodity(commodityId);
    }

    /**
     * 获取收藏的商品列表
     */
    @GetMapping("/users/me/favorites")
    public Result getFavoriteCommodities(@RequestParam(required = false) Integer page,
                                         @RequestParam(required = false) Integer size) {
        return favoriteService.getFavoriteCommodities(page, size);
    }

}
