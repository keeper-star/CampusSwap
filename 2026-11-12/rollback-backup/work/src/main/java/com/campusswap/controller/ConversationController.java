package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Conversation;
import com.campusswap.entity.Item;
import com.campusswap.entity.Message;
import com.campusswap.mapper.ConversationMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.MessageMapper;
import jakarta.annotation.Resource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话与消息，路径与 openapi.json 对齐：/conversations、/conversations/{id}/messages
 */
@RestController
public class ConversationController {

    @Resource
    private ConversationMapper conversationMapper;

    @Resource
    private MessageMapper messageMapper;

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private VoUtil voUtil;

    @PostMapping("/conversations")
    @Transactional
    public Result create(@RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Long itemId = body.get("commodityId") == null ? null : Long.valueOf(String.valueOf(body.get("commodityId")));
        if (itemId == null) {
            throw BizException.badRequest("商品 ID 不能为空");
        }
        Item item = itemMapper.selectById(itemId);
        if (item == null) {
            throw BizException.notFound("商品不存在");
        }
        if (me.equals(item.getSellerId())) {
            throw BizException.badRequest("不能与自己发起会话");
        }
        Conversation c = conversationMapper.selectOne(new LambdaQueryWrapper<Conversation>()
                .eq(Conversation::getItemId, itemId)
                .eq(Conversation::getBuyerId, me)
                .eq(Conversation::getSellerId, item.getSellerId())
                .last("limit 1"));
        if (c == null) {
            c = new Conversation()
                    .setItemId(itemId)
                    .setBuyerId(me)
                    .setSellerId(item.getSellerId())
                    .setBuyerUnread(0)
                    .setSellerUnread(0)
                    .setStatus("ACTIVE")
                    .setLastMessageAt(LocalDateTime.now())
                    .setDeleted(false);
            conversationMapper.insert(c);
        }
        Object content = body.get("content");
        if (content != null && !String.valueOf(content).isBlank()) {
            sendMessage(c, me, "TEXT", String.valueOf(content));
        }
        return Result.ok(voUtil.conversationVO(c, me));
    }

    @GetMapping("/conversations")
    public Result list(@RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "20") long size) {
        Long me = Auths.requireId();
        LambdaQueryWrapper<Conversation> w = new LambdaQueryWrapper<Conversation>()
                .and(q -> q.eq(Conversation::getBuyerId, me).or().eq(Conversation::getSellerId, me))
                .orderByDesc(Conversation::getLastMessageAt);
        Page<Conversation> p = conversationMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Conversation c : p.getRecords()) {
            records.add(voUtil.conversationVO(c, me));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @GetMapping("/conversations/{conversationId}")
    public Result detail(@PathVariable Long conversationId) {
        Long me = Auths.requireId();
        return Result.ok(voUtil.conversationVO(mustMember(conversationId, me), me));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public Result messages(@PathVariable Long conversationId,
                           @RequestParam(defaultValue = "1") long page,
                           @RequestParam(defaultValue = "30") long size) {
        Long me = Auths.requireId();
        mustMember(conversationId, me);
        Page<Message> p = messageMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)),
                new LambdaQueryWrapper<Message>().eq(Message::getConversationId, conversationId)
                        .orderByDesc(Message::getCreatedAt));
        List<Map<String, Object>> records = new ArrayList<>();
        List<Message> list = new ArrayList<>(p.getRecords());
        java.util.Collections.reverse(list);
        for (Message m : list) {
            records.add(voUtil.messageVO(m));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    @Transactional
    public Result send(@PathVariable Long conversationId, @RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        Conversation c = mustMember(conversationId, me);
        String content = body.get("content") == null ? null : String.valueOf(body.get("content")).trim();
        if (content == null || content.isEmpty()) {
            throw BizException.badRequest("消息内容不能为空");
        }
        if (content.length() > 500) {
            throw BizException.badRequest("消息不超过 500 字");
        }
        String type = body.get("type") == null ? "TEXT" : String.valueOf(body.get("type"));
        Message m = sendMessage(c, me, type, content);
        return Result.ok(voUtil.messageVO(m));
    }

    @PostMapping("/conversations/{conversationId}/read")
    public Result read(@PathVariable Long conversationId) {
        Long me = Auths.requireId();
        Conversation c = mustMember(conversationId, me);
        if (me.equals(c.getBuyerId())) {
            c.setBuyerUnread(0);
        } else {
            c.setSellerUnread(0);
        }
        conversationMapper.updateById(c);
        return Result.ok();
    }

    private Message sendMessage(Conversation c, Long senderId, String type, String content) {
        Message m = new Message()
                .setConversationId(c.getId())
                .setSenderId(senderId)
                .setType(type)
                .setContent(content)
                .setStatus("NORMAL")
                .setDeleted(false);
        messageMapper.insert(m);

        c.setLastMessageAt(m.getCreatedAt() == null ? LocalDateTime.now() : m.getCreatedAt());
        c.setLastMessagePreview(content.length() > 50 ? content.substring(0, 50) : content);
        if (senderId.equals(c.getBuyerId())) {
            c.setSellerUnread((c.getSellerUnread() == null ? 0 : c.getSellerUnread()) + 1);
        } else {
            c.setBuyerUnread((c.getBuyerUnread() == null ? 0 : c.getBuyerUnread()) + 1);
        }
        conversationMapper.updateById(c);
        return m;
    }

    private Conversation mustMember(Long id, Long me) {
        Conversation c = conversationMapper.selectById(id);
        if (c == null) {
            throw BizException.notFound("会话不存在");
        }
        if (!me.equals(c.getBuyerId()) && !me.equals(c.getSellerId())) {
            throw BizException.forbidden("无权访问该会话");
        }
        return c;
    }

    private static long clamp(long size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
