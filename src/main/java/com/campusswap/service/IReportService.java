package com.campusswap.service;

import com.campusswap.DTO.ReportDto;
import com.campusswap.Utils.Result;
import com.campusswap.entity.Report;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 举报 服务类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
public interface IReportService extends IService<Report> {

    /**
     * 提交举报
     * @param reportDto
     * @return
     */
    Result submitReport(ReportDto reportDto);

    /**
     * 获取我的举报记录
     * @param page
     * @param size
     * @return
     */
    Result getMyReports(Integer page, Integer size);
}
