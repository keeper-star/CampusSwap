package com.campusswap.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusswap.Utils.Auths;
import com.campusswap.Utils.BizException;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.VoUtil;
import com.campusswap.entity.Category;
import com.campusswap.entity.Item;
import com.campusswap.entity.Report;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.TradeOrderMapper;
import com.campusswap.mapper.UserMapper;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端，路径与 openapi.json 的 /admin/** 对齐。
 */
@RestController
public class AdminController {

    @Resource
    private ItemMapper itemMapper;

    @Resource
    private ReportMapper reportMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private TradeOrderMapper orderMapper;

    @Resource
    private VoUtil voUtil;

    @GetMapping("/admin/commodities/pending")
    public Result pending(@RequestParam(defaultValue = "1") long page,
                          @RequestParam(defaultValue = "20") long size) {
        admin();
        Page<Item> p = itemMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)),
                new LambdaQueryWrapper<Item>().eq(Item::getStatus, "PENDING_REVIEW")
                        .orderByAsc(Item::getCreatedAt));
        List<Map<String, Object>> records = new ArrayList<>();
        for (Item it : p.getRecords()) {
            records.add(voUtil.commodityVO(it, false));
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @PostMapping("/admin/commodities/{id}/audit")
    public Result audit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        admin();
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        boolean approved = Boolean.parseBoolean(String.valueOf(body.get("approved")));
        if (approved) {
            it.setStatus("ON_SALE");
            it.setPublishedAt(LocalDateTime.now());
            it.setRejectReason(null);
        } else {
            it.setStatus("REJECTED");
            it.setRejectReason(body.get("reason") == null ? null : String.valueOf(body.get("reason")));
        }
        itemMapper.updateById(it);
        return Result.ok(voUtil.commodityVO(it, false));
    }

    @PostMapping("/admin/commodities/{id}/take-down")
    public Result takeDown(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        admin();
        Item it = itemMapper.selectById(id);
        if (it == null) {
            throw BizException.notFound("商品不存在");
        }
        it.setStatus("BANNED");
        it.setViolationCount((it.getViolationCount() == null ? 0 : it.getViolationCount()) + 1);
        it.setRejectReason(body == null || body.get("note") == null ? "违规下架" : String.valueOf(body.get("note")));
        itemMapper.updateById(it);
        return Result.ok(voUtil.commodityVO(it, false));
    }

    @GetMapping("/admin/reports")
    public Result reports(@RequestParam(required = false) String status,
                          @RequestParam(defaultValue = "1") long page,
                          @RequestParam(defaultValue = "20") long size) {
        admin();
        LambdaQueryWrapper<Report> w = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            w.eq(Report::getStatus, status);
        }
        w.orderByAsc(Report::getCreatedAt);
        Page<Report> p = reportMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Report r : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("reporterId", r.getReporterId());
            User reporter = r.getReporterId() == null ? null : userMapper.selectById(r.getReporterId());
            m.put("reporterNickname", reporter == null ? null : reporter.getNickname());
            m.put("targetType", r.getTargetType());
            m.put("targetId", r.getTargetId());
            Item target = "ITEM".equals(r.getTargetType()) && r.getTargetId() != null
                    ? itemMapper.selectById(r.getTargetId()) : null;
            m.put("targetSummary", target == null ? null : target.getTitle());
            m.put("reasonType", r.getReasonType());
            m.put("description", r.getDescription());
            m.put("evidenceUrls", r.getEvidenceUrls());
            m.put("status", r.getStatus());
            m.put("handleAction", r.getHandleAction());
            m.put("handleNote", r.getHandleNote());
            m.put("handledAt", r.getHandledAt());
            m.put("createdAt", r.getCreatedAt());
            records.add(m);
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @PostMapping("/admin/reports/{reportId}/handle")
    public Result handle(@PathVariable Long reportId, @RequestBody Map<String, Object> body) {
        User me = admin();
        Report r = reportMapper.selectById(reportId);
        if (r == null) {
            throw BizException.notFound("举报不存在");
        }
        boolean accepted = Boolean.parseBoolean(String.valueOf(body.get("accepted")));
        r.setStatus(accepted ? "ACCEPTED" : "REJECTED");
        r.setHandleAction(body.get("action") == null ? "NONE" : String.valueOf(body.get("action")));
        r.setHandleNote(body.get("note") == null ? null : String.valueOf(body.get("note")));
        r.setHandledAt(LocalDateTime.now());
        r.setHandlerId(me.getId());
        reportMapper.updateById(r);
        if (accepted && "ITEM".equals(r.getTargetType()) && r.getTargetId() != null) {
            Item it = itemMapper.selectById(r.getTargetId());
            if (it != null) {
                it.setStatus("BANNED");
                it.setViolationCount((it.getViolationCount() == null ? 0 : it.getViolationCount()) + 1);
                it.setRejectReason(r.getHandleNote());
                itemMapper.updateById(it);
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", r.getId());
        data.put("status", r.getStatus());
        data.put("handleAction", r.getHandleAction());
        return Result.ok(data);
    }

    @GetMapping("/admin/users")
    public Result users(@RequestParam(required = false) String keyword,
                        @RequestParam(defaultValue = "1") long page,
                        @RequestParam(defaultValue = "20") long size) {
        admin();
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            w.and(q -> q.like(User::getNickname, k).or().like(User::getStudentNo, k));
        }
        w.orderByDesc(User::getCreatedAt);
        Page<User> p = userMapper.selectPage(new Page<>(Math.max(page, 1), clamp(size)), w);
        List<Map<String, Object>> records = new ArrayList<>();
        for (User u : p.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getStudentNo());
            m.put("nickname", u.getNickname());
            m.put("phone", VoUtil.maskPhone(u.getPhone()));
            m.put("campus", u.getCampus());
            m.put("role", u.getRole());
            m.put("status", u.getStatus());
            m.put("creditScore", u.getCreditScore());
            m.put("createdAt", u.getCreatedAt());
            records.add(m);
        }
        return Result.ok(VoUtil.page(p.getTotal(), p.getPages(), p.getCurrent(), p.getSize(), records));
    }

    @PostMapping("/admin/users/{userId}/ban")
    public Result ban(@PathVariable Long userId, @RequestBody(required = false) Map<String, Object> body) {
        admin();
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw BizException.notFound("用户不存在");
        }
        u.setStatus("BANNED");
        userMapper.updateById(u);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", u.getId());
        data.put("status", u.getStatus());
        return Result.ok(data);
    }

    @PostMapping("/admin/users/{userId}/unban")
    public Result unban(@PathVariable Long userId, @RequestBody(required = false) Map<String, Object> body) {
        admin();
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw BizException.notFound("用户不存在");
        }
        u.setStatus("ACTIVE");
        userMapper.updateById(u);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", u.getId());
        data.put("status", u.getStatus());
        return Result.ok(data);
    }

    @GetMapping("/admin/categories")
    public Result categories() {
        admin();
        List<Category> list = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .orderByAsc(Category::getSort).orderByAsc(Category::getId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Category c : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("parentId", c.getParentId());
            m.put("level", c.getLevel());
            m.put("icon", c.getIconUrl());
            m.put("sort", c.getSort());
            m.put("status", c.getStatus());
            m.put("itemCount", c.getItemCount());
            out.add(m);
        }
        return Result.ok(out);
    }

    @PostMapping("/admin/categories")
    public Result createCategory(@RequestBody Map<String, Object> body) {
        admin();
        String name = body.get("name") == null ? null : String.valueOf(body.get("name")).trim();
        if (name == null || name.isEmpty()) {
            throw BizException.badRequest("分类名称不能为空");
        }
        Long parentId = body.get("parentId") == null ? 0L : Long.valueOf(String.valueOf(body.get("parentId")));
        Category c = new Category()
                .setName(name)
                .setParentId(parentId)
                .setLevel(parentId == 0L ? 1 : 2)
                .setIconUrl(body.get("icon") == null ? "" : String.valueOf(body.get("icon")))
                .setSort(body.get("sort") == null ? 0 : Integer.valueOf(String.valueOf(body.get("sort"))))
                .setStatus("ENABLED")
                .setItemCount(0)
                .setDeleted(false);
        categoryMapper.insert(c);
        return Result.ok(c);
    }

    @PutMapping("/admin/categories/{categoryId}")
    public Result updateCategory(@PathVariable Long categoryId, @RequestBody Map<String, Object> body) {
        admin();
        Category c = categoryMapper.selectById(categoryId);
        if (c == null) {
            throw BizException.notFound("分类不存在");
        }
        if (body.containsKey("name")) {
            c.setName(String.valueOf(body.get("name")));
        }
        if (body.containsKey("icon")) {
            c.setIconUrl(String.valueOf(body.get("icon")));
        }
        if (body.containsKey("sort")) {
            c.setSort(Integer.valueOf(String.valueOf(body.get("sort"))));
        }
        if (body.containsKey("status")) {
            c.setStatus(String.valueOf(body.get("status")));
        }
        categoryMapper.updateById(c);
        return Result.ok(c);
    }

    @DeleteMapping("/admin/categories/{categoryId}")
    public Result deleteCategory(@PathVariable Long categoryId) {
        admin();
        Category c = categoryMapper.selectById(categoryId);
        if (c == null) {
            throw BizException.notFound("分类不存在");
        }
        long used = itemMapper.selectCount(new LambdaQueryWrapper<Item>().eq(Item::getCategoryId, categoryId));
        if (used > 0) {
            throw BizException.conflict("该分类下仍有商品，不能删除");
        }
        c.setStatus("DISABLED");
        c.setDeleted(true);
        categoryMapper.updateById(c);
        return Result.ok();
    }

    @GetMapping("/admin/stats")
    public Result stats() {
        admin();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(null));
        data.put("onSaleCommodityCount", itemMapper.selectCount(
                new LambdaQueryWrapper<Item>().eq(Item::getStatus, "ON_SALE")));
        data.put("orderCount", orderMapper.selectCount(new LambdaQueryWrapper<TradeOrder>()));
        data.put("pendingReportCount", reportMapper.selectCount(
                new LambdaQueryWrapper<Report>().eq(Report::getStatus, "PENDING")));
        data.put("pendingAuditCount", itemMapper.selectCount(
                new LambdaQueryWrapper<Item>().eq(Item::getStatus, "PENDING_REVIEW")));
        return Result.ok(data);
    }

    private User admin() {
        User me = Auths.requireUser(userMapper);
        Auths.requireAdmin(me);
        return me;
    }

    private static long clamp(long size) {
        return Math.min(Math.max(size, 1), 50);
    }
}
