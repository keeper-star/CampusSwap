package com.campusswap.VO;

import java.math.BigDecimal;
import lombok.Data;
@Data
public class TradeOrderVo {
    private Long id;
    private String orderNo;
    private Long sellerId;
    private Long buyerId;
    private Long itemId;
    private BigDecimal price;
    private String status;
    private String confirmDeadTime;
    private String buyerMessage;
}
