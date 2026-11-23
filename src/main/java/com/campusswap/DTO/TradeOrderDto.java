package com.campusswap.DTO;

import lombok.Data;

@Data
public class TradeOrderDto {
    private Long commodityId;
    private String tradePlace;
    private String remark;
}
