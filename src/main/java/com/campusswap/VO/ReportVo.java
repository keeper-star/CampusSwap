package com.campusswap.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReportVo {

    private Long id;
    private Long reporterId;
    private String reporterNickname;
    private String targetType;
    private Long targetId;
    private String targetTitle;
    private String reasonType;
    private String description;
    private String evidenceUrls;
    private String status;
    private String handleAction;
    private String handleNote;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;


}
