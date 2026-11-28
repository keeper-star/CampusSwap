package com.campusswap.service;

import com.campusswap.DTO.SendMessageDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Message;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 消息 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IMessageService extends IService<Message> {

    /**
     * 发送消息
     */
    Result sendMessage(Integer conversationId, SendMessageDto sendMessageDto);

    /**
     * 获取消息列表
     * @param conversationId
     * @param page
     * @param size
     * @return
     */
    Result getMessages(Integer conversationId, Integer page, Integer size);

}
