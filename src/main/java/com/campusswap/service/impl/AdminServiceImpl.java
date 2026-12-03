package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.dto.AuditItemDto;
import com.campusswap.dto.BanUserDto;
import com.campusswap.dto.HandleReportDto;
import com.campusswap.dto.UnbanUserDto;
import com.campusswap.utils.BaseContext;
import com.campusswap.utils.JwtUtil;
import com.campusswap.utils.Result;
import com.campusswap.utils.TransactionAfterCommitUtil;
import com.campusswap.vo.AdminReportVo;
import com.campusswap.vo.AdminUserVo;
import com.campusswap.vo.PendingItemVo;
import com.campusswap.vo.NotificationVo;
import com.campusswap.vo.ReportVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.Notification;
import com.campusswap.entity.Report;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IAdminLogService;
import com.campusswap.service.IAdminService;
import com.campusswap.service.INotificationService;
import com.campusswap.websocket.ChatSocketHandler;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static com.campusswap.utils.RedisConstants.COMMODITY_KEY;
import static com.campusswap.utils.RedisConstants.MY_COMMODITY_KEY;
import static com.campusswap.utils.RedisConstants.USER_KEY;
import static com.campusswap.utils.TransactionAfterCommitUtil.afterCommit;

/**
 * <p>
 * 管理模块 服务实现类
 * </p>
 */
