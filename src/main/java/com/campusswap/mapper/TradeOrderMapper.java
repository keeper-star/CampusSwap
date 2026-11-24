package com.campusswap.mapper;

import com.campusswap.VO.OrderPageVo;
import com.campusswap.entity.TradeOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 交易订单 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface TradeOrderMapper extends BaseMapper<TradeOrder> {

    List<TradeOrder> getByCondition(@Param("tradeIdList") List<Long> tradeIdList);

    @Select("select id from trade_order where item_id = #{itemId} and active_flag = 1 and deleted = 0 order by id desc limit 1")
    Long selectActiveOrderId(Long itemId);

    @Select("select * from trade_order where status = #{pendingSeller} and created_at < #{time}")
    List<TradeOrder> cancelOrder(String pendingSeller, LocalDateTime time);

    int batchCancelOrder(@Param("ids") List<Long> ids, @Param("reason") String reason);

    @Select("select * from trade_order where status = #{delivered} and receive_deadline< #{timeout}")
    List<TradeOrder> cancelUnconfirmedOrder(String delivered, LocalDateTime timeout);

    int batchCancelOrderCompleted(@Param("ids") List<Long> orderIds, @Param("reason") String reason);
}