package com.campusswap.vo;

import com.baomidou.mybatisplus.annotation.TableField;
import io.swagger.annotations.ApiModelProperty;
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
    @ApiModelProperty(value = "交付方式：MEETUP 面交 / DELIVERY 校内送达")
    private String tradeMode;
    @ApiModelProperty(value = "校区")
    private String campus;
    @ApiModelProperty(value = "封面图地址")
    private String coverUrl;
    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;
    private String nickname;
    private String sellerNickname;
    private Long favoriteCount;
}
