package com.campusswap.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * <p>
 * 商品
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("item")
@Schema(name = "Item对象", description = "商品")
public class ItemPublishDto implements Serializable {

    @NotBlank(message = "商品标题不能为空")
    @Size(max = 40, message = "商品标题不能超过 40 个字符")
    private String title;
    @Size(max = 1000, message = "商品描述不能超过 1000 个字符")
    private String description;
    @NotNull(message = "售价不能为空")
    @DecimalMin(value = "0.01", message = "售价必须大于 0")
    private BigDecimal price;
    @DecimalMin(value = "0", message = "原价不能为负数")
    private BigDecimal originalPrice;
    @NotBlank(message = "请选择商品分类")
    private String categoryId;
    @TableField("`condition`")
    private String condition;
    @Size(max = 50, message = "校区名称过长")
    private String campus;
    @Size(max = 20, message = "交易方式不合法")
    private String tradeMode;
    @Size(max = 100, message = "交付地点过长")
    private String location;
    @NotEmpty(message = "至少上传一张图片")
    @Size(max = 9, message = "最多上传 9 张图片")
    @TableField(exist = false)
    private List<String> images;

}
