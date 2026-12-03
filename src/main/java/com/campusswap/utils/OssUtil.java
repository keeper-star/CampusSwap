package com.campusswap.utils;
import com.aliyun.oss.OSS;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

public class OssUtil {

    /** 上传文件统一前缀 */
    public static final String UPLOAD_KEY_PREFIX = "uploads/";

    /** 图片大小上限：5MB */
    public static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

    // 获取OSS图片地址
    public static String getOssUrl(String bucket, String endpoint, String key) {
        return "https://" + bucket + "." + endpoint.replaceFirst("^https?://", "") + "/" + key;
    }

    // 生成当前用户专属的上传 key：uploads/{userId}/uuid.ext，便于校验归属与删除
    public static String buildUserKey(Long userId, String ext) {
        return UPLOAD_KEY_PREFIX + userId + "/" + cn.hutool.core.lang.UUID.randomUUID() + "." + ext;
    }

    // 判断 OSS 地址是否属于该用户的上传目录
    public static boolean isOwnedBy(String bucket, String endpoint, Long userId, String url) {
        if (url == null || userId == null) {
            return false;
        }
        String prefix = getOssUrl(bucket, endpoint, UPLOAD_KEY_PREFIX + userId + "/");
        return url.startsWith(prefix);
    }

    // 获取文件扩展名（仅允许 jpg/jpeg/png/webp）
    public static String extensionOf(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name != null) {
            int dot = name.lastIndexOf('.');
            if (dot >= 0 && dot < name.length() - 1) {
                String ext = name.substring(dot + 1).toLowerCase();
                if (ext.matches("jpg|jpeg|png|webp")) {
                    return ext;
                }
            }
        }
        // 如果文件扩展名为空，根据文件内容类型判断
        String type = file.getContentType();
        if ("image/png".equals(type)) return "png";
        if ("image/webp".equals(type)) return "webp";
        return "jpg";
    }

    // 获取文件内容类型
    public static String contentTypeOf(MultipartFile file, String ext) {
        String type = file.getContentType();
        if (type != null && type.startsWith("image/")) {
            return type;
        }
        return "jpg".equals(ext) || "jpeg".equals(ext) ? "image/jpeg" : "image/" + ext;
    }

    /**
     * 上传前的轻量校验：大小、Content-Type、文件头魔数三重校验，避免伪造扩展名上传非图片
     */
    public static boolean isSupportedImage(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_SIZE) {
            return false;
        }
        String type = file.getContentType();
        if (type == null || !type.toLowerCase().startsWith("image/")) {
            return false;
        }
        byte[] header = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException e) {
            return false;
        }
        if (read < 4) {
            return false;
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return true;
        }
        // PNG: 89 50 4E 47
        if ((header[0] & 0xFF) == 0x89 && header[1] == 'P' && header[2] == 'N' && header[3] == 'G') {
            return true;
        }
        // WEBP: "RIFF" .... "WEBP"
        return read >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
    }

    public static void deleteOssFile(OSS ossClient, String bucket, String endpoint, String url) {
        String strippedEndpoint = endpoint.replaceFirst("^https?://", "");
        String prefix = "https://" + bucket + "." + strippedEndpoint + "/";
        if (url == null || !url.startsWith(prefix)) {
            throw new IllegalArgumentException("无效的OSS文件URL: " + url);
        }
        String key = url.substring(prefix.length());
        if (key.contains("..")) {
            throw new IllegalArgumentException("非法的文件路径: " + key);
        }
        ossClient.deleteObject(bucket, key);
    }
}
