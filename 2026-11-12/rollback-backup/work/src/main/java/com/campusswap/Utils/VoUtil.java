package com.campusswap.Utils;

import com.campusswap.entity.Conversation;
import com.campusswap.entity.Item;
import com.campusswap.entity.ItemImage;
import com.campusswap.entity.Message;
import com.campusswap.entity.Review;
import com.campusswap.entity.TradeOrder;
import com.campusswap.entity.User;
import com.campusswap.mapper.CategoryMapper;
import com.campusswap.mapper.ItemImageMapper;
import com.campusswap.mapper.ItemMapper;
import com.campusswap.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 实体 -> openapi.json 中 VO 结构的转换。
 */
@Component
public class VoUtil {

    @Resource
    private UserMapper userMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private ItemImageMapper itemImageMapper;

    @Resource
    private ItemMapper itemMapper;

    public static Map<String, Object> page(long total, long pages, long current, long size, Object records) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", total);
        m.put("pages", pages);
        m.put("current", current);
        m.put("size", size);
        m.put("records", records);
        return m;
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public Map<String, Object> userVO(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getStudentNo());
        m.put("nickname", u.getNickname());
        m.put("avatar", u.getAvatarUrl());
        m.put("phone", maskPhone(u.getPhone()));
        m.put("campus", u.getCampus());
        m.put("bio", u.getBio());
        m.put("creditScore", u.getCreditScore());
        m.put("createdAt", u.getCreatedAt());
        return m;
    }

    public Map<String, Object> profileVO(User u, long onSaleCount, long soldCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("nickname", u.getNickname());
        m.put("avatar", u.getAvatarUrl());
        m.put("campus", u.getCampus());
        m.put("bio", u.getBio());
        m.put("creditScore", u.getCreditScore());
        m.put("onSaleCount", onSaleCount);
        m.put("soldCount", soldCount);
        m.put("registeredAt", u.getCreatedAt());
        return m;
    }

    public List<String> itemImages(Long itemId) {
        List<ItemImage> imgs = itemImageMapper.selectList(new LambdaQueryWrapper<ItemImage>()
                .eq(ItemImage::getItemId, itemId).orderByAsc(ItemImage::getSort));
        List<String> urls = new ArrayList<>();
        for (ItemImage i : imgs) {
            urls.add(i.getUrl());
        }
        return urls;
    }

    public Map<String, Object> commodityVO(Item it, boolean favorited) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", it.getId());
        m.put("title", it.getTitle());
        m.put("description", it.getDescription());
        m.put("price", it.getPrice());
        m.put("originalPrice", it.getOriginalPrice());
        m.put("cover", it.getCoverUrl());
        List<String> images = itemImages(it.getId());
        m.put("images", images.isEmpty() && it.getCoverUrl() != null && !it.getCoverUrl().isBlank()
                ? List.of(it.getCoverUrl()) : images);
        m.put("categoryId", it.getCategoryId());
        var cat = it.getCategoryId() == null ? null : categoryMapper.selectById(it.getCategoryId());
        m.put("categoryName", cat == null ? null : cat.getName());
        m.put("condition", it.getCondition());
        m.put("tradeType", it.getTradeMode());
        m.put("campus", it.getCampus());
        m.put("tradePlace", it.getLocation());
        m.put("status", it.getStatus());
        m.put("favoriteCount", it.getFavoriteCount() == null ? 0 : it.getFavoriteCount());
        m.put("viewCount", it.getViewCount() == null ? 0 : it.getViewCount());
        m.put("sellerId", it.getSellerId());
        User seller = it.getSellerId() == null ? null : userMapper.selectById(it.getSellerId());
        m.put("sellerNickname", seller == null ? null : seller.getNickname());
        m.put("sellerAvatar", seller == null ? null : seller.getAvatarUrl());
        m.put("favorited", favorited);
        m.put("createdAt", it.getCreatedAt());
        m.put("updatedAt", it.getUpdatedAt());
        return m;
    }

    /** 数据库 8 状态机 -> 对外 4 状态（openapi：PENDING_PAYMENT/PAID/COMPLETED/CANCELLED）。 */
    public static String orderStatusOut(String dbStatus) {
        if (dbStatus == null) {
            return null;
        }
        switch (dbStatus) {
            case "PENDING_SELLER":
                return "PENDING_PAYMENT";
            case "AGREED":
            case "DELIVERED":
            case "DISPUTED":
                return "PAID";
            case "COMPLETED":
                return "COMPLETED";
            default:
                return "CANCELLED";
        }
    }

    public Map<String, Object> orderVO(TradeOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNo", o.getOrderNo());
        m.put("commodityId", o.getItemId());
        m.put("commodityTitle", o.getItemTitle());
        m.put("commodityCover", o.getItemCover());
        m.put("price", o.getPrice());
        m.put("status", orderStatusOut(o.getStatus()));
        m.put("buyerId", o.getBuyerId());
        User buyer = o.getBuyerId() == null ? null : userMapper.selectById(o.getBuyerId());
        m.put("buyerNickname", buyer == null ? null : buyer.getNickname());
        m.put("sellerId", o.getSellerId());
        User seller = o.getSellerId() == null ? null : userMapper.selectById(o.getSellerId());
        m.put("sellerNickname", seller == null ? null : seller.getNickname());
        m.put("tradePlace", o.getAgreePlace());
        m.put("remark", o.getBuyerMessage());
        m.put("cancelReason", o.getCancelReason());
        LocalDateTime expireAt = null;
        if ("PENDING_SELLER".equals(o.getStatus()) && o.getCreatedAt() != null) {
            expireAt = o.getCreatedAt().plusMinutes(30);
        }
        m.put("expireAt", expireAt);
        m.put("paidAt", ("AGREED".equals(o.getStatus()) || "DELIVERED".equals(o.getStatus())
                || "COMPLETED".equals(o.getStatus())) ? o.getUpdatedAt() : null);
        m.put("completedAt", o.getCompletedAt());
        m.put("createdAt", o.getCreatedAt());
        return m;
    }

    public Map<String, Object> conversationVO(Conversation c, Long meId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("commodityId", c.getItemId());
        Item item = c.getItemId() == null ? null : itemMapper.selectById(c.getItemId());
        m.put("commodityTitle", item == null ? null : item.getTitle());
        m.put("commodityCover", item == null ? null : item.getCoverUrl());
        m.put("buyerId", c.getBuyerId());
        m.put("sellerId", c.getSellerId());
        m.put("lastMessageAt", c.getLastMessageAt());
        m.put("lastMessagePreview", c.getLastMessagePreview());
        boolean isBuyer = meId != null && meId.equals(c.getBuyerId());
        m.put("unreadCount", isBuyer
                ? (c.getBuyerUnread() == null ? 0 : c.getBuyerUnread())
                : (c.getSellerUnread() == null ? 0 : c.getSellerUnread()));
        m.put("status", c.getStatus());
        m.put("createdAt", c.getCreatedAt());
        User buyer = c.getBuyerId() == null ? null : userMapper.selectById(c.getBuyerId());
        User seller = c.getSellerId() == null ? null : userMapper.selectById(c.getSellerId());
        m.put("buyerNickname", buyer == null ? null : buyer.getNickname());
        m.put("buyerAvatar", buyer == null ? null : buyer.getAvatarUrl());
        m.put("sellerNickname", seller == null ? null : seller.getNickname());
        m.put("sellerAvatar", seller == null ? null : seller.getAvatarUrl());
        return m;
    }

    public Map<String, Object> messageVO(Message msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("conversationId", msg.getConversationId());
        m.put("senderId", msg.getSenderId());
        User sender = msg.getSenderId() == null ? null : userMapper.selectById(msg.getSenderId());
        m.put("senderNickname", sender == null ? null : sender.getNickname());
        m.put("type", msg.getType());
        m.put("content", msg.getContent());
        m.put("status", msg.getStatus());
        m.put("createdAt", msg.getCreatedAt());
        return m;
    }

    public Map<String, Object> reviewVO(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("orderId", r.getOrderId());
        m.put("commodityId", r.getItemId());
        m.put("reviewerId", r.getReviewerId());
        User reviewer = r.getReviewerId() == null ? null : userMapper.selectById(r.getReviewerId());
        boolean anonymous = Boolean.TRUE.equals(r.getAnonymous());
        m.put("reviewerNickname", anonymous ? "匿名用户" : (reviewer == null ? null : reviewer.getNickname()));
        m.put("reviewerAvatar", anonymous ? null : (reviewer == null ? null : reviewer.getAvatarUrl()));
        m.put("revieweeId", r.getRevieweeId());
        m.put("role", r.getRole());
        m.put("rating", r.getRating());
        m.put("tags", r.getTags() == null || r.getTags().isBlank()
                ? List.of() : Arrays.asList(r.getTags().split(",")));
        m.put("content", r.getContent());
        m.put("anonymous", anonymous);
        m.put("status", r.getStatus());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }
}
