package com.campusswap.mapper;

import com.campusswap.vo.OrderPageVo;
import com.campusswap.entity.TradeOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    @Select("select * from trade_order where status = #{delivered} and receive_deadline< #{timeout}")
    List<TradeOrder> cancelUnconfirmedOrder(String delivered, LocalDateTime timeout);

    @Update("UPDATE trade_order SET status = 'CANCELLED', cancel_reason = #{reason}, cancel_by = 'SYSTEM', active_flag = NULL " +
            "WHERE id = #{orderId} AND status = 'PENDING_SELLER'")
    int systemCancelOrderOptimistic(@Param("orderId") Long orderId, @Param("reason") String reason);

    @Update("UPDATE trade_order SET status = 'COMPLETED', completed_at = NOW(), active_flag = NULL " +
            "WHERE id = #{orderId} AND status = 'DELIVERED'")
    int systemConfirmOrderOptimistic(@Param("orderId") Long orderId);

    // Optimistic Lock Update 乐观锁更新
    // TradeOrderMapper — 带权限校验的乐观锁
    @Update("UPDATE trade_order SET status = 'AGREED', agree_time = NOW() " +
            "WHERE id = #{orderId} AND status = 'PENDING_SELLER' AND buyer_id = #{userId}")
    int payOrderOptimistic(@Param("orderId") Long orderId, @Param("userId") Long userId);

    @Update("UPDATE trade_order SET status = 'CANCELLED', cancel_reason = #{reason}, cancel_by = 'BUYER', active_flag = NULL WHERE id = #{orderId} AND status = 'PENDING_SELLER'")
    int cancelOrderOptimistic(@Param("orderId") Long orderId, @Param("reason") String reason);

    @Update("UPDATE trade_order SET status = 'DELIVERED', receive_deadline = NOW() + INTERVAL 48 HOUR WHERE id = #{orderId} AND status = 'AGREED'")
    int shipOrderOptimistic(@Param("orderId") Long orderId);

    @Update("UPDATE trade_order SET status = 'COMPLETED', completed_at = NOW(), active_flag = NULL WHERE id = #{orderId} AND status = 'DELIVERED'")
    int confirmOrderOptimistic(@Param("orderId") Long orderId);

    @Update("UPDATE trade_order SET status = 'REJECTED', reject_reason = #{reason}, cancel_by = 'SELLER', active_flag = NULL WHERE id = #{orderId} AND status = 'AGREED'")
    int rejectOrderOptimistic(@Param("orderId") Long orderId, @Param("reason") String reason);
}