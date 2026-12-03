package com.campusswap.controller;

import com.campusswap.dto.ReportDto;
import com.campusswap.utils.Result;
import com.campusswap.service.IReportService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 举报 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
public class ReportController {

    @Autowired
    private IReportService reportService;


    /**
     * 提交举报
     * @return
     */
    @PostMapping("/reports")
    public Result submitReport(@Valid @RequestBody ReportDto reportDto) {
        return reportService.submitReport(reportDto);
    }

    /**
     *  查看我的举报记录
     */
    @GetMapping("/reports")
    public Result getMyReports(@RequestParam Integer page, @RequestParam Integer size) {
        return reportService.getMyReports(page, size);
    }
}