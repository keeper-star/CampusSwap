package com.campusswap.VO;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationVo {
    private Long id;
    private Long itemId;
    private String itemTitle;
    private Long peerId;
    private String peerName;
    private String peerAvatar;
    private String lastMessagePreview;
    private LocalDateTime lastMessageAt;
    private Long unread;
    private String status;
    private LocalDateTime createdAt;
}
