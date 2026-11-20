package com.campusswap.mapper;

import com.campusswap.entity.ItemImage;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ItemImageMapper extends BaseMapper<ItemImage> {

    int deleteByItemId(@Param("itemId") Long itemId);

    int insertImages(@Param("list") List<ItemImage> list);
}