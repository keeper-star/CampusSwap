package com.campusswap.VO;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 举报记录（管理端）
 */
@Data
public class AdminReportVo {

    private Long id;
    private Long reporterId;
    private String reporterNickname;
    private String targetType;
    private Long targetId;
    private String targetTitle;
    private String reasonType;
    private String description;
    private List<String> evidenceUrls;
    private String status;
    private String handleAction;
    private String handleNote;
    private LocalDateTime createdAt;
}
