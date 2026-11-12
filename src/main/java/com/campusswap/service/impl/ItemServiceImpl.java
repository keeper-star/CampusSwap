package com.campusswap.service.impl;

import com.campusswap.entity.Item;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.service.IItemService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 商品 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class ItemServiceImpl extends ServiceImpl<ItemMapper, Item> implements IItemService {

}
