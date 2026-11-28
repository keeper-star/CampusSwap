package com.campusswap.mapper;

import com.campusswap.VO.ReportVo;
import com.campusswap.entity.Report;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 举报 Mapper 接口
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface ReportMapper extends BaseMapper<Report> {

    /**
     * 根据举报id列表获取举报信息
     * @param reportIds
     * @return
     */
    List<ReportVo> getReportVoList(@Param("reportIds") List<Long> reportIds);

    /**
     * 根据举报目标类型列表获取举报标题列表
     * @param targetTypeList
     * @return
     */
    List<String> getReportTitleList(@Param("targetTypeList") List<String> targetTypeList);

    /**
     * 管理端：根据举报 ID 列表，联表查出举报人昵称与目标标题
     * @param reportIds
     * @return
     */
    List<ReportVo> getAdminReportVoList(@Param("reportIds") List<Long> reportIds);
}
