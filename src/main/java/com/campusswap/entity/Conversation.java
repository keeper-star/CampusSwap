package com.campusswap.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import java.io.Serializable;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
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
@ApiModel(value="Conversation对象", description="会话")
public class Conversation implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "关联商品 ID")
    private Long itemId;

    @ApiModelProperty(value = "买家用户 ID")
    private Long buyerId;

    @ApiModelProperty(value = "卖家用户 ID")
    private Long sellerId;

    @ApiModelProperty(value = "最后消息时间（列表排序用）")
    private LocalDateTime lastMessageAt;

    @ApiModelProperty(value = "最后一条消息摘要")
    private String lastMessagePreview;

    @ApiModelProperty(value = "买家未读数")
    private Integer buyerUnread;

    @ApiModelProperty(value = "卖家未读数")
    private Integer sellerUnread;

    @ApiModelProperty(value = "状态：ACTIVE/CLOSED")
    private String status;

    @ApiModelProperty(value = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
