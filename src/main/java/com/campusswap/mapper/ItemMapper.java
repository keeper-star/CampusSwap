package com.campusswap.mapper;

import com.campusswap.dto.ItemDto;
import com.campusswap.dto.ItemPublishDto;
import com.campusswap.entity.Item;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * <p>
 * 商品 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface ItemMapper extends BaseMapper<Item> {

    Page<Item> getCommoditiesByCondition(ItemDto itemDto);

    @Select("SELECT nickname FROM user WHERE id = #{userId}")
    String getUserNameByUserId(Long userId);

    @Select("SELECT name FROM category WHERE id = #{categoryId}")
    String getCategoryById(String categoryId);

    int updateCommodityById(@Param("id") Long id, @Param("dto") ItemPublishDto dto);

    Page<Item> getMyCommodities(Long userId, String status);

    @Update("UPDATE item SET favorite_count = favorite_count + 1 WHERE id= #{itemId} AND deleted = false")
    void incrementFavoriteCount(Long itemId);

    @Update("UPDATE item SET favorite_count = GREATEST(favorite_count - 1, 0) WHERE id= #{itemId} AND deleted = false")
    void decrementFavoriteCount(Long itemId);

    @Select("SELECT favorite_count FROM item WHERE id = #{itemId}")
    Long getFavoriteCount(Long itemId);

    @Select("SELECT * FROM item WHERE id = #{commodityId}")
    Item selectCommodityById(Long commodityId);

    int batchRestoreStatus(@Param("ids") List<Long> ids);

    void batchRestoreStatusCompleted(@Param("ids") List<Long> itemIds);

    @Update("UPDATE item SET status = 'RESERVED' WHERE id = #{commodityId} and status='ON_SALE' " +
            "and deleted = 0 and (expire_at is null or expire_at > now())")
    int reserveItem(@Param("commodityId") Long commodityId);

}