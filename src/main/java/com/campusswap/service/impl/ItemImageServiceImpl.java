package com.campusswap.service.impl;

import com.aliyun.oss.OSS;
import com.aliyun.oss.model.ObjectMetadata;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.OssUtil;
import com.campusswap.utils.Result;
import com.campusswap.entity.ItemImage;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.service.IItemImageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static com.campusswap.utils.OssUtil.contentTypeOf;
import static com.campusswap.utils.OssUtil.extensionOf;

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
        Long userId = BaseContext.getUserId();
        if (userId == null) {
            return Result.fail("请先登录");
        }
        if (!OssUtil.isSupportedImage(file)) {
            return Result.fail("仅支持 5MB 以内的 jpg/jpeg/png/webp 图片");
        }
        // 获取文件扩展名
        String ext = extensionOf(file);
        // 生成上传文件的oss key：按用户分目录，便于校验归属与清理
        String key = OssUtil.buildUserKey(userId, ext);
        // 设置上传文件的元数据
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentTypeOf(file, ext));
        metadata.setContentLength(file.getSize());
        try (InputStream in = file.getInputStream()) {
            ossClient.putObject(bucket, key, in, metadata);
        }
        Map<String, String> url = Map.of("url", OssUtil.getOssUrl(bucket, endpoint, key));
        return Result.ok(url);
    }
}
