package com.campusswap.VO;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 商品
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("item")
@ApiModel(value="Item对象", description="商品")
public class MyItemPublishVo implements Serializable {

    @ApiModelProperty(value = "标题，2~40 字")
    private String title;


    @ApiModelProperty(value = "售价（元）")
    private BigDecimal price;


    @ApiModelProperty(value = "封面图地址")
    private String coverUrl;

    @ApiModelProperty(value = "状态：PENDING_REVIEW/ON_SALE/RESERVED/SOLD/OFF_SHELF/REJECTED/EXPIRED/BANNED/DELETED")
    private String status;


    @ApiModelProperty(value = "收藏数")
    private Integer favoriteCount=0;

    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createdAt;




}
