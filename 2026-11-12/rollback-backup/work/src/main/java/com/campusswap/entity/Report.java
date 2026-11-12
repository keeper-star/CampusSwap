package com.campusswap.entity;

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
 * 举报
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("report")
@ApiModel(value="Report对象", description="举报")
public class Report implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "举报人用户 ID")
    private Long reporterId;

    @ApiModelProperty(value = "目标类型：ITEM/USER/MESSAGE")
    private String targetType;

    @ApiModelProperty(value = "目标 ID（多态，不建外键）")
    private Long targetId;

    @ApiModelProperty(value = "原因：PROHIBITED/FAKE_DESCRIPTION/PRICE_FRAUD/ABUSIVE/AD_SPAM/PRIVACY/OTHER")
    private String reasonType;

    @ApiModelProperty(value = "补充说明")
    private String description;

    @ApiModelProperty(value = "证据图片 URL 数组")
    private String evidenceUrls;

    @ApiModelProperty(value = "状态：PENDING/ACCEPTED/REJECTED")
    private String status;

    @ApiModelProperty(value = "处理人用户 ID")
    private Long handlerId;

    @ApiModelProperty(value = "处置：NONE/WARN/TAKE_DOWN/MUTE/BAN")
    private String handleAction;

    @ApiModelProperty(value = "处理说明")
    private String handleNote;

    @ApiModelProperty(value = "处理时间")
    private LocalDateTime handledAt;

    @ApiModelProperty(value = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
