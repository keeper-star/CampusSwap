package com.campusswap.VO;

import com.campusswap.entity.User;
import lombok.Data;

import java.util.List;

@Data
public class UserRegisterVO {

    private String token;

    private Long id;

    private String studentNo;

    private String nickname;

    private String avatarUrl;

    private String phone;

    private String campus;

    private String bio;

    private Integer creditScore;

    private String createdAt;

}
