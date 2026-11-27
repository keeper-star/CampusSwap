package com.campusswap.VO;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;
@Data
public class OrderPageVo {
    private Long id;
    private Long buyerId;
    private String orderNo;
    private Long sellerId;
    private String sellerNickname;
    private String buyerNickname;
    private String agreePlace;
    private String commodityTitle;
    private String commodityCover;
    private BigDecimal price;
    private Long commodityId;
    private String status;
    private String rejectReason;
    private String cancelReason;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private LocalDateTime expireAt;
}
