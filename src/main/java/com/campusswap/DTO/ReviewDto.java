package com.campusswap.dto;

import lombok.Data;

@Data
public class ReviewDto {
    private Integer rating;
    private String content;
    private String[] tags;
    private Boolean anonymous;
}
