package com.campusswap.DTO;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;


@Data
public class UserLoginDTO {

    @ApiModelProperty(value = "用户ID")
    private Long id;

   @ApiModelProperty(value = "学号，全局唯一；对外脱敏展示")
   private String studentNo;

   @ApiModelProperty(value = "昵称，唯一，需通过敏感词校验")
   private String nickname;

   @ApiModelProperty(value = "BCrypt 密码哈希")
   private String passwordHash;

}
