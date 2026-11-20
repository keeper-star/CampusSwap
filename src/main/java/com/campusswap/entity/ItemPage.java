package com.campusswap.entity;

import lombok.Data;

import java.util.List;

@Data
public class ItemPage {
    private Integer pages;
    private Integer pageSize;
    private long total;
    private Integer current;
    private List list;
}
