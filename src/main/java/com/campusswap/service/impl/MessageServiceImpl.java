package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campusswap.DTO.SendMessageDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.MessageVo;
import com.campusswap.WebSocket.ChatSocketHandler;
import com.campusswap.entity.Conversation;
import com.campusswap.entity.Message;
import com.campusswap.mapper.ConversationMapper;
import com.campusswap.mapper.MessageMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IMessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>
 * 消息 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements IMessageService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private MessageMapper messageMapper;
    @Autowired
    private ChatSocketHandler chatSocketHandler;
    @Autowired
    private ConversationMapper conversationMapper;
    /**
     * 发送消息
     */
    @Override
    public Result sendMessage(Integer conversationId, SendMessageDto sendMessageDto) {
        String token = BaseContext.getToken();
        if (token == null){
            return Result.fail("请先登录");
        }
        Conversation conversation = conversationMapper.selectOne(new QueryWrapper<Conversation>().eq("id", conversationId));
        if (conversation == null){
            return Result.fail("会话不存在");
        }
        Long userId = BaseContext.getUserId();
        if (!userId.equals(conversation.getSellerId()) && !userId.equals(conversation.getBuyerId())){
            return Result.fail("无权限查看");
        }
        String content = sendMessageDto.getContent();
        if (content == null || content.isEmpty() || content.equals(" ")){
            return Result.fail("内容不能为空");
        }
        if (content.length()>500)
        {
            return Result.fail("内容不能超过500个字符");
        }
        String userName = userMapper.getUserNameByUserId(userId);
        // 组装消息返回对象
        MessageVo messageVo = new MessageVo();
        messageVo.setConversationId(conversationId.longValue());
        messageVo.setSenderId(userId);
        messageVo.setSenderName(userName);
        messageVo.setContent(content);
        messageVo.setStatus("NORMAL");
        messageVo.setCreatedAt(LocalDateTime.now());
        Message message = new Message();
        BeanUtils.copyProperties(messageVo, message);
        messageMapper.insert(message);
        Long id = message.getId();
        messageVo.setId(id);
        // 2. 构造要发送的数据
        Long peerId = userId.equals(conversation.getBuyerId())
                ? conversation.getSellerId() : conversation.getBuyerId();        // 3. 推给「另一个人」
        Map<String, Object> frame = new HashMap<>();
        frame.put("type", "NEW_MESSAGE");
        frame.put("data", messageVo);
        // 4. 更新会话未读数
        if(userId.equals(conversation.getBuyerId()))
        {
            UpdateWrapper<Conversation> updateWrapper = new UpdateWrapper<Conversation>()
                    .setSql("seller_unread = seller_unread + 1")
                    .eq("id", conversationId);
            conversationMapper.update(null, updateWrapper);
        } else {
            UpdateWrapper<Conversation> updateWrapper = new UpdateWrapper<Conversation>()
                    .setSql("buyer_unread = buyer_unread + 1")
                    .eq("id", conversationId);
            conversationMapper.update(null, updateWrapper);
        }
        chatSocketHandler.sendToUser(peerId, JSONUtil.toJsonStr(frame));
        return Result.ok(messageVo);
    }

    /**
     * 获取卖家或买家会话消息列表
     */
    @Override
    public Result getMessages(Integer conversationId, Integer page, Integer size) {
        page=page==null?1:page;
        size=size==null?10:size;
        String token = BaseContext.getToken();
        if (token == null){
            return Result.fail("请先登录");
        }
        Conversation conversation = conversationMapper.selectOne(new QueryWrapper<Conversation>().eq("id", conversationId));
        if (conversation == null){
            return Result.fail("会话不存在");
        }
        Long userId = BaseContext.getUserId();
        Long sellerId = conversation.getSellerId();
        Long buyerId = conversation.getBuyerId();
        if (!userId.equals(sellerId) && !userId.equals(buyerId)){
            return Result.fail("无权限查看");
        }
        PageHelper.startPage(page, size);
        QueryWrapper<Message> messageQueryWrapper = new QueryWrapper<>();
        Page<Message> messagePageList = (Page<Message>) messageMapper.selectList(messageQueryWrapper
                .eq("conversation_id", conversationId)
                .eq("status", "NORMAL")
                .eq("deleted", false)
                .and(w -> w.eq("sender_id", sellerId).or().eq("sender_id", buyerId))
                .orderByDesc("created_at"));
        Long total = messagePageList.getTotal();
        List<MessageVo> messageVoList = messagePageList.stream().map(message -> {
            MessageVo messageVo = new MessageVo();
            BeanUtils.copyProperties(message, messageVo);
            return messageVo;
        }).toList();
        return Result.ok(messageVoList, total);
    }

}
