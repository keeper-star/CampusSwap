package com.campusswap.controller;

import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 图片上传：POST /files/images（需登录），保存到 campusswap.upload.dir 下按日期分目录。
 */
@RestController
public class FileController {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final List<String> ALLOWED = List.of("jpg", "jpeg", "png", "webp");

    @Value("${campusswap.upload.dir:./uploads}")
    private String uploadDir;

    @PostMapping("/files/images")
    public Result upload(@RequestParam("file") MultipartFile file) throws IOException {
        Auths.requireId();
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("文件不能为空");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED.contains(ext)) {
            throw BizException.badRequest("仅支持 jpg / jpeg / png / webp");
        }
        if (file.getSize() > 5L * 1024 * 1024) {
            throw BizException.badRequest("图片不能超过 5MB");
        }
        String relativeDir = "commodities/" + LocalDate.now().format(DATE_DIR);
        File dir = new File(uploadDir, relativeDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw BizException.badRequest("上传目录创建失败：" + dir.getAbsolutePath());
        }
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File target = new File(dir, fileName);
        file.transferTo(target);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", "/imgs/" + relativeDir + "/" + fileName);
        data.put("fileName", fileName);
        data.put("size", file.getSize());
        return Result.ok(data);
    }
}
