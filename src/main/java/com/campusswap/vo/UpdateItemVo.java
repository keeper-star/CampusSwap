package com.campusswap.vo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
public class UpdateItemVo implements Serializable {

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "标题，2~40 字")
    private String title;


    @Schema(description = "交付方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;


    @Schema(description = "封面图（冗余，取首图）")
    @TableField(exist = false)
    private List<String> images;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
