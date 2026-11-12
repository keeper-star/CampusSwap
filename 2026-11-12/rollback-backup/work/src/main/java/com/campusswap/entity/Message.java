package com.campusswap.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import java.io.Serializable;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * <p>
 * 消息
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("message")
@ApiModel(value="Message对象", description="消息")
public class Message implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "会话 ID")
    private Long conversationId;

    @ApiModelProperty(value = "发送者用户 ID")
    private Long senderId;

    @ApiModelProperty(value = "类型：TEXT/IMAGE/SYSTEM")
    private String type;

    @ApiModelProperty(value = "文本内容或图片 URL")
    private String content;

    @ApiModelProperty(value = "状态：NORMAL/BLOCKED")
    private String status;

    @ApiModelProperty(value = "逻辑删除：0 正常 1 已删除")
    private Boolean deleted;

    @ApiModelProperty(value = "发送时间（消息列表主排序键）")
    private LocalDateTime createdAt;

    @ApiModelProperty(value = "更新时间")
    private LocalDateTime updatedAt;


}
