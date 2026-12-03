package com.campusswap.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewDto {
    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分必须在 1 到 5 之间")
    @Max(value = 5, message = "评分必须在 1 到 5 之间")
    private Integer rating;
    @Size(max = 500, message = "评价内容不能超过 500 个字符")
    private String content;
    @Size(max = 10, message = "标签最多 10 个")
    private String[] tags;
    private Boolean anonymous;
}
