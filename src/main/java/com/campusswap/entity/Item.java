package com.campusswap.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import java.io.Serializable;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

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
public class Item implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "卖家用户 ID")
    private Long sellerId;

    @TableField(exist = false)
    @Schema(description = "卖家用户头像地址")
    private String avatarUrl;

    @TableField(exist = false)
    @Schema(description = "卖家昵称")
    private String sellerNickname;

    @TableField(exist = false)
    @Schema(description = "分类名称")
    private String categoryName;

    @TableField(exist = false)
    @Schema(description = "当前进行中的订单 ID，无则为空")
    private Long activeOrderId;

    @Schema(description = "分类 ID")
    private Long categoryId;

    @Schema(description = "标题，2~40 字")
    private String title;

    @Schema(description = "描述，10~1000 字")
    private String description;

    @Schema(description = "售价（元）")
    private BigDecimal price;

    @Schema(description = "原价（元），可选，用于展示折扣")
    private BigDecimal originalPrice;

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

    @TableField(exist = false)
    @Schema(description = "封面图（冗余，取首图）")
    private List<String> images;

    @Schema(description = "封面图地址")
    private String coverUrl;

    @Schema(description = "浏览量")
    private Integer viewCount;

    @Schema(description = "收藏数")
    private Integer favoriteCount;

    @TableField(exist = false)
    private Boolean favorited;

    @Schema(description = "被举报次数")
    private Integer reportCount;

    @Schema(description = "违规次数")
    private Integer violationCount;

    @Schema(description = "审核驳回/下架原因")
    private String rejectReason;

    @Schema(description = "首次上架时间")
    private LocalDateTime publishedAt;

    @Schema(description = "过期时间（发布后 60 天）")
    private LocalDateTime expireAt;

    @Schema(description = "售出时间")
    private LocalDateTime soldAt;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
