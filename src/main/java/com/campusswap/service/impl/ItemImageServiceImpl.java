package com.campusswap.service.impl;

import cn.hutool.core.lang.UUID;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.OssUtil;
import com.campusswap.Utils.Result;
import com.campusswap.entity.ItemImage;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IItemImageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Value("${spring.oss.endpoint}")
    private String endpoint;

    @Value("${spring.oss.access-key-id}")
    private String accessKeyId;

    @Value("${spring.oss.access-key-secret}")
    private String accessKeySecret;

    @Value("${spring.oss.bucket}")
    private String bucket;

    @Autowired
    private UserMapper userMapper;
    @Override
    public Result upload(MultipartFile file) throws IOException {
        Long id = BaseContext.getUserId();
        // 获取文件扩展名
        String ext = extensionOf(file);
        // 生成上传文件的oss key
        String key = "uploads/" + UUID.randomUUID() + "." + ext;
        // 设置上传文件的元数据
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentTypeOf(file, ext));
        OSS oss = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        oss.putObject(bucket, key, file.getInputStream(), metadata);
        oss.shutdown();
        Map<String, String> url = Map.of("url", OssUtil.getOssUrl(bucket, endpoint, key));
        userMapper.updateById(new User().setId(id).setAvatarUrl(url.get("url")));
        return Result.ok(url);
    }
}
