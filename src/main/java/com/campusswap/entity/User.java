package com.campusswap.entity;

import java.math.BigDecimal;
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
 * 用户
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("user")
@Schema(name = "User对象", description = "用户")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "学号，全局唯一；对外脱敏展示")
    private String studentNo;

    @Schema(description = "校园邮箱，唯一，用于身份校验与找回")
    private String email;

    @Schema(description = "BCrypt 密码哈希")
    private String passwordHash;

    @Schema(description = "昵称，唯一，需通过敏感词校验")
    private String nickname;

    @Schema(description = "头像 URL")
    private String avatarUrl;

    @Schema(description = "个人简介")
    private String bio;

    @Schema(description = "手机号，可选，默认不公开")
    private String phone;

    @Schema(description = "微信号，可选")
    private String wechat;

    @Schema(description = "常用交付地点")
    private String defaultLocation;

    @Schema(description = "校区")
    private String campus;

    @Schema(description = "角色：STUDENT/ADMIN/SUPER_ADMIN")
    private String role;

    @Schema(description = "状态：ACTIVE/LIMITED/MUTED/BANNED/DELETED")
    private String status;

    @Schema(description = "是否通过学籍校验：0 否 1 是")
    private Boolean identityVerified;

    @Schema(description = "信用分，初始 100")
    private Integer creditScore;

    @Schema(description = "平均星级（冗余统计）")
    private BigDecimal ratingAvg;

    @Schema(description = "评价数（冗余统计）")
    private Integer ratingCount;

    @Schema(description = "累计卖出数（冗余统计）")
    private Integer soldCount;

    @Schema(description = "连续登录失败次数，用于锁定策略")
    private Integer loginFailCount;

    @Schema(description = "登录锁定截止时间")
    private LocalDateTime lockedUntil;

    @Schema(description = "最后登录时间")
    private LocalDateTime lastLoginAt;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
