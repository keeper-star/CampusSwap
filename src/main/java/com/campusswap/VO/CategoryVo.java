package com.campusswap.VO;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 商品分类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("category")
@ApiModel(value="Category对象", description="商品分类")
public class CategoryVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @ApiModelProperty(value = "分类名称，如“数码电子/手机”")
    private String name;

    @ApiModelProperty(value = "父分类 ID，顶级为 0")
    private Long parentId;

    @ApiModelProperty(value = "层级：1 顶级 / 2 二级")
    private Integer level;

    @ApiModelProperty(value = "图标 URL 或 emoji")
    private String iconUrl;

    @ApiModelProperty(value = "排序值，升序展示")
    private Integer sort;

    @ApiModelProperty(value = "状态：ENABLED/DISABLED")
    private String status;

    @ApiModelProperty(value = "在售商品数（冗余统计，可异步刷新）")
    private Integer itemCount;

}
