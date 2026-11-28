package com.campusswap.VO;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 待审核商品（管理端）
 */
@Data
public class PendingItemVo {

    private Long id;
    private String title;
    private String coverUrl;
    private BigDecimal price;
    private Long categoryId;
    private String categoryName;
    private Long sellerId;
    private String sellerNickname;
    private String status;
    private Integer reportCount;
    private LocalDateTime createdAt;
}
