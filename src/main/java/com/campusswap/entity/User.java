package com.campusswap.entity;

import java.math.BigDecimal;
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
@ApiModel(value="User对象", description="用户")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "学号，全局唯一；对外脱敏展示")
    private String studentNo;

    @ApiModelProperty(value = "校园邮箱，唯一，用于身份校验与找回")
    private String email;

    @ApiModelProperty(value = "BCrypt 密码哈希")
    private String passwordHash;

    @ApiModelProperty(value = "昵称，唯一，需通过敏感词校验")
    private String nickname;

    @ApiModelProperty(value = "头像 URL")
    private String avatarUrl;

    @ApiModelProperty(value = "个人简介")
    private String bio;

    @ApiModelProperty(value = "手机号，可选，默认不公开")
    private String phone;

    @ApiModelProperty(value = "微信号，可选")
    private String wechat;

    @ApiModelProperty(value = "常用交付地点")
    private String defaultLocation;

    @ApiModelProperty(value = "校区")
    private String campus;

    @ApiModelProperty(value = "角色：STUDENT/ADMIN/SUPER_ADMIN")
    private String role;

    @ApiModelProperty(value = "状态：ACTIVE/LIMITED/MUTED/BANNED/DELETED")
    private String status;

    @ApiModelProperty(value = "是否通过学籍校验：0 否 1 是")
    private Boolean identityVerified;

    @ApiModelProperty(value = "信用分，初始 100")
    private Integer creditScore;

    @ApiModelProperty(value = "平均星级（冗余统计）")
    private BigDecimal ratingAvg;

    @ApiModelProperty(value = "评价数（冗余统计）")
    private Integer ratingCount;

    @ApiModelProperty(value = "累计卖出数（冗余统计）")
    private Integer soldCount;

    @ApiModelProperty(value = "连续登录失败次数，用于锁定策略")
    private Integer loginFailCount;

    @ApiModelProperty(value = "登录锁定截止时间")
    private LocalDateTime lockedUntil;

    @ApiModelProperty(value = "最后登录时间")
    private LocalDateTime lastLoginAt;

    @ApiModelProperty(value = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
