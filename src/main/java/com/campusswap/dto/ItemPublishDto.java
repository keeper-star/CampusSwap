package com.campusswap.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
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

    private String title;
    private String description;
    private BigDecimal price;
    private BigDecimal originalPrice;
    private String categoryId;
    @TableField("`condition`")
    private String condition;
    private String campus;
    private String tradeMode;
    private String location;
    @TableField(exist = false)
    private List<String> images;

}
