package com.campusswap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReportDto {
    @NotBlank(message = "举报目标类型不能为空")
    private String targetType;
    @NotNull(message = "举报目标ID不能为空")
    private Long targetId;
    @NotBlank(message = "举报原因不能为空")
    private String reasonType;
    @Size(max = 500, message = "举报描述不能超过 500 个字符")
    private String description;
    @Size(max = 9, message = "证据图片最多 9 张")
    private String[] evidenceUrls;
}
