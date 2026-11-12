package com.campusswap.service.impl;

import com.campusswap.entity.Favorite;
import com.campusswap.mapper.FavoriteMapper;
import com.campusswap.service.IFavoriteService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 收藏 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class FavoriteServiceImpl extends ServiceImpl<FavoriteMapper, Favorite> implements IFavoriteService {

}
