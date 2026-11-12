package com.campusswap.DTO;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;


@Data
public class UserRegisterDTO  {

   @ApiModelProperty(value = "学号，全局唯一；对外脱敏展示")
   private String studentNo;

   @ApiModelProperty(value = "昵称，唯一，需通过敏感词校验")
   private String nickname;

   @ApiModelProperty(value = "手机号，可选，默认不公开")
   private String phone;

   @ApiModelProperty(value = "BCrypt 密码哈希")
   private String passwordHash;

   @ApiModelProperty(value = "校区")
   private String campus;

}
