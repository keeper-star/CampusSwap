package com.campusswap.Utils;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import org.springframework.web.multipart.MultipartFile;

public class OssUtil {

    // 获取OSS图片地址
    public static String getOssUrl(String bucket, String endpoint, String key) {
        return "https://" + bucket + "." + endpoint.replaceFirst("^https?://", "") + "/" + key;
    }

    // 获取文件扩展名
    public static String extensionOf(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name != null) {
            int dot = name.lastIndexOf('.');
            if (dot >= 0 && dot < name.length() - 1) {
                String ext = name.substring(dot + 1).toLowerCase();
                if (ext.matches("jpg|jpeg|png|webp|gif|bmp")) {
                    return ext;
                }
            }
        }
        // 如果文件扩展名为空，根据文件内容类型判断
        String type = file.getContentType();
        if ("image/png".equals(type)) return "png";
        if ("image/webp".equals(type)) return "webp";
        if ("image/gif".equals(type)) return "gif";
        return "jpg";
    }

    // 获取文件内容类型
    public static String contentTypeOf(MultipartFile file, String ext) {
        String type = file.getContentType();
        if (type != null && type.startsWith("image/")) {
            return type;
        }
        return "jpg".equals(ext) ? "image/jpeg" : "image/" + ext;
    }

    public static void deleteOssFile(String bucket, String endpoint, String accessKeyId, String accessKeySecret, String url) {
        String key = url.substring(url.indexOf("com/") + 4);
        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        ossClient.deleteObject(bucket, key);
        ossClient.shutdown();
    }
}
