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
 * 会话
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("conversation")
@Schema(name = "Conversation对象", description = "会话")
public class Conversation implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "关联商品 ID")
    private Long itemId;

    @Schema(description = "买家用户 ID")
    private Long buyerId;

    @Schema(description = "卖家用户 ID")
    private Long sellerId;

    @Schema(description = "最后消息时间（列表排序用）")
    private LocalDateTime lastMessageAt;

    @Schema(description = "最后一条消息摘要")
    private String lastMessagePreview;

    @Schema(description = "买家未读数")
    private Integer buyerUnread;

    @Schema(description = "卖家未读数")
    private Integer sellerUnread;

    @Schema(description = "状态：ACTIVE/CLOSED")
    private String status;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
