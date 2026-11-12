package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Item;
import com.campusswap.entity.Report;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 举报，路径与 openapi.json 对齐：POST /reports、GET /users/me/reports
 */
@RestController
public class ReportController {

    @Resource
    private ReportMapper reportMapper;

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private UserMapper userMapper;

    @PostMapping("/reports")
    public Result create(@RequestBody Map<String, Object> body) {
        Long me = Auths.requireId();
        String targetType = body.get("targetType") == null ? null : String.valueOf(body.get("targetType"));
        Long targetId = body.get("targetId") == null ? null : Long.valueOf(String.valueOf(body.get("targetId")));
        String reasonType = body.get("reasonType") == null ? null : String.valueOf(body.get("reasonType"));
        if (targetType == null || !List.of("ITEM", "USER", "MESSAGE").contains(targetType)) {
            throw BizException.badRequest("举报对象类型不合法");
        }
        if (targetId == null) {
            throw BizException.badRequest("举报对象 ID 不能为空");
        }
        if (reasonType == null || reasonType.isBlank()) {
            throw BizException.badRequest("举报原因不能为空");
        }
        Report r = new Report()
                .setReporterId(me)
                .setTargetType(targetType)
                .setTargetId(targetId)
                .setReasonType(reasonType)
                .setDescription(body.get("description") == null ? null : String.valueOf(body.get("description")))
                .setEvidenceUrls(body.get("evidenceUrls") == null ? null : String.valueOf(body.get("evidenceUrls")))
                .setStatus("PENDING")
                .setDeleted(false);
        reportMapper.insert(r);
        if ("ITEM".equals(targetType)) {
            Item item = itemMapper.selectById(targetId);
            if (item != null) {
                item.setReportCount((item.getReportCount() == null ? 0 : item.getReportCount()) + 1);
                itemMapper.updateById(item);
            }
        }
        return Result.ok(reportVO(r));
    }

    @GetMapping("/users/me/reports")
    public Result mine(@RequestParam(defaultValue = "1") long page,
                       @RequestParam(defaultValue = "20") long size) {
        Long me = Auths.requireId();
        Page<Report> p = reportMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50)),
                new LambdaQueryWrapper<Report>().eq(Report::getReporterId, me).orderByDesc(Report::getCreatedAt));
        List<Map<String, Object>> records = new ArrayList<>();
        for (Report r : p.getRecords()) {
            records.add(reportVO(r));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    private Map<String, Object> reportVO(Report r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("reporterId", r.getReporterId());
        User reporter = r.getReporterId() == null ? null : userMapper.selectById(r.getReporterId());
        m.put("reporterNickname", reporter == null ? null : reporter.getNickname());
        m.put("targetType", r.getTargetType());
        m.put("targetId", r.getTargetId());
        m.put("targetSummary", summary(r));
        m.put("reasonType", r.getReasonType());
        m.put("description", r.getDescription());
        m.put("evidenceUrls", r.getEvidenceUrls());
        m.put("status", r.getStatus());
        m.put("handlerId", r.getHandlerId());
        m.put("handleAction", r.getHandleAction());
        m.put("handleNote", r.getHandleNote());
        m.put("handledAt", r.getHandledAt());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    private String summary(Report r) {
        if ("ITEM".equals(r.getTargetType()) && r.getTargetId() != null) {
            Item it = itemMapper.selectById(r.getTargetId());
            return it == null ? null : it.getTitle();
        }
        if ("USER".equals(r.getTargetType()) && r.getTargetId() != null) {
            User u = userMapper.selectById(r.getTargetId());
            return u == null ? null : u.getNickname();
        }
        return r.getTargetType() + "#" + r.getTargetId();
    }
}
