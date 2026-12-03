package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campusswap.dto.ConversationsDto;
import com.campusswap.dto.SendMessageDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.Result;
import com.campusswap.vo.ConversationVo;
import com.campusswap.vo.MessageVo;
import com.campusswap.websocket.ChatSocketHandler;
import com.campusswap.entity.Conversation;
import com.campusswap.entity.Item;
import com.campusswap.entity.Message;
import com.campusswap.entity.User;
import com.campusswap.mapper.ConversationMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.MessageMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IConversationService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;

import jakarta.annotation.Nonnull;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>
 * 会话 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class ConversationServiceImpl extends ServiceImpl<ConversationMapper, Conversation> implements IConversationService {

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private MessageMapper messageMapper;

    @Autowired
    private ConversationMapper conversationMapper;
    /**
     * 创建会话
     * @param conversationsDto
     * @return
     */
    @Override
    public Result createConversation(ConversationsDto conversationsDto) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        // 判断用户是否登录
        if(token == null  || userId == null){
            return Result.fail( "请先登录");
        }
        // 判断商品ID是否为空
        Long commodityId = conversationsDto.getCommodityId();
        if(commodityId == null){
            return Result.fail( "商品ID不能为空");
        }
        // 判断对方用户ID是否为空
        Long peerId = conversationsDto.getPeerId();
        if (peerId == null){
            return Result.fail( "对方ID不能为空");
        }
        // 判断对方用户是否存在
        User peer = userMapper.selectById(peerId);
        if(peer == null){
            return Result.fail( "对方用户不存在");
        }
        String peerName = peer.getNickname();
        String peerAvatar = peer.getAvatarUrl();
        // 判断商品是否存在
        Item item = itemMapper.selectById(commodityId);
        if(item == null){
            return Result.fail( "商品不存在");
        }
        // 判断对方是否是商品的卖家
        if (!peerId.equals(item.getSellerId())) {
            return Result.fail("对方不是该商品卖家");
        }
        // 判断卖家是否能与自己会话
        if(userId.equals(item.getSellerId())) {
            return Result.fail( "卖家不能与自己会话");
        }
        // 判断会话是否存在
        Conversation conversation = this.lambdaQuery().eq(Conversation::getItemId, commodityId)
                .and(w -> w.eq(Conversation::getBuyerId, peerId).eq(Conversation::getSellerId, userId)
                        .or()
                        .eq(Conversation::getSellerId, peerId).eq(Conversation::getBuyerId, userId))
                .one();
        // 判断会话是否已关闭
        if (conversation != null && !"CLOSED".equals(conversation.getStatus()) )
        {
            // 会话已存在，返回会话信息
            ConversationVo conversationVo = getConversationVo(conversationsDto, item, peerName,peerAvatar);
            conversationVo.setId(conversation.getId());
            return Result.ok(conversationVo);
        }
        // 会话不存在，创建会话
        Conversation conversation1 = new Conversation();
        ConversationVo conversationVo = getConversationVo(conversationsDto, item, peerName,peerAvatar);
        packageConversation(conversation1, userId, item, peerName,peerId);
        this.save(conversation1);
        Long id = conversation1.getId();
        conversationVo.setId(id);
        return Result.ok(conversationVo);
    }

    /**
     * 组装要返回前端的会话信息
     */
    @Nonnull
    private static ConversationVo getConversationVo(ConversationsDto conversationsDto, Item item, String peerName,String peerAvatar) {
        ConversationVo conversationVo = new ConversationVo();
        conversationVo.setItemId(item.getId());
        conversationVo.setItemTitle(item.getTitle());
        conversationVo.setPeerId(conversationsDto.getPeerId());
        conversationVo.setPeerName(peerName);
        conversationVo.setPeerAvatar(peerAvatar);
        conversationVo.setLastMessagePreview( "您与" + peerName + "的会话");
        conversationVo.setLastMessageAt(LocalDateTime.now());
        conversationVo.setUnread(0L);
        conversationVo.setStatus("ACTIVE");
        conversationVo.setCreatedAt(LocalDateTime.now());
        return conversationVo;
    }

    /**
     * 包装会话信息
     */
    private static void packageConversation(Conversation conversation1, Long userId, Item item, String peerName,Long peerId) {
        conversation1.setSellerId(peerId);
        conversation1.setItemId(item.getId());
        conversation1.setBuyerId(userId);
        conversation1.setLastMessageAt(LocalDateTime.now());
        conversation1.setLastMessagePreview( "您与" + peerName + "的会话");
        conversation1.setBuyerUnread(0);
        conversation1.setSellerUnread(0);
        conversation1.setStatus("ACTIVE");
        conversation1.setCreatedAt(LocalDateTime.now());
        conversation1.setUpdatedAt(LocalDateTime.now());
    }

    /**
     * 根据用户ID获取会话列表
     */
    @Override
    public Result getConversationList(Integer page, Integer size) {
        page=page==null?1:page;
        size=size==null?10:size;
        Long userId = BaseContext.getUserId();
        // 判断用户是否登录
        if (userId == null){
            return Result.fail("请先登录");
        }
        // 分页查询会话列表
        PageHelper.startPage(page, size);
        QueryWrapper<Conversation> conversationQueryWrapper = new QueryWrapper<>();
        conversationQueryWrapper.eq("status", "ACTIVE")
                .eq("deleted", false)
                .orderByDesc("updated_at")
                .and(w -> w.eq("seller_id", userId).or().eq("buyer_id", userId));
        Page<Conversation> conversationPage = (Page<Conversation>) this.list(conversationQueryWrapper);
        // 组装会话ID列表
        List<Long> conversationIdList = conversationPage.stream().map(conversation -> {
            Long id = conversation.getId();
            return id;
        }).toList();
        if (conversationIdList.isEmpty()) {
            // 没有会话时直接返回空页，避免 Mapper 退化为全表查询
            return Result.ok(List.of(), conversationPage.getTotal());
        }
        // 根据会话ID列表获取会话信息
        List<ConversationVo> conversationVoList = conversationMapper.getConversationVoList(userId, conversationIdList);
        Long total = conversationPage.getTotal();
        return Result.ok(conversationVoList, total);
    }

    /**
     * 获取我的会话详情
     */
    @Override
    public Result getConversationDetail(Integer conversationId) {
        String token = BaseContext.getToken();
        if (token == null){
            return Result.fail("请先登录");
        }
        Conversation conversation = this.lambdaQuery().eq(Conversation::getId, conversationId).one();
        if (conversation == null){
            return Result.fail("会话不存在");
        }
        Long userId = BaseContext.getUserId();
        if (!userId.equals(conversation.getSellerId()) && !userId.equals(conversation.getBuyerId())){
            return Result.fail("无权限查看");
        }
        // 组装会话信息
        Long conversationIdLong = conversationId.longValue();
        List<ConversationVo> conversationVoList = conversationMapper.getConversationVoList(userId, List.of(conversationIdLong));
        if (conversationVoList.isEmpty()){
            return Result.fail("会话不存在");
        }
        ConversationVo conversationVo = conversationVoList.get(0);
        return Result.ok(conversationVo);
    }



    /**
     * 标记会话为已读
     */
    @Override
    public Result markAsRead(Integer conversationId) {
        String token = BaseContext.getToken();
        if (token == null){
            return Result.fail("请先登录");
        }
        Conversation conversation = this.lambdaQuery().eq(Conversation::getId, conversationId).one();
        if (conversation == null){
            return Result.fail("会话不存在");
        }
        Long userId = BaseContext.getUserId();
        if (!userId.equals(conversation.getSellerId()) && !userId.equals(conversation.getBuyerId())){
            return Result.fail("无权限查看");
        }
        this.lambdaUpdate().eq(Conversation::getId, conversationId)
                .setSql(userId.equals(conversation.getSellerId())
                        ? "seller_unread = 0" : "buyer_unread = 0")
                .update();
        return Result.ok();
    }
}