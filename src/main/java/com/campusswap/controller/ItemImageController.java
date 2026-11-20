package com.campusswap.controller;


import cn.hutool.core.lang.UUID;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.campusswap.Utils.OssUtil;
import com.campusswap.Utils.Result;
import com.campusswap.service.IItemImageService;
import lombok.experimental.Accessors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

import static com.campusswap.Utils.OssUtil.contentTypeOf;
import static com.campusswap.Utils.OssUtil.extensionOf;

/**
 * <p>
 * 商品图片 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/item-image")
public class ItemImageController {


    @Autowired
    private IItemImageService iItemImageService;
    @PostMapping("/files/images")
    public Result upload(@RequestParam("file") MultipartFile file) throws IOException {
        return iItemImageService.upload(file);
    }



}