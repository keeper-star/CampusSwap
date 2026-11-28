package com.campusswap.controller;


import com.campusswap.DTO.SendMessageDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.IMessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 消息 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
public class MessageController {

    @Autowired
    private IMessageService messageService;
    /**
     * 发送消息
     */
    @PostMapping("conversations/{conversationId}/messages")
    public Result sendMessage(@PathVariable Integer conversationId, @RequestBody SendMessageDto sendMessageDto) {
        return messageService.sendMessage(conversationId, sendMessageDto);
    }

    /**
     * 拉取消息列表
     */
    @GetMapping("conversations/{conversationId}/messages")
    public Result getMessages(@PathVariable Integer conversationId, @RequestParam Integer page, @RequestParam Integer size) {
        return messageService.getMessages(conversationId, page, size);
    }

}
