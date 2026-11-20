package com.campusswap.mapper;

import com.campusswap.VO.FavoriteVo;
import com.campusswap.entity.Favorite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;

/**
 * <p>
 * 收藏 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface FavoriteMapper extends BaseMapper<Favorite> {

    List<FavoriteVo> getFavoriteCommodities(Long userId);
}
