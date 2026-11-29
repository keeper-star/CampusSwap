package com.campusswap.mapper;

import com.campusswap.vo.FavoriteVo;
import com.campusswap.entity.Favorite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    @Select("SELECT * FROM favorite WHERE user_id = #{userId} AND item_id = #{commodityId}")
    Favorite selectCommodity(Long userId, Long commodityId);

    @Update("UPDATE favorite SET deleted = #{deleted} WHERE id = #{id}")
    int updateCommodity(Favorite favorite);

    /**
     * 恢复被逻辑删除的收藏记录（绕过 MyBatis-Plus 逻辑删除，直接置 deleted=0）
     */
    @Update("UPDATE favorite SET deleted = 0 WHERE id = #{id}")
    int restoreById(@org.apache.ibatis.annotations.Param("id") Long id);

}
