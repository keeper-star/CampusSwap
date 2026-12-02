package com.campusswap.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;


@Data
public class UserRegisterDTO  {

   @Schema(description = "学号，全局唯一；对外脱敏展示")
   private String studentNo;

   @Schema(description = "昵称，唯一，需通过敏感词校验")
   private String nickname;

   @Schema(description = "手机号，可选，默认不公开")
   private String phone;

   @Schema(description = "用户哈希后的密码")
   private String passwordHash;

   @Schema(description = "校区")
   private String campus;

}