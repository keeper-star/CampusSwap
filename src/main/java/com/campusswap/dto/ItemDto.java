package com.campusswap.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import java.io.Serializable;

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
public class ItemDto implements Serializable {

    private String keyword;
    private String categoryId;
    private Number minPrice;
    private Number maxPrice;
    @TableField("`condition`")
    private String condition;
    private String campus;
    private String tradeMode;
    private String sort;
    private Integer page;
    private Integer size;

}
