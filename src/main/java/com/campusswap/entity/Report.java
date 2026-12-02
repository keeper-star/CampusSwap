package com.campusswap.entity;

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
@Schema(name = "Report对象", description = "举报")
public class Report implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "举报人用户 ID")
    private Long reporterId;

    @Schema(description = "目标类型：ITEM/USER/MESSAGE")
    private String targetType;

    @Schema(description = "目标 ID（多态，不建外键）")
    private Long targetId;

    @Schema(description = "原因：PROHIBITED/FAKE_DESCRIPTION/PRICE_FRAUD/ABUSIVE/AD_SPAM/PRIVACY/OTHER")
    private String reasonType;

    @Schema(description = "补充说明")
    private String description;

    @Schema(description = "证据图片 URL 数组")
    private String evidenceUrls;

    @Schema(description = "状态：PENDING/ACCEPTED/REJECTED")
    private String status;

    @Schema(description = "处理人用户 ID")
    private Long handlerId;

    @Schema(description = "处置：NONE/WARN/TAKE_DOWN/MUTE/BAN")
    private String handleAction;

    @Schema(description = "处理说明")
    private String handleNote;

    @Schema(description = "处理时间")
    private LocalDateTime handledAt;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
