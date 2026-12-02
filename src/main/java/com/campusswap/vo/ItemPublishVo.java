package com.campusswap.vo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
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
public class ItemPublishVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "卖家用户 ID")
    private Long sellerId;

    @Schema(description = "卖家用户名")
    private String sellerNickname;

    @Schema(description = "分类 ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "标题，2~40 字")
    private String title;

    @Schema(description = "描述，10~1000 字")
    private String description;

    @Schema(description = "售价（元）")
    private BigDecimal price;

    @Schema(description = "原价（元），可选，用于展示折扣")
    private BigDecimal originalPrice;

    @Schema(description = "封面图地址")
    private String coverUrl;

    @Schema(description = "成色：BRAND_NEW/LIKE_NEW/GOOD/FAIR")
    @TableField("`condition`")
    private String condition;

    @Schema(description = "交付方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;

    @Schema(description = "交付地点文本")
    private String location;

    @Schema(description = "校区")
    private String campus;

    @Schema(description = "状态：PENDING_REVIEW/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED/EXPIRED/BANNED/DELETED")
    private String status;

    @Schema(description = "封面图（冗余，取首图）")
    @TableField(exist = false)
    private List<String> images;

    @Schema(description = "浏览量")
    private Integer viewCount=0;

    @Schema(description = "是否收藏")
    private boolean favorited=false;


    @Schema(description = "收藏数")
    private Integer favoriteCount=0;

    @Schema(description = "首次上架时间")
    private LocalDateTime publishedAt;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
