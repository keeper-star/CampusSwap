package com.campusswap.service.impl;

import cn.hutool.json.JSONUtil;
import com.campusswap.DTO.AuditItemDto;
import com.campusswap.DTO.BanUserDto;
import com.campusswap.DTO.HandleReportDto;
import com.campusswap.DTO.UnbanUserDto;
import com.campusswap.Utils.BaseContext;
import com.campusswap.Utils.Result;
import com.campusswap.Utils.TransactionAfterCommitUtil;
import com.campusswap.VO.AdminReportVo;
import com.campusswap.VO.AdminUserVo;
import com.campusswap.VO.PendingItemVo;
import com.campusswap.VO.ReportVo;
import com.campusswap.entity.Item;
import com.campusswap.entity.Report;
import com.campusswap.entity.User;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.ReportMapper;
import com.campusswap.mapper.UserMapper;
import com.campusswap.service.IAdminLogService;
import com.campusswap.service.IAdminService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static com.campusswap.Utils.RedisConstants.COMMODITY_KEY;
import static com.campusswap.Utils.RedisConstants.COMMODITY_TIME;
import static com.campusswap.Utils.RedisConstants.MY_COMMODITY_KEY;
import static com.campusswap.Utils.TransactionAfterCommitUtil.afterCommit;

/**
 * <p>
 * 管理模块 服务实现类
 * </p>
 */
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
            item.setPublishedAt(LocalDateTime.now());
        }
        itemMapper.updateById(item);

        Long sellerId = item.getSellerId();
        afterCommit(() -> {
            if ("APPROVE".equals(action)) {
                // 审核通过上架：写入商品缓存，让详情接口可立即命中
                stringRedisTemplate.opsForValue().set(COMMODITY_KEY + id, JSONUtil.toJsonStr(item), COMMODITY_TIME, TimeUnit.MINUTES);
            } else {
                // 驳回：删除可能存在的商品缓存
                stringRedisTemplate.delete(COMMODITY_KEY + id);
            }
            // 清理卖家"我的商品"缓存，让状态变化即时可见
            if (sellerId != null) {
                HashSet<String> myCommodityKeys = new HashSet<>();
                stringRedisTemplate.scan(ScanOptions.scanOptions()
                        .match(MY_COMMODITY_KEY + sellerId + ":*")
                        .build()
                ).forEachRemaining(myCommodityKeys::add);
                if (!myCommodityKeys.isEmpty()) {
                    stringRedisTemplate.delete(myCommodityKeys);
                }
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
                        }
                    }
                }
                case "BAN" -> {
                    if ("USER".equals(report.getTargetType()) && targetId != null) {
                        User target = userMapper.selectById(targetId);
                        if (target != null && !"ADMIN".equals(target.getRole()) && !"SUPER_ADMIN".equals(target.getRole())) {
                            target.setStatus("BANNED");
                            userMapper.updateById(target);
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
        return Result.ok();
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
}
