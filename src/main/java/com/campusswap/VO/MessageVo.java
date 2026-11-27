package com.campusswap.VO;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MessageVo {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String senderName;
    private String type;
    private String content;
    private String status;
    private LocalDateTime createdAt;
}
