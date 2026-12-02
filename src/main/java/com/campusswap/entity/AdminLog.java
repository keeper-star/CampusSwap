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
 * 管理操作审计日志
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("admin_log")
@Schema(name = "AdminLog对象", description = "管理操作审计日志")
public class AdminLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "操作管理员用户 ID")
    private Long adminId;

    @Schema(description = "动作，如 AUDIT_ITEM/BAN_USER/HANDLE_REPORT")
    private String action;

    @Schema(description = "目标类型：ITEM/USER/MESSAGE/REPORT/CATEGORY")
    private String targetType;

    @Schema(description = "目标 ID")
    private Long targetId;

    @Schema(description = "操作详情快照")
    private String detail;

    @Schema(description = "操作 IP（兼容 IPv6）")
    private String ip;

    @Schema(description = "逻辑删除：审计日志不物理删除，该字段仅保持表结构统一")
    private Boolean deleted;

    @Schema(description = "操作时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
