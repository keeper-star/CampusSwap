package com.campusswap.VO;

import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class OtherUserInfoVo extends UserLoginVO {

    /** 在售商品数（按该用户作为卖家统计） */
    private Long onSaleCount;

    /** 已完成订单数（按该用户作为卖家统计） */
    private Long soldCount;
}