@Slf4j
@Service
public class AdminServiceImpl implements IAdminService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ItemMapper itemMapper;

    @Autowired
    private ReportMapper reportMapper;

    @Autowired
    private IAdminLogService adminLogService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private ChatSocketHandler chatSocketHandler;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 校验当前登录用户是否为管理员
     */
    private Result checkAdmin() {
        Long userId = BaseContext.getUserId();
        String token = BaseContext.getToken();
        if (token == null || userId == null) {
            return Result.fail("请先登录");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        if (!"ADMIN".equals(user.getRole()) && !"SUPER_ADMIN".equals(user.getRole())) {
            return Result.fail("无权限访问");
        }
        return Result.ok(user);
    }

    /**
     * 待审核商品队列
     */
    @Override
    public Result getPendingItems(Integer page, Integer size) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        page = page == null ? 1 : page;
        size = size == null ? 10 : size;
        PageHelper.startPage(page, size);
        Page<Item> itemPage = (Page<Item>) itemMapper.selectList(new LambdaQueryWrapper<Item>()
                .eq(Item::getStatus, "PENDING_REVIEW")
                .eq(Item::getDeleted, false)
                .orderByAsc(Item::getCreatedAt));
        List<PendingItemVo> voList = itemPage.stream().map(item -> {
            PendingItemVo vo = new PendingItemVo();
            BeanUtils.copyProperties(item, vo);
            if (item.getCategoryId() != null) {
                vo.setCategoryName(itemMapper.getCategoryById(String.valueOf(item.getCategoryId())));
            }
            if (item.getSellerId() != null) {
                vo.setSellerNickname(itemMapper.getUserNameByUserId(item.getSellerId()));
            }
            return vo;
        }).toList();
        return Result.ok(voList, itemPage.getTotal());
    }

    /**
     * 审核商品
     */
    @Transactional
    @Override
    public Result auditItem(Long id, AuditItemDto dto) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        if (id == null) {
            return Result.fail("商品ID不能为空");
        }
        Item item = itemMapper.selectById(id);
        if (item == null) {
            return Result.fail("商品不存在");
        }
        if (!"PENDING_REVIEW".equals(item.getStatus())) {
            return Result.fail("商品状态异常");
        }
        String action = dto.getAction();
        if (!"APPROVE".equals(action) && !"REJECT".equals(action)) {
            return Result.fail("操作类型不合法");
        }
        if ("REJECT".equals(action)) {
            String reason = dto.getReason();
            if (reason == null || reason.trim().isEmpty()) {
                return Result.fail("驳回必须填写原因");
            }
            item.setStatus("REJECTED");
            item.setRejectReason(reason);
        } else {
            item.setStatus("ON_SALE");
            LocalDateTime now = LocalDateTime.now();
            item.setPublishedAt(now);
            // 上架后 60 天过期，过期由过期任务下架
            item.setExpireAt(now.plusDays(60));
        }
        itemMapper.updateById(item);

        Long sellerId = item.getSellerId();
        String itemTitle = item.getTitle() == null ? "商品" : item.getTitle();
        String rejectReason = item.getRejectReason();
        afterCommit(() -> {
            // 审核通过/驳回都只失效缓存，由详情接口回源补齐图片、卖家、分类等字段，
            // 避免把未填充的 Item 写入缓存导致详情页缺图。
            evictItemCaches(id, sellerId);
            if (sellerId != null) {
                // 审核结果通知：事务提交后落库并定向推送给卖家
                boolean approved = "APPROVE".equals(action);
                notifyUser(sellerId, "ITEM_AUDITED",
                        approved ? "商品审核通过" : "商品审核未通过",
                        approved
                                ? "你发布的「" + itemTitle + "」已通过审核并上架。"
                                : "你发布的「" + itemTitle + "」未通过审核，原因：" + rejectReason,
                        id);
            }
        });

        adminLogService.record("AUDIT_ITEM", "ITEM", id, action + (item.getRejectReason() == null ? "" : ":" + item.getRejectReason()));
        return Result.ok();
    }

    /**
     * 举报处理队列
     */
    @Override
    public Result getReports(String status, Integer page, Integer size) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        page = page == null ? 1 : page;
        size = size == null ? 10 : size;
        String targetStatus = (status == null || status.isEmpty()) ? "PENDING" : status;
        PageHelper.startPage(page, size);
        Page<Report> reportPage = (Page<Report>) reportMapper.selectList(new LambdaQueryWrapper<Report>()
                .eq(Report::getStatus, targetStatus)
                .eq(Report::getDeleted, false)
                .orderByAsc(Report::getCreatedAt));
        List<Long> reportIds = reportPage.stream().map(Report::getId).toList();
        List<ReportVo> reportVoList = reportIds.isEmpty()
                ? new ArrayList<>()
                : reportMapper.getAdminReportVoList(reportIds);
        List<AdminReportVo> voList = reportVoList.stream().map(rv -> {
            AdminReportVo vo = new AdminReportVo();
            BeanUtils.copyProperties(rv, vo);
            // evidence_urls 在库中是 JSON 字符串，转成数组返回
            if (rv.getEvidenceUrls() != null && !rv.getEvidenceUrls().isEmpty()) {
                try {
                    List<String> urls = JSONUtil.toList(rv.getEvidenceUrls(), String.class);
                    vo.setEvidenceUrls(urls);
                } catch (Exception e) {
                    vo.setEvidenceUrls(new ArrayList<>());
                }
            }
            return vo;
        }).toList();
        return Result.ok(voList, reportPage.getTotal());
    }

    /**
     * 处理举报
     */
    @Transactional
    @Override
    public Result handleReport(Long id, HandleReportDto dto) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        if (id == null) {
            return Result.fail("举报ID不能为空");
        }
        Report report = reportMapper.selectById(id);
        if (report == null) {
            return Result.fail("举报不存在");
        }
        if (!"PENDING".equals(report.getStatus())) {
            return Result.fail("举报已处理");
        }
        String status = dto.getStatus();
        if (!"ACCEPTED".equals(status) && !"REJECTED".equals(status)) {
            return Result.fail("处理结果不合法");
        }
        String handleAction = dto.getHandleAction();
        if ("ACCEPTED".equals(status) && (handleAction == null || handleAction.isEmpty())) {
            return Result.fail("受理时必须选择处置动作");
        }
        // 处置联动
        if ("ACCEPTED".equals(status)) {
            Long targetId = report.getTargetId();
            switch (handleAction) {
                case "TAKE_DOWN" -> {
                    if ("ITEM".equals(report.getTargetType()) && targetId != null) {
                        Item item = itemMapper.selectById(targetId);
                        if (item != null && !"DELETED".equals(item.getStatus())) {
                            item.setStatus("OFF_SHELF");
                            itemMapper.updateById(item);
                            Long sellerId = item.getSellerId();
                            // 下架后同步失效商品详情与卖家商品列表缓存
                            afterCommit(() -> evictItemCaches(targetId, sellerId));
                        }
                    }
                }
                case "BAN" -> {
                    if ("USER".equals(report.getTargetType()) && targetId != null) {
                        User target = userMapper.selectById(targetId);
                        if (target != null && !"ADMIN".equals(target.getRole()) && !"SUPER_ADMIN".equals(target.getRole())) {
                            target.setStatus("BANNED");
                            userMapper.updateById(target);
                            // 与 /admin/users/{id}/ban 保持一致：撤销 token、清缓存、断开 WebSocket
                            afterCommit(() -> forceLogout(target));
                        }
                    }
                }
                default -> {
                    // NONE / WARN / MUTE 无额外联动
                }
            }
        }
        report.setStatus(status);
        report.setHandleAction(handleAction);
        report.setHandleNote(dto.getHandleNote());
        report.setHandlerId(BaseContext.getUserId());
        report.setHandledAt(LocalDateTime.now());
        reportMapper.updateById(report);
        adminLogService.record("HANDLE_REPORT", "REPORT", id, status + (handleAction == null ? "" : ":" + handleAction));

        // 举报处理结果通知举报人：事务提交后落库并定向推送
        Long reporterId = report.getReporterId();
        if (reporterId != null) {
            String resultText = "ACCEPTED".equals(status) ? "已受理" : "已驳回";
            String note = dto.getHandleNote();
            String content = "你提交的举报（编号 " + id + "）处理结果：" + resultText
                    + (note == null || note.trim().isEmpty() ? "。" : "，" + note);
            afterCommit(() -> notifyUser(reporterId, "REPORT_RESULT", "举报处理结果", content, id));
        }
        return Result.ok();
    }

    /**
     * 用户列表
     */
    @Override
    public Result getUsers(String keyword, String status, Integer page, Integer size) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        page = page == null ? 1 : page;
        size = size == null ? 10 : size;
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(User::getNickname, kw).or().like(User::getStudentNo, kw));
        }
        if (status != null && !status.isEmpty()) {
            wrapper.eq(User::getStatus, status);
        }
        wrapper.eq(User::getDeleted, false).orderByDesc(User::getCreatedAt);
        PageHelper.startPage(page, size);
        Page<User> userPage = (Page<User>) userMapper.selectList(wrapper);
        List<AdminUserVo> voList = userPage.stream().map(user -> {
            AdminUserVo vo = new AdminUserVo();
            BeanUtils.copyProperties(user, vo);
            return vo;
        }).toList();
        return Result.ok(voList, userPage.getTotal());
    }

    /**
     * 封禁用户
     */
    @Transactional
    @Override
    public Result banUser(Long id, BanUserDto dto) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        if (id == null) {
            return Result.fail("用户ID不能为空");
        }
        User target = userMapper.selectById(id);
        if (target == null) {
            return Result.fail("用户不存在");
        }
        if ("ADMIN".equals(target.getRole()) || "SUPER_ADMIN".equals(target.getRole())) {
            return Result.fail("不能封禁管理员");
        }
        if (dto.getReason() == null || dto.getReason().trim().isEmpty()) {
            return Result.fail("封禁原因不能为空");
        }
        target.setStatus("BANNED");
        userMapper.updateById(target);
        adminLogService.record("BAN_USER", "USER", id, dto.getReason() + (dto.getDurationDays() == null ? "" : ";天数:" + dto.getDurationDays()));
        // 封禁生效后即时踢下线：撤销全部 JWT 白名单（旧 token 下次请求即 401）、
        // 清掉仍存着 ACTIVE 的用户缓存、断开在线 WebSocket。事务提交后才执行，避免回滚却已踢人。
        afterCommit(() -> forceLogout(target));
        return Result.ok();
    }

    /**
     * 封禁生效：撤销全部 JWT 白名单、清理用户缓存、断开在线 WebSocket。
     * 必须在事务提交后调用，避免回滚却已踢人。
     */
    private void forceLogout(User target) {
        Long id = target.getId();
        jwtUtil.revokeUser(id);
        stringRedisTemplate.delete(USER_KEY + id);
        if (target.getNickname() != null) {
            stringRedisTemplate.delete(USER_KEY + "nick:" + target.getNickname());
        }
        if (target.getStudentNo() != null) {
            stringRedisTemplate.delete(USER_KEY + "no:" + target.getStudentNo());
        }
        chatSocketHandler.closeForUser(id);
    }

    /**
     * 失效商品详情缓存与卖家“我的商品”列表缓存。
     */
    private void evictItemCaches(Long itemId, Long sellerId) {
        stringRedisTemplate.delete(COMMODITY_KEY + itemId);
        if (sellerId == null) {
            return;
        }
        HashSet<String> myCommodityKeys = new HashSet<>();
        try (Cursor<String> cursor = stringRedisTemplate.scan(ScanOptions.scanOptions()
                .match(MY_COMMODITY_KEY + sellerId + ":*")
                .build())) {
            cursor.forEachRemaining(myCommodityKeys::add);
        }
        if (!myCommodityKeys.isEmpty()) {
            stringRedisTemplate.delete(myCommodityKeys);
        }
    }

    /**
     * 解封用户
     */
    @Transactional
    @Override
    public Result unbanUser(Long id, UnbanUserDto dto) {
        Result auth = checkAdmin();
        if (!auth.getSuccess()) {
            return auth;
        }
        if (id == null) {
            return Result.fail("用户ID不能为空");
        }
        User target = userMapper.selectById(id);
        if (target == null) {
            return Result.fail("用户不存在");
        }
        if (!"BANNED".equals(target.getStatus())) {
            return Result.fail("用户当前未被封禁");
        }
        target.setStatus("ACTIVE");
        userMapper.updateById(target);
        adminLogService.record("UNBAN_USER", "USER", id, dto.getReason());
        return Result.ok();
    }

    /**
     * 站内通知落库 + 定向 WebSocket 推送（在事务提交后调用）。
     * 通知失败只记日志，不影响审核 / 举报处理的主流程。
     */
    private void notifyUser(Long userId, String type, String title, String content, Long refId) {
        if (userId == null) {
            return;
        }
        try {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setContent(content);
            notification.setReadFlag(false);
            notification.setRefId(refId);
            notification.setCreatedAt(LocalDateTime.now());
            notification.setUpdatedAt(LocalDateTime.now());
            notificationService.save(notification);

            NotificationVo vo = new NotificationVo();
            BeanUtils.copyProperties(notification, vo);
            Map<String, Object> frame = new HashMap<>();
            frame.put("type", "NOTIFICATION");
            frame.put("data", vo);
            chatSocketHandler.sendToUser(userId, JSONUtil.toJsonStr(frame));
        } catch (Exception e) {
            log.warn("站内通知写入或推送失败, userId={}, type={}, refId={}", userId, type, refId, e);
        }
    }
}