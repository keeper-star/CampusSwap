package com.campusswap.dto;

import lombok.Data;

@Data
public class ReportDto {
    private String targetType;
    private Long targetId;
    private String reasonType;
    private String description;
    private String[] evidenceUrls;
}
