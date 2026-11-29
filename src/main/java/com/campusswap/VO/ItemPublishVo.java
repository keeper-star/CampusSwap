package com.campusswap.vo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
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
@ApiModel(value="Item对象", description="商品")
public class ItemPublishVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "卖家用户 ID")
    private Long sellerId;

    @ApiModelProperty(value = "卖家用户名")
    private String sellerNickname;

    @ApiModelProperty(value = "分类 ID")
    private Long categoryId;

    @ApiModelProperty(value = "分类名称")
    private String categoryName;

    @ApiModelProperty(value = "标题，2~40 字")
    private String title;

    @ApiModelProperty(value = "描述，10~1000 字")
    private String description;

    @ApiModelProperty(value = "售价（元）")
    private BigDecimal price;

    @ApiModelProperty(value = "原价（元），可选，用于展示折扣")
    private BigDecimal originalPrice;

    @ApiModelProperty(value = "封面图地址")
    private String coverUrl;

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

    @ApiModelProperty(value = "封面图（冗余，取首图）")
    @TableField(exist = false)
    private List<String> images;

    @ApiModelProperty(value = "浏览量")
    private Integer viewCount=0;

    @ApiModelProperty(value = "是否收藏")
    private boolean favorited=false;


    @ApiModelProperty(value = "收藏数")
    private Integer favoriteCount=0;

    @ApiModelProperty(value = "首次上架时间")
    private LocalDateTime publishedAt;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
