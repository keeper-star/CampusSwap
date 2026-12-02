package com.campusswap.entity;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.*;

import java.time.LocalDateTime;
import java.io.Serializable;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * <p>
 * 交易订单
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("trade_order")
@Schema(name = "TradeOrder对象", description = "交易订单")
public class TradeOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "业务订单号，如 CS202611110001，唯一")
    private String orderNo;

    @Schema(description = "商品 ID")
    private Long itemId;

    @Schema(description = "买家用户 ID")
    private Long buyerId;

    @TableField(exist = false)
    @Schema(description = "买家用户名称（冗余，便于查询）")
    private String buyerNickname;

    @Schema(description = "卖家用户 ID（冗余，便于查询）")
    private Long sellerId;

    @TableField(exist = false)
    @Schema(description = "卖家用户名称（冗余，便于查询）")
    private String sellerNickname;

    @TableField(exist = false)
    @Schema(description = "商品角色快照")
    private String role;

    @TableField(exist = false)
    @Schema(description = "商品 ID（与 itemId 同值，供前端统一读取）")
    private Long commodityId;

    @TableField(exist = false)
    @Schema(description = "交易方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;

    @TableField("item_title")
    @Schema(description = "商品标题快照")
    private String commodityTitle;

    @TableField("item_cover")
    @Schema(description = "商品封面快照")
    private String commodityCover;

    @Schema(description = "成交价快照（元）")
    private BigDecimal price;

    @Schema(description = "状态：PENDING_SELLER/AGREED/DELIVERED/COMPLETED/CANCELLED/REJECTED/EXPIRED/DISPUTED")
    private String status;

    @TableField("buyer_message")
    @Schema(description = "买家留言")
    private String remark;

    @Schema(description = "约定交付时间")
    private LocalDateTime agreeTime;

    @Schema(description = "约定交付地点")
    private String agreePlace;

    @Schema(description = "卖家拒绝理由")
    private String rejectReason;

    @Schema(description = "取消原因")
    private String cancelReason;

    @Schema(description = "取消方：BUYER/SELLER/SYSTEM/ADMIN")
    private String cancelBy;

    @Schema(description = "卖家确认截止时间（创建后 24h）")
    private LocalDateTime confirmDeadline;

    @Schema(description = "买家确认收货截止时间（交付后 48h）")
    private LocalDateTime receiveDeadline;

    @Schema(description = "完成时间")
    private LocalDateTime completedAt;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    @Schema(description = "进行中订单标记：1 进行中，NULL 终态；配合唯一索引防重复下单")
    private Integer activeFlag;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
