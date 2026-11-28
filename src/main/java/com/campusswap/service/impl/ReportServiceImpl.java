package com.campusswap.service.impl;

import com.campusswap.DTO.ReportDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.VO.ReportVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.Message;
import com.campusswap.entity.Report;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.MessageMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IReportService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 举报 服务实现类
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@Service
public class ReportServiceImpl extends ServiceImpl<ReportMapper, Report> implements IReportService {


    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private MessageMapper messageMapper;
    /**
     * 提交举报
     * @param reportDto
     * @return
     */
    @Override
    public Result submitReport(ReportDto reportDto) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        if(reportDto.getTargetType() == null || reportDto.getTargetId() == null || reportDto.getTargetId()==0){
            return Result.fail("举报目标不能为空");
        }
        if(reportDto.getTargetType().equals("USER") && userId.equals(reportDto.getTargetId()))
        {
            return Result.fail("不能举报自己");
        }
        String targetType = reportDto.getTargetType();
        Report report = new Report();
        report.setReporterId(userId);
        BeanUtils.copyProperties(reportDto, report);
        this.save(report);
        ReportVo reportVo = new ReportVo();
        switch(targetType){
            case "ITEM":
                Item item = itemMapper.selectById(reportDto.getTargetId());
                BeanUtils.copyProperties(report, reportVo);
                reportVo.setTargetTitle(item.getTitle());
                item.setReportCount(item.getReportCount()==null? 1 : item.getReportCount() + 1);
                itemMapper.updateById(item);
                break;
            case "USER":
                String nickname = userMapper.selectById(reportDto.getTargetId()).getNickname();
                BeanUtils.copyProperties(report, reportVo);
                reportVo.setTargetTitle(nickname);
                break;
            case "MESSAGE":
                String content = messageMapper.selectById(reportDto.getTargetId()).getContent();
                BeanUtils.copyProperties(report, reportVo);
                reportVo.setTargetTitle(content);
                break;
        }
        return Result.ok(reportVo);
    }

    /**
     * 获取我的举报记录
     */
    @Override
    public Result getMyReports(Integer page, Integer size) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail("用户未登录");
        }
        page=page==null?1:page;
        size=size==null?10:size;
        PageHelper.startPage(page, size);
        Page<Report> reportList = (Page<Report>) this.lambdaQuery().eq(Report::getReporterId, userId).orderByDesc(Report::getCreatedAt).list();
        List<Long> reportIds = reportList.stream().map(Report::getId).toList();
        List<ReportVo> reportVoList = this.baseMapper.getReportVoList(reportIds);
        List<String> targetTypeList = reportVoList.stream().map(ReportVo::getTargetType).toList();
        List<String> reportTitleList = this.baseMapper.getReportTitleList(targetTypeList);
        reportVoList.forEach(reportVo -> {
            reportVo.setTargetTitle(reportTitleList.get(reportVoList.indexOf(reportVo)));
        });
        return Result.ok(reportVoList, reportList.getTotal());
    }
}
