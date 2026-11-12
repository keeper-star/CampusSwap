package com.campusswap.VO;

import com.campusswap.entity.User;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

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
