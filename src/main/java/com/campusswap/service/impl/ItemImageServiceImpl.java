package com.campusswap.service.impl;

import cn.hutool.core.lang.UUID;
import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import com.campusswap.Utils.OssUtil;
import com.campusswap.Utils.Result;
import com.campusswap.entity.ItemImage;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.service.IItemImageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

import static com.campusswap.Utils.OssUtil.contentTypeOf;
import static com.campusswap.Utils.OssUtil.extensionOf;

/**
 * <p>
 * 商品图片 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class ItemImageServiceImpl extends ServiceImpl<ItemImageMapper, ItemImage> implements IItemImageService {

    @Resource
    private OSS ossClient;

    @Value("${spring.oss.endpoint}")
    private String endpoint;

    @Value("${spring.oss.bucket}")
    private String bucket;

    @Override
    public Result upload(MultipartFile file) throws IOException {
        // 获取文件扩展名
        String ext = extensionOf(file);
        // 生成上传文件的oss key
        String key = "uploads/" + UUID.randomUUID() + "." + ext;
        // 设置上传文件的元数据
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentTypeOf(file, ext));
        ossClient.putObject(bucket, key, file.getInputStream(), metadata);
        Map<String, String> url = Map.of("url", OssUtil.getOssUrl(bucket, endpoint, key));
        return Result.ok(url);
    }
}