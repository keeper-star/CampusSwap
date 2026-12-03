package com.campusswap.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;


@Data
public class UserLoginDTO {

   @Size(max = 20, message = "学号长度不能超过 20 位")
   @Schema(description = "学号，全局唯一；对外脱敏展示")
   private String studentNo;

   @Size(max = 20, message = "昵称长度不能超过 20 个字符")
   @Schema(description = "昵称，唯一，需通过敏感词校验")
   private String nickname;

   @Size(max = 64, message = "密码长度不合法")
   @Schema(description = "用户哈希后的密码")
   private String passwordHash;

}