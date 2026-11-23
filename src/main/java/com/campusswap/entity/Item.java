package com.campusswap.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import java.io.Serializable;
import java.util.List;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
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
@ApiModel(value="Item对象", description="商品")
public class Item implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "卖家用户 ID")
    private Long sellerId;

    @TableField(exist = false)
    @ApiModelProperty(value = "卖家用户头像地址")
    private String avatarUrl;

    @TableField(exist = false)
    @ApiModelProperty(value = "卖家昵称")
    private String sellerNickname;

    @TableField(exist = false)
    @ApiModelProperty(value = "分类名称")
    private String categoryName;

    @TableField(exist = false)
    @ApiModelProperty(value = "当前进行中的订单 ID，无则为空")
    private Long activeOrderId;

    @ApiModelProperty(value = "分类 ID")
    private Long categoryId;

    @ApiModelProperty(value = "标题，2~40 字")
    private String title;

    @ApiModelProperty(value = "描述，10~1000 字")
    private String description;

    @ApiModelProperty(value = "售价（元）")
    private BigDecimal price;

    @ApiModelProperty(value = "原价（元），可选，用于展示折扣")
    private BigDecimal originalPrice;

    @ApiModelProperty(value = "成色：BRAND_NEW/LIKE_NEW/GOOD/FAIR")
    @TableField("`condition`")
    private String condition;

    @ApiModelProperty(value = "交付方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;

    @ApiModelProperty(value = "交付地点文本")
    private String location;

    @ApiModelProperty(value = "校区")
    private String campus;

    @ApiModelProperty(value = "状态：PENDING_REVIEW/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED/EXPIRED/BANNED/DELETED")
    private String status;

    @TableField(exist = false)
    @ApiModelProperty(value = "封面图（冗余，取首图）")
    private List<String> images;

    @ApiModelProperty(value = "封面图地址")
    private String coverUrl;

    @ApiModelProperty(value = "浏览量")
    private Integer viewCount;

    @ApiModelProperty(value = "收藏数")
    private Integer favoriteCount;

    @TableField(exist = false)
    private Boolean favorited;

    @ApiModelProperty(value = "被举报次数")
    private Integer reportCount;

    @ApiModelProperty(value = "违规次数")
    private Integer violationCount;

    @ApiModelProperty(value = "审核驳回/下架原因")
    private String rejectReason;

    @ApiModelProperty(value = "首次上架时间")
    private LocalDateTime publishedAt;

    @ApiModelProperty(value = "过期时间（发布后 60 天）")
    private LocalDateTime expireAt;

    @ApiModelProperty(value = "售出时间")
    private LocalDateTime soldAt;

    @ApiModelProperty(value = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
