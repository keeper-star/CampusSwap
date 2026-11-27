package com.campusswap.service;

import com.campusswap.DTO.ConversationsDto;
import com.campusswap.DTO.SendMessageDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Conversation;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 会话 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IConversationService extends IService<Conversation> {

    /**
     * 创建会话
     * @param conversationsDto
     * @return
     */
    Result createConversation(ConversationsDto conversationsDto);

    /**
     * 获取会话列表
     * @param page
     * @param size
     * @return
     */
    Result getConversationList(Integer page, Integer size);

    /**
     * 获取会话详情
     * @param conversationId
     * @return
     */
    Result getConversationDetail(Integer conversationId);

    /**
     * 获取消息列表
     * @param conversationId
     * @param page
     * @param size
     * @return
     */
    Result getMessages(Integer conversationId, Integer page, Integer size);

    /**
     * 发送消息
     * @param conversationId
     * @param sendMessageDto
     * @return
     */
    Result sendMessage(Integer conversationId, SendMessageDto sendMessageDto);

    /**
     * 标记会话为已读
     * @param conversationId
     * @return
     */
    Result markAsRead(Integer conversationId);

}
