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
 * 邮箱验证码
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("email_verification")
@Schema(name = "EmailVerification对象", description = "邮箱验证码")
public class EmailVerification implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Schema(description = "目标邮箱")
    private String email;

    @Schema(description = "验证码")
    private String code;

    @Schema(description = "场景：REGISTER/RESET_PASSWORD")
    private String scene;

    @Schema(description = "是否已使用：0 否 1 是")
    private Boolean used;

    @Schema(description = "过期时间（默认 5 分钟）")
    private LocalDateTime expireAt;

    @Schema(description = "请求 IP")
    private String ip;

    @Schema(description = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;


}
