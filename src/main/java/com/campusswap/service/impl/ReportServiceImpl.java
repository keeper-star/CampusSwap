package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.dto.ReportDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.Result;
import com.campusswap.vo.ReportVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.Message;
import com.campusswap.entity.Report;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.MessageMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IReportService;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    @Transactional
    @Override
    public Result submitReport(ReportDto reportDto) {
        String token = BaseContext.getToken();
        Long userId = BaseContext.getUserId();
        if (token == null || userId == null){
            return Result.fail( "用户未登录");
        }
        if (reportDto == null || reportDto.getTargetType() == null
                || reportDto.getTargetId() == null || reportDto.getTargetId() == 0){
            return Result.fail("举报目标不能为空");
        }
        String targetType = reportDto.getTargetType();
        Long targetId = reportDto.getTargetId();
        // 先校验目标存在，再落库，避免 save 之后 NPE 或留下无效举报
        Item item = null;
        User targetUser = null;
        Message message = null;
        switch (targetType) {
            case "ITEM" -> {
                item = itemMapper.selectById(targetId);
                if (item == null) {
                    return Result.fail("举报目标不存在");
                }
            }
            case "USER" -> {
                targetUser = userMapper.selectById(targetId);
                if (targetUser == null) {
                    return Result.fail("举报目标不存在");
                }
                if (userId.equals(targetId)) {
                    return Result.fail("不能举报自己");
                }
            }
            case "MESSAGE" -> {
                message = messageMapper.selectById(targetId);
                if (message == null) {
                    return Result.fail("举报目标不存在");
                }
            }
            default -> {
                return Result.fail("举报目标类型不合法");
            }
        }

        Report report = new Report();
        report.setReporterId(userId);
        BeanUtils.copyProperties(reportDto, report);
        // 实体用 JSON 字符串存证据；BeanUtils 不会把 String[] 自动转成 String
        report.setEvidenceUrls(reportDto.getEvidenceUrls() == null
                ? null : JSONUtil.toJsonStr(reportDto.getEvidenceUrls()));
        report.setStatus("PENDING");
        report.setDeleted(false);
        this.save(report);

        ReportVo reportVo = new ReportVo();
        BeanUtils.copyProperties(report, reportVo);
        if (item != null) {
            reportVo.setTargetTitle(item.getTitle());
            // 原子自增，避免整行更新覆盖并发变化的收藏数/浏览量
            itemMapper.update(null, new LambdaUpdateWrapper<Item>()
                    .setSql("report_count = report_count + 1")
                    .eq(Item::getId, targetId));
        } else if (targetUser != null) {
            reportVo.setTargetTitle(targetUser.getNickname());
        } else if (message != null) {
            reportVo.setTargetTitle(message.getContent());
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
        if (reportIds.isEmpty()) {
            // 没有举报记录时直接返回空页，避免 Mapper 退化为全表查询
            return Result.ok(List.of(), reportList.getTotal());
        }
        // 标题与举报在同一联表查询中返回，避免两次查询顺序不一致导致标题错位
        List<ReportVo> reportVoList = this.baseMapper.getReportVoList(reportIds);
        return Result.ok(reportVoList, reportList.getTotal());
    }
}