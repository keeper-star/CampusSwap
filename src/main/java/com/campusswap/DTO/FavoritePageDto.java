package com.campusswap.DTO;

import lombok.Data;

import java.util.List;

@Data
public class FavoritePageDto {

    private Integer page;
    private Integer size;
    private List list;
    private Long total;
}
