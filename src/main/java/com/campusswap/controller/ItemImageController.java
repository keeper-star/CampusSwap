package com.campusswap.controller;


import com.campusswap.service.IItemImageService;
import com.campusswap.Utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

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