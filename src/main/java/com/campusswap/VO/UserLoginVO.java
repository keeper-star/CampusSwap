package com.campusswap.VO;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserLoginVO {

    private String token;

    private Long id;

    private String studentNo;

    private String nickname;

    private String avatarUrl;

    private String phone;

    private String campus;

    private String bio;

    private Integer creditScore;

    private LocalDateTime createdAt;
}
