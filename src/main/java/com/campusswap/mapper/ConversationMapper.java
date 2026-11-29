package com.campusswap.mapper;

import com.campusswap.vo.ConversationVo;
import com.campusswap.entity.Conversation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * <p>
 * 会话 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface ConversationMapper extends BaseMapper<Conversation> {

    List<ConversationVo> getConversationVoList(@Param("userId") Long userId ,@Param("conversationIdList") List<Long> conversationIdList);


}
