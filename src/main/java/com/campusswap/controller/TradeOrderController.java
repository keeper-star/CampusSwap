package com.campusswap.controller;


import com.campusswap.DTO.CancelOrderDto;
import com.campusswap.DTO.TradeOrderDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.ITradeOrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 交易订单 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/trade-order")
public class TradeOrderController {

    @Autowired
    private ITradeOrderService tradeOrderService;

    /**
     * 创建订单
     * @param tradeOrderDto
     * @return
     */
    @PostMapping("/orders")
    public Result createOrder(@RequestBody TradeOrderDto tradeOrderDto) {
        return tradeOrderService.createOrder(tradeOrderDto);
    }

    /**
     * 获取订单
     * @param role
     * @param status
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/orders")
    public Result getOrders(@RequestParam String role,@RequestParam(required = false) String status,
                            @RequestParam Integer page,@RequestParam Integer size) {
        return tradeOrderService.getOrders(role,status,page,size);
    }

    /**
     * 获取订单详情
     */
    @GetMapping("/orders/{orderId}")
    public Result getOrderDetail(@PathVariable Integer orderId) {
        return tradeOrderService.getOrderDetail(orderId);
    }

    /**
     * 模拟支付
     */
    @PostMapping("/orders/{orderId}/pay")
    public Result payOrder(@PathVariable Integer orderId) {
        return tradeOrderService.payOrder(orderId);
    }

    /**
     * 取消订单
     */
    @PostMapping("/orders/{orderId}/cancel")
    public Result cancelOrder(@PathVariable Integer orderId,@RequestBody CancelOrderDto cancelOrderDto) {
        return tradeOrderService.cancelOrder(orderId,cancelOrderDto.getReason());
    }

    /**
     * 确认收货
     */
    @PostMapping("/orders/{orderId}/confirm")
    public Result confirmOrder(@PathVariable Integer orderId) {
        return tradeOrderService.confirmOrder(orderId);
    }

    /**
     * 卖家发货
     */
    @PostMapping("/orders/{orderId}/ship")
    public Result shipOrder(@PathVariable Integer orderId) {
        return tradeOrderService.shipOrder(orderId);
    }

    /**
     * 卖家拒绝发货
     */
    @PostMapping("/orders/{orderId}/reject")
    public Result rejectOrder(@PathVariable Integer orderId,@RequestBody CancelOrderDto cancelOrderDto) {
        return tradeOrderService.rejectOrder(orderId,cancelOrderDto.getReason());
    }

}
