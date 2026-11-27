package com.campusswap.controller;


import com.campusswap.DTO.ConversationsDto;
import com.campusswap.DTO.SendMessageDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.IConversationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 会话 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
public class ConversationController {

    @Autowired
    private IConversationService conversationService;

    /**
     * 创建会话
     *
     * @param conversationsDto
     * @return
     */
    @PostMapping("/conversations")
    public Result createConversation(@RequestBody ConversationsDto conversationsDto) {
        return conversationService.createConversation(conversationsDto);
    }

    /**
     * 获取会话列表
     */
    @GetMapping("/conversations")
    public Result getConversationList(@RequestParam Integer page, @RequestParam Integer size) {
        return conversationService.getConversationList(page, size);
    }

    /**
     * 获取会话详情
     */
    @GetMapping("/conversations/{conversationId}")
    public Result getConversationDetail(@PathVariable Integer conversationId) {
        return conversationService.getConversationDetail(conversationId);
    }

    /**
     * 拉取消息列表
     */
    @GetMapping("conversations/{conversationId}/messages")
    public Result getMessages(@PathVariable Integer conversationId, @RequestParam Integer page, @RequestParam Integer size) {
        return conversationService.getMessages(conversationId, page, size);
    }

    /**
     * 发送消息
     */
    @PostMapping("conversations/{conversationId}/messages")
    public Result sendMessage(@PathVariable Integer conversationId, @RequestBody SendMessageDto sendMessageDto) {
        return conversationService.sendMessage(conversationId, sendMessageDto);
    }

    /**
     * 标记会话为已读
     */
    @PostMapping("/conversations/{conversationId}/read")
    public Result markAsRead(@PathVariable Integer conversationId) {
        return conversationService.markAsRead(conversationId);
    }
}