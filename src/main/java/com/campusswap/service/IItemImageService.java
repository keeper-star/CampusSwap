package com.campusswap.service;

import com.campusswap.Utils.Result;
import com.campusswap.entity.ItemImage;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * <p>
 * 商品图片 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IItemImageService extends IService<ItemImage> {

    Result upload(MultipartFile file) throws IOException;

}
