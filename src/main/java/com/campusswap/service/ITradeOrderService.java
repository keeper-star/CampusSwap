package com.campusswap.service;

import com.campusswap.DTO.TradeOrderDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.TradeOrder;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 交易订单 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface ITradeOrderService extends IService<TradeOrder> {

    Result createOrder(TradeOrderDto tradeOrderDto);

    Result getOrders(String role, String status, Integer page, Integer size);

    Result getOrderDetail(Integer orderId);

    Result payOrder(Integer orderId);

    Result cancelOrder(Integer orderId,String cancelReason);

    Result confirmOrder(Integer orderId);

    Result shipOrder(Integer orderId);

    Result rejectOrder(Integer orderId, String rejectReason);

}
