package com.campusswap.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class FavoriteVo {
    private Long itemId;
    private String title;
    private BigDecimal price;
    private BigDecimal originalPrice;
    @TableField("`condition`")
    private String condition;
    @Schema(description = "商品状态：ON_SALE/RESERVED/SOLD")
    private String status;
    @Schema(description = "交付方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;
    @Schema(description = "校区")
    private String campus;
    @Schema(description = "封面图地址")
    private String coverUrl;
    @Schema(description = "创建时间")
    private LocalDateTime createdAt;
    private String nickname;
    private String sellerNickname;
    private Long favoriteCount;
}
