package com.campusswap.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;


@Data
public class UserRegisterDTO  {

   @NotBlank(message = "学号不能为空")
   @Size(max = 20, message = "学号长度不能超过 20 位")
   @Schema(description = "学号，全局唯一；对外脱敏展示")
   private String studentNo;

   @NotBlank(message = "昵称不能为空")
   @Size(max = 20, message = "昵称长度不能超过 20 个字符")
   @Schema(description = "昵称，唯一，需通过敏感词校验")
   private String nickname;

   @Schema(description = "手机号，可选，默认不公开")
   private String phone;

   @NotBlank(message = "密码不能为空")
   @Size(min = 8, max = 32, message = "密码长度需为 8~32 位")
   @Schema(description = "用户哈希后的密码")
   private String passwordHash;

   @Schema(description = "校区")
   private String campus;

}