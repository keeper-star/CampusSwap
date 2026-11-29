package com.campusswap.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificationVo {
    private Long id;
    private String type;
    private String title;
    private String content;
    private Boolean readFlag;
    private Long refId;
    private LocalDateTime createdAt;
}
