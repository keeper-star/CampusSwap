package com.campusswap.VO;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReviewVo {
    private Long id;
    private Long orderId;
    private Long itemId;
    private Long reviewerId;
    private String reviewerNickname;
    private String reviewerAvatar;
    private Long  revieweeId;
    private String role;
    private Integer rating;
    private String content;
    private String[] tags;
    private Boolean anonymous;
    private String status;
    private LocalDateTime createdAt;
}
