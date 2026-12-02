package com.campusswap.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import java.io.Serializable;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * <p>
 * 评价
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("review")
@Schema(name = "Review对象", description = "评价")
public class Review implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "订单 ID")
    private Long orderId;

    @Schema(description = "商品 ID（冗余，便于商品页聚合）")
    private Long itemId;

    @Schema(description = "评价人用户 ID")
    private Long reviewerId;

    @Schema(description = "被评价人用户 ID")
    private Long revieweeId;

    @Schema(description = "评价方向：BUYER_TO_SELLER/SELLER_TO_BUYER")
    private String role;

    @Schema(description = "星级评分，1~5")
    private Integer rating;

    @Schema(description = "标签集合，字符串数组")
    private String tags;

    @Schema(description = "文字评价，≤200 字")
    private String content;

    @Schema(description = "是否匿名展示：0 否 1 是")
    private Boolean anonymous;

    @Schema(description = "状态：VISIBLE/HIDDEN")
    private String status;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
