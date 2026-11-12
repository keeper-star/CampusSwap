package com.campusswap.service.impl;

import com.campusswap.entity.Message;
import com.campusswap.mapper.MessageMapper;
import com.campusswap.service.IMessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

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

}
