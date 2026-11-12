#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成 CampusSwap OpenAPI 3.0 单文件文档（可导入 Apifox）。"""
import json
import os

BASE_DIR = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_FILE = os.path.join(BASE_DIR, "outputs", "openapi.json")


def ref(name):
    return {"$ref": f"#/components/schemas/{name}"}


def pref(name, desc=None, example=None):
    d = {"allOf": [{"$ref": f"#/components/schemas/{name}"}]}
    if desc:
        d["description"] = desc
    if example is not None:
        d["example"] = example
    return d


def f(typ, desc, example=None, **kw):
    d = {"type": typ, "description": desc}
    if example is not None:
        d["example"] = example
    d.update(kw)
    return d


def arrf(item, desc, example=None):
    d = {"type": "array", "description": desc, "items": item}
    if example is not None:
        d["example"] = example
    return d


def json_body(name, desc="请求体", required=True):
    return {
        "required": required,
        "description": desc,
        "content": {"application/json": {"schema": ref(name)}},
    }


def qp(name, desc, schema, required=False):
    return {"name": name, "in": "query", "description": desc, "required": required, "schema": schema}


def pp(name, desc, example):
    return {
        "name": name,
        "in": "path",
        "required": True,
        "description": desc,
        "schema": {"type": "string", "example": example},
    }


def page_q(size=20):
    return [
        qp("page", "页码，从 1 开始", f("integer", "页码", 1, minimum=1)),
        qp("size", f"每页条数，默认 {size}，最大 50", f("integer", "每页条数", size, minimum=1, maximum=50)),
    ]


def resp_ok(data_schema, desc="成功", status=200):
    return (
        str(status),
        {
            "description": desc,
            "content": {
                "application/json": {
                    "schema": {
                        "allOf": [
                            ref("ApiResponse"),
                            {"type": "object", "properties": {"data": data_schema}},
                        ]
                    }
                }
            },
        },
    )


def resp_err(*names):
    return [(n, {"$ref": f"#/components/responses/{n}"}) for n in names]


def no_data():
    return {"nullable": True, "description": "无业务数据，固定为 null", "example": None}


def op(tag, summary, desc, operation_id, responses, params=None, body=None, security=None):
    d = {
        "tags": [tag],
        "summary": summary,
        "description": desc,
        "operationId": operation_id,
        "responses": responses,
    }
    if params:
        d["parameters"] = params
    if body:
        d["requestBody"] = body
    if security is not None:
        d["security"] = security
    return d


# ---------------------------------------------------------------- schemas
S = {}

S["ApiResponse"] = {
    "type": "object",
    "description": "统一响应结构",
    "required": ["code", "message"],
    "properties": {
        "code": f(
            "integer",
            "业务状态码：0 成功；40001 参数校验失败；40101 未登录或 Token 失效；40301 无权限；40401 资源不存在；40901 状态冲突/重复操作",
            0,
            format="int32",
        ),
        "message": f("string", "提示信息", "OK"),
        "data": {
            "description": "业务数据，可能为对象、数组或 null",
            "nullable": True,
            "example": None,
        },
    },
}

S["Condition"] = {
    "type": "string",
    "description": "商品成色：BRAND_NEW 全新、LIKE_NEW 几乎全新、GOOD 成色良好、FAIR 有使用痕迹",
    "enum": ["BRAND_NEW", "LIKE_NEW", "GOOD", "FAIR"],
    "example": "LIKE_NEW",
}

S["TradeType"] = {
    "type": "string",
    "description": "交易方式：MEETUP 面交、DELIVERY 校内送达",
    "enum": ["MEETUP", "DELIVERY"],
    "example": "MEETUP",
}

S["CommodityStatus"] = {
    "type": "string",
    "description": "商品状态。公开列表通常只返回 ON_SALE/OFF_SHELF/SOLD；我的商品与管理端还可能返回 PENDING_REVIEW 待审核、RESERVED 已预订、REJECTED 审核驳回、EXPIRED 已过期、BANNED 违规下架、DELETED 已删除",
    "enum": [
        "ON_SALE",
        "OFF_SHELF",
        "SOLD",
        "PENDING_REVIEW",
        "RESERVED",
        "REJECTED",
        "EXPIRED",
        "BANNED",
        "DELETED",
    ],
    "example": "ON_SALE",
}

S["OrderStatus"] = {
    "type": "string",
    "description": "订单状态（Apifox 契约枚举）：PENDING_PAYMENT 待支付/待卖家确认、PAID 已支付/待交付、COMPLETED 已完成、CANCELLED 已取消",
    "enum": ["PENDING_PAYMENT", "PAID", "COMPLETED", "CANCELLED"],
    "example": "PENDING_PAYMENT",
}

S["UserStatus"] = {
    "type": "string",
    "description": "用户状态：ACTIVE 正常、LIMITED 受限、MUTED 禁言、BANNED 封禁、DELETED 已注销",
    "enum": ["ACTIVE", "LIMITED", "MUTED", "BANNED", "DELETED"],
    "example": "ACTIVE",
}

S["UserRole"] = {
    "type": "string",
    "description": "用户角色：STUDENT 学生、ADMIN 管理员、SUPER_ADMIN 超级管理员",
    "enum": ["STUDENT", "ADMIN", "SUPER_ADMIN"],
    "example": "STUDENT",
}

S["ConversationStatus"] = {
    "type": "string",
    "description": "会话状态：ACTIVE 可发送消息、CLOSED 只读",
    "enum": ["ACTIVE", "CLOSED"],
    "example": "ACTIVE",
}

S["MessageType"] = {
    "type": "string",
    "description": "消息类型：TEXT 文本、IMAGE 图片、SYSTEM 系统消息",
    "enum": ["TEXT", "IMAGE", "SYSTEM"],
    "example": "TEXT",
}

S["MessageStatus"] = {
    "type": "string",
    "description": "消息状态：NORMAL 正常、BLOCKED 已被管理员屏蔽",
    "enum": ["NORMAL", "BLOCKED"],
    "example": "NORMAL",
}

S["ReviewRole"] = {
    "type": "string",
    "description": "评价方向：BUYER_TO_SELLER 买家评卖家、SELLER_TO_BUYER 卖家评买家",
    "enum": ["BUYER_TO_SELLER", "SELLER_TO_BUYER"],
    "example": "BUYER_TO_SELLER",
}

S["ReviewStatus"] = {
    "type": "string",
    "description": "评价状态：VISIBLE 正常展示、HIDDEN 已被管理员隐藏",
    "enum": ["VISIBLE", "HIDDEN"],
    "example": "VISIBLE",
}

S["ReportTargetType"] = {
    "type": "string",
    "description": "举报目标类型：ITEM 商品、USER 用户、MESSAGE 消息",
    "enum": ["ITEM", "USER", "MESSAGE"],
    "example": "ITEM",
}

S["ReportReasonType"] = {
    "type": "string",
    "description": "举报原因：PROHIBITED 违禁物品、FAKE_DESCRIPTION 虚假描述、PRICE_FRAUD 价格欺诈、ABUSIVE 辱骂骚扰、AD_SPAM 广告导流、PRIVACY 侵犯隐私、OTHER 其他",
    "enum": [
        "PROHIBITED",
        "FAKE_DESCRIPTION",
        "PRICE_FRAUD",
        "ABUSIVE",
        "AD_SPAM",
        "PRIVACY",
        "OTHER",
    ],
    "example": "FAKE_DESCRIPTION",
}

S["ReportStatus"] = {
    "type": "string",
    "description": "举报处理状态：PENDING 待处理、ACCEPTED 举报成立、REJECTED 举报不成立",
    "enum": ["PENDING", "ACCEPTED", "REJECTED"],
    "example": "PENDING",
}

S["HandleAction"] = {
    "type": "string",
    "description": "举报处置动作：NONE 无、WARN 警告、TAKE_DOWN 下架、MUTE 禁言、BAN 封禁",
    "enum": ["NONE", "WARN", "TAKE_DOWN", "MUTE", "BAN"],
    "example": "TAKE_DOWN",
}

S["CategoryStatus"] = {
    "type": "string",
    "description": "分类状态：ENABLED 启用、DISABLED 停用",
    "enum": ["ENABLED", "DISABLED"],
    "example": "ENABLED",
}

S["RegisterRequest"] = {
    "type": "object",
    "description": "注册请求",
    "required": ["username", "nickname", "phone", "password"],
    "properties": {
        "username": f("string", "学号/用户名，全局唯一，4~20 位", "2023010101", minLength=4, maxLength=20),
        "nickname": f("string", "昵称，2~20 位，需通过敏感词校验", "小明", minLength=2, maxLength=20),
        "phone": f("string", "手机号，全局唯一，11 位", "13800138000", pattern="^1[3-9]\\d{9}$"),
        "password": f("string", "登录密码，8~32 位，需包含字母与数字", "Passw0rd!", minLength=8, maxLength=32),
        "campus": f("string", "校区，可选", "主校区", maxLength=50),
    },
}

S["LoginRequest"] = {
    "type": "object",
    "description": "登录请求",
    "required": ["account", "password"],
    "properties": {
        "account": f("string", "用户名或手机号", "2023010101"),
        "password": f("string", "登录密码", "Passw0rd!"),
    },
}

S["AuthResult"] = {
    "type": "object",
    "description": "登录/注册成功返回的鉴权结果",
    "required": ["accessToken", "tokenType", "expiresIn", "user"],
    "properties": {
        "accessToken": f("string", "JWT 访问令牌，放在 Authorization: Bearer <token> 中", "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMDAwMSJ9.abc123"),
        "tokenType": f("string", "令牌类型，固定为 Bearer", "Bearer"),
        "expiresIn": f("integer", "有效期（秒），默认 7 天", 604800),
        "user": pref("UserVO", "当前登录用户信息"),
    },
}

S["UserVO"] = {
    "type": "object",
    "description": "用户信息（本人视角）",
    "properties": {
        "id": f("string", "用户 ID", "10001"),
        "username": f("string", "学号/用户名", "2023010101"),
        "nickname": f("string", "昵称", "小明"),
        "avatar": f("string", "头像 URL", "https://cdn.example.com/avatar/10001.png"),
        "phone": f("string", "手机号，仅本人可见且脱敏", "138****8000"),
        "campus": f("string", "校区", "主校区"),
        "bio": f("string", "个人简介", "数码爱好者，交易爽快"),
        "creditScore": f("integer", "信用分，初始 100", 100),
        "createdAt": f("string", "注册时间", "2026-09-01T09:00:00+08:00", format="date-time"),
    },
}

S["UserProfileVO"] = {
    "type": "object",
    "description": "他人公开主页信息",
    "properties": {
        "id": f("string", "用户 ID", "10001"),
        "nickname": f("string", "昵称", "小明"),
        "avatar": f("string", "头像 URL", "https://cdn.example.com/avatar/10001.png"),
        "campus": f("string", "校区", "主校区"),
        "bio": f("string", "个人简介", "数码爱好者，交易爽快"),
        "creditScore": f("integer", "信用分", 100),
        "onSaleCount": f("integer", "在售商品数", 6),
        "soldCount": f("integer", "累计卖出数", 12),
        "registeredAt": f("string", "注册时间", "2026-09-01T09:00:00+08:00", format="date-time"),
    },
}

S["UpdateProfileRequest"] = {
    "type": "object",
    "description": "修改个人资料请求，字段均可选，传什么改什么",
    "properties": {
        "nickname": f("string", "昵称，2~20 位", "小明", minLength=2, maxLength=20),
        "avatar": f("string", "头像 URL", "https://cdn.example.com/avatar/10001.png", maxLength=200),
        "bio": f("string", "个人简介", "数码爱好者，交易爽快", maxLength=200),
        "campus": f("string", "校区", "主校区", maxLength=50),
    },
}

S["AdminUserVO"] = {
    "allOf": [
        ref("UserVO"),
        {
            "type": "object",
            "description": "管理端用户信息，在 UserVO 基础上补充状态与统计字段",
            "properties": {
                "status": pref("UserStatus", "账号状态"),
                "role": pref("UserRole", "账号角色"),
                "identityVerified": f("boolean", "是否通过学籍校验", True),
                "ratingAvg": f("number", "平均星级", 4.8, format="double"),
                "ratingCount": f("integer", "评价数", 25),
                "soldCount": f("integer", "累计卖出数", 12),
                "lastLoginAt": f("string", "最后登录时间", "2026-11-11T09:20:00+08:00", format="date-time"),
                "createdAt": f("string", "注册时间", "2026-09-01T09:00:00+08:00", format="date-time"),
            },
        },
    ]
}

S["Category"] = {
    "type": "object",
    "description": "商品分类",
    "properties": {
        "id": f("string", "分类 ID", "101"),
        "name": f("string", "分类名称", "手机"),
        "parentId": f("string", "父分类 ID，顶级为 0", "1"),
        "level": f("integer", "层级，1 或 2", 2),
        "icon": f("string", "图标地址或 emoji", "📱"),
        "sort": f("integer", "排序值，升序展示", 10),
        "itemCount": f("integer", "在售商品数", 36),
    },
}

S["CategoryCreateRequest"] = {
    "type": "object",
    "description": "新增分类请求",
    "required": ["name"],
    "properties": {
        "name": f("string", "分类名称", "相机"),
        "parentId": f("string", "父分类 ID，顶级传 0", "1"),
        "icon": f("string", "图标地址或 emoji", "📷"),
        "sort": f("integer", "排序值，越小越靠前", 10),
    },
}

S["CategoryUpdateRequest"] = {
    "type": "object",
    "description": "修改分类请求，字段均可选",
    "properties": {
        "name": f("string", "分类名称", "相机/摄影"),
        "icon": f("string", "图标地址或 emoji", "📷"),
        "sort": f("integer", "排序值", 10),
        "status": pref("CategoryStatus", "分类状态"),
    },
}

S["CommodityCreateRequest"] = {
    "type": "object",
    "description": "发布商品请求。图片需先调用 /files/images 上传拿到 URL",
    "required": ["title", "description", "price", "categoryId", "condition", "tradeType", "images"],
    "properties": {
        "title": f("string", "商品标题，4~40 字", "九成新 iPad Air 5", minLength=4, maxLength=40),
        "description": f("string", "商品描述，10~500 字", "2024 年购入，日常看网课用，无磕碰，配原装充电器。", minLength=10, maxLength=500),
        "price": f("number", "售价（元）", 2899.0, format="double", minimum=0.01, maximum=999999.99),
        "originalPrice": f("number", "原价（元），可选", 4399.0, format="double", minimum=0),
        "categoryId": f("string", "分类 ID", "103"),
        "condition": pref("Condition", "成色"),
        "tradeType": pref("TradeType", "交易方式"),
        "campus": f("string", "校区", "主校区", maxLength=50),
        "tradePlace": f("string", "期望交付地点", "图书馆一楼大厅", maxLength=100),
        "images": arrf({"type": "string"}, "图片 URL 列表，1~9 张，首图为封面", ["https://cdn.example.com/imgs/ipad-1.jpg"]),
    },
}

S["CommodityUpdateRequest"] = {
    "type": "object",
    "description": "编辑商品请求，字段均可选；已售出商品不可编辑",
    "properties": {
        "title": f("string", "商品标题，4~40 字", "九成新 iPad Air 5", minLength=4, maxLength=40),
        "description": f("string", "商品描述，10~500 字", "2024 年购入，无磕碰，配原装充电器。", minLength=10, maxLength=500),
        "price": f("number", "售价（元）", 2799.0, format="double", minimum=0.01),
        "originalPrice": f("number", "原价（元）", 4399.0, format="double", minimum=0),
        "categoryId": f("string", "分类 ID", "103"),
        "condition": pref("Condition", "成色"),
        "tradeType": pref("TradeType", "交易方式"),
        "campus": f("string", "校区", "主校区", maxLength=50),
        "tradePlace": f("string", "期望交付地点", "图书馆一楼大厅", maxLength=100),
        "images": arrf({"type": "string"}, "图片 URL 列表，1~9 张，首图为封面", ["https://cdn.example.com/imgs/ipad-1.jpg"]),
    },
}

S["CommodityVO"] = {
    "type": "object",
    "description": "商品列表项",
    "properties": {
        "id": f("string", "商品 ID", "20001"),
        "title": f("string", "商品标题", "九成新 iPad Air 5"),
        "description": f("string", "商品描述", "2024 年购入，日常看网课用，无磕碰。"),
        "price": f("number", "售价（元）", 2899.0, format="double"),
        "originalPrice": f("number", "原价（元）", 4399.0, format="double"),
        "cover": f("string", "封面图 URL", "https://cdn.example.com/imgs/ipad-1.jpg"),
        "images": arrf({"type": "string"}, "图片 URL 列表", ["https://cdn.example.com/imgs/ipad-1.jpg"]),
        "categoryId": f("string", "分类 ID", "103"),
        "categoryName": f("string", "分类名称", "平板"),
        "condition": pref("Condition", "成色"),
        "tradeType": pref("TradeType", "交易方式"),
        "campus": f("string", "校区", "主校区"),
        "tradePlace": f("string", "交付地点", "图书馆一楼大厅"),
        "status": pref("CommodityStatus", "商品状态"),
        "favoriteCount": f("integer", "收藏数", 8),
        "viewCount": f("integer", "浏览数", 126),
        "sellerId": f("string", "卖家用户 ID", "10001"),
        "sellerNickname": f("string", "卖家昵称", "小明"),
        "sellerAvatar": f("string", "卖家头像 URL", "https://cdn.example.com/avatar/10001.png"),
        "favorited": f("boolean", "当前登录用户是否已收藏；未登录为 false", False),
        "createdAt": f("string", "发布时间", "2026-11-10T16:20:00+08:00", format="date-time"),
        "updatedAt": f("string", "更新时间", "2026-11-10T16:20:00+08:00", format="date-time"),
    },
}

S["CommodityDetailVO"] = {
    "allOf": [
        ref("CommodityVO"),
        {
            "type": "object",
            "description": "商品详情，在 CommodityVO 基础上补充卖家主页与进行中订单",
            "properties": {
                "sellerProfile": pref("UserProfileVO", "卖家公开主页"),
                "activeOrderId": {
                    "type": "string",
                    "nullable": True,
                    "description": "若存在进行中的订单，返回其订单号，前端据此禁用下单按钮",
                    "example": "CS202611110001",
                },
            },
        },
    ]
}

S["CommodityPage"] = {
    "type": "object",
    "description": "商品分页结果",
    "properties": {
        "total": f("integer", "总记录数", 128, format="int64"),
        "pages": f("integer", "总页数", 7),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("CommodityVO"), "当前页商品列表", []),
    },
}

S["CommodityStatusUpdateRequest"] = {
    "type": "object",
    "description": "商品上下架请求，仅允许 ON_SALE 与 OFF_SHELF 互转",
    "required": ["status"],
    "properties": {
        "status": f("string", "目标状态：ON_SALE 上架、OFF_SHELF 下架", "OFF_SHELF", enum=["ON_SALE", "OFF_SHELF"]),
    },
}

S["OrderCreateRequest"] = {
    "type": "object",
    "description": "创建订单（发起购买意向）请求",
    "required": ["commodityId"],
    "properties": {
        "commodityId": f("string", "商品 ID", "20001"),
        "tradePlace": f("string", "交易地点，面交时必填", "图书馆一楼大厅", maxLength=100),
        "remark": f("string", "给卖家的留言", "今晚 7 点方便面交吗？", maxLength=200),
    },
}

S["OrderVO"] = {
    "type": "object",
    "description": "订单列表项",
    "properties": {
        "id": f("string", "订单 ID", "30001"),
        "orderNo": f("string", "业务订单号", "CS202611110001"),
        "commodityId": f("string", "商品 ID", "20001"),
        "commodityTitle": f("string", "商品标题快照", "九成新 iPad Air 5"),
        "commodityCover": f("string", "商品封面快照", "https://cdn.example.com/imgs/ipad-1.jpg"),
        "price": f("number", "成交价快照（元）", 2899.0, format="double"),
        "status": pref("OrderStatus", "订单状态"),
        "buyerId": f("string", "买家用户 ID", "10002"),
        "buyerNickname": f("string", "买家昵称", "小红"),
        "sellerId": f("string", "卖家用户 ID", "10001"),
        "sellerNickname": f("string", "卖家昵称", "小明"),
        "tradePlace": f("string", "交易地点", "图书馆一楼大厅"),
        "remark": f("string", "买家留言", "今晚 7 点方便面交吗？"),
        "cancelReason": f("string", "取消原因", "临时有事，改天再约"),
        "expireAt": f("string", "待支付订单的自动取消时间（创建后 30 分钟）", "2026-11-11T11:00:00+08:00", format="date-time"),
        "paidAt": f("string", "支付时间", "2026-11-11T10:35:00+08:00", format="date-time"),
        "completedAt": f("string", "完成时间", "2026-11-11T20:10:00+08:00", format="date-time"),
        "createdAt": f("string", "下单时间", "2026-11-11T10:30:00+08:00", format="date-time"),
    },
}

S["OrderDetailVO"] = {
    "allOf": [
        ref("OrderVO"),
        {
            "type": "object",
            "description": "订单详情，在 OrderVO 基础上补充商品与买卖双方信息",
            "properties": {
                "commodity": pref("CommodityVO", "商品信息"),
                "buyer": pref("UserVO", "买家信息（脱敏）"),
                "seller": pref("UserProfileVO", "卖家公开信息"),
            },
        },
    ]
}

S["OrderPage"] = {
    "type": "object",
    "description": "订单分页结果",
    "properties": {
        "total": f("integer", "总记录数", 32, format="int64"),
        "pages": f("integer", "总页数", 2),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("OrderVO"), "当前页订单列表", []),
    },
}

S["CancelOrderRequest"] = {
    "type": "object",
    "description": "取消订单请求",
    "properties": {
        "reason": f("string", "取消原因", "临时有事，改天再约", maxLength=255),
    },
}

S["ConversationCreateRequest"] = {
    "type": "object",
    "description": "创建会话请求。同一 (商品, 买家, 卖家) 只会有一个会话，重复创建返回已有会话",
    "required": ["commodityId"],
    "properties": {
        "commodityId": f("string", "商品 ID", "20001"),
        "content": f("string", "首条消息内容，可选，发送后立即出现在消息列表", "你好，这个还在吗？", maxLength=500),
    },
}

S["ConversationVO"] = {
    "type": "object",
    "description": "会话列表项",
    "properties": {
        "id": f("string", "会话 ID", "40001"),
        "commodityId": f("string", "商品 ID", "20001"),
        "commodityTitle": f("string", "商品标题", "九成新 iPad Air 5"),
        "commodityCover": f("string", "商品封面", "https://cdn.example.com/imgs/ipad-1.jpg"),
        "buyerId": f("string", "买家用户 ID", "10002"),
        "buyerNickname": f("string", "买家昵称", "小红"),
        "buyerAvatar": f("string", "买家头像", "https://cdn.example.com/avatar/10002.png"),
        "sellerId": f("string", "卖家用户 ID", "10001"),
        "sellerNickname": f("string", "卖家昵称", "小明"),
        "sellerAvatar": f("string", "卖家头像", "https://cdn.example.com/avatar/10001.png"),
        "lastMessageAt": f("string", "最后消息时间", "2026-11-11T10:25:00+08:00", format="date-time"),
        "lastMessagePreview": f("string", "最后一条消息摘要", "你好，这个还在吗？"),
        "unreadCount": f("integer", "当前登录用户在该会话中的未读数", 2),
        "status": pref("ConversationStatus", "会话状态"),
        "createdAt": f("string", "创建时间", "2026-11-11T10:00:00+08:00", format="date-time"),
    },
}

S["ConversationPage"] = {
    "type": "object",
    "description": "会话分页结果",
    "properties": {
        "total": f("integer", "总记录数", 5, format="int64"),
        "pages": f("integer", "总页数", 1),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("ConversationVO"), "当前页会话列表", []),
    },
}

S["MessageSendRequest"] = {
    "type": "object",
    "description": "发送消息请求",
    "required": ["type", "content"],
    "properties": {
        "type": pref("MessageType", "消息类型"),
        "content": f("string", "消息内容；文本 ≤500 字，图片消息填图片 URL", "你好，这个还在吗？", maxLength=500),
    },
}

S["MessageVO"] = {
    "type": "object",
    "description": "消息",
    "properties": {
        "id": f("string", "消息 ID", "50001"),
        "conversationId": f("string", "会话 ID", "40001"),
        "senderId": f("string", "发送者用户 ID", "10002"),
        "senderNickname": f("string", "发送者昵称", "小红"),
        "type": pref("MessageType", "消息类型"),
        "content": f("string", "文本内容或图片 URL", "你好，这个还在吗？"),
        "status": pref("MessageStatus", "消息状态"),
        "createdAt": f("string", "发送时间", "2026-11-11T10:25:00+08:00", format="date-time"),
    },
}

S["MessagePage"] = {
    "type": "object",
    "description": "消息分页结果（默认按时间正序返回，便于聊天窗口直接渲染）",
    "properties": {
        "total": f("integer", "总记录数", 56, format="int64"),
        "pages": f("integer", "总页数", 3),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("MessageVO"), "当前页消息列表", []),
    },
}

S["ReviewCreateRequest"] = {
    "type": "object",
    "description": "提交评价请求。仅订单参与方、订单已完成、7 天内且未评价时可提交",
    "required": ["rating"],
    "properties": {
        "rating": f("integer", "星级评分，1~5", 5, minimum=1, maximum=5),
        "tags": arrf({"type": "string"}, "评价标签，最多 5 个", ["描述相符", "沟通顺畅"]),
        "content": f("string", "文字评价，≤200 字", "成色和描述一致，面交很准时。", maxLength=200),
        "anonymous": f("boolean", "是否匿名展示", False),
    },
}

S["ReviewVO"] = {
    "type": "object",
    "description": "评价",
    "properties": {
        "id": f("string", "评价 ID", "60001"),
        "orderId": f("string", "订单 ID", "30001"),
        "commodityId": f("string", "商品 ID", "20001"),
        "reviewerId": f("string", "评价人用户 ID", "10002"),
        "reviewerNickname": f("string", "评价人昵称；匿名时为「匿名用户」", "小红"),
        "reviewerAvatar": f("string", "评价人头像；匿名时为空", "https://cdn.example.com/avatar/10002.png"),
        "revieweeId": f("string", "被评价人用户 ID", "10001"),
        "role": pref("ReviewRole", "评价方向"),
        "rating": f("integer", "星级评分，1~5", 5, minimum=1, maximum=5),
        "tags": arrf({"type": "string"}, "评价标签", ["描述相符", "沟通顺畅"]),
        "content": f("string", "文字评价", "成色和描述一致，面交很准时。"),
        "anonymous": f("boolean", "是否匿名展示", False),
        "status": pref("ReviewStatus", "评价状态"),
        "createdAt": f("string", "评价时间", "2026-11-11T21:00:00+08:00", format="date-time"),
    },
}

S["ReviewPage"] = {
    "type": "object",
    "description": "评价分页结果",
    "properties": {
        "total": f("integer", "总记录数", 18, format="int64"),
        "pages": f("integer", "总页数", 1),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("ReviewVO"), "当前页评价列表", []),
    },
}

S["ReportCreateRequest"] = {
    "type": "object",
    "description": "提交举报请求。同一举报人 7 天内对同一目标重复举报会返回 40901",
    "required": ["targetType", "targetId", "reasonType"],
    "properties": {
        "targetType": pref("ReportTargetType", "举报目标类型"),
        "targetId": f("string", "举报目标 ID；消息举报传消息 ID", "20001"),
        "reasonType": pref("ReportReasonType", "举报原因"),
        "description": f("string", "补充说明，≤500 字", "商品描述与实物严重不符，联系卖家不回复。", maxLength=500),
        "evidenceUrls": arrf({"type": "string"}, "证据图片 URL，最多 9 张", ["https://cdn.example.com/imgs/evidence-1.jpg"]),
    },
}

S["ReportVO"] = {
    "type": "object",
    "description": "举报记录",
    "properties": {
        "id": f("string", "举报 ID", "70001"),
        "reporterId": f("string", "举报人用户 ID", "10002"),
        "reporterNickname": f("string", "举报人昵称", "小红"),
        "targetType": pref("ReportTargetType", "举报目标类型"),
        "targetId": f("string", "举报目标 ID", "20001"),
        "targetSummary": f("string", "目标摘要，便于管理端列表直接展示", "九成新 iPad Air 5"),
        "reasonType": pref("ReportReasonType", "举报原因"),
        "description": f("string", "补充说明", "商品描述与实物严重不符。"),
        "evidenceUrls": arrf({"type": "string"}, "证据图片 URL", ["https://cdn.example.com/imgs/evidence-1.jpg"]),
        "status": pref("ReportStatus", "处理状态"),
        "handlerId": f("string", "处理人用户 ID，未处理为 null", None),
        "handleAction": pref("HandleAction", "处置动作，未处理为 null", None),
        "handleNote": f("string", "处理说明", "已核实，商品强制下架。"),
        "handledAt": f("string", "处理时间，未处理为 null", "2026-11-11T12:00:00+08:00", format="date-time"),
        "createdAt": f("string", "举报时间", "2026-11-11T11:30:00+08:00", format="date-time"),
    },
}

S["ReportPage"] = {
    "type": "object",
    "description": "举报分页结果",
    "properties": {
        "total": f("integer", "总记录数", 9, format="int64"),
        "pages": f("integer", "总页数", 1),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("ReportVO"), "当前页举报列表", []),
    },
}

S["AuditRequest"] = {
    "type": "object",
    "description": "商品审核请求",
    "required": ["approved"],
    "properties": {
        "approved": f("boolean", "是否通过审核；false 时 reason 必填", True),
        "reason": f("string", "驳回原因，≤255 字", "商品描述含联系方式，请修改后重新提交", maxLength=255),
    },
}

S["TakeDownRequest"] = {
    "type": "object",
    "description": "管理员强制下架商品请求",
    "required": ["reasonType"],
    "properties": {
        "reasonType": pref("ReportReasonType", "违规类型"),
        "note": f("string", "补充说明", "涉嫌售卖违禁品，先下架待核查", maxLength=255),
    },
}

S["ReportHandleRequest"] = {
    "type": "object",
    "description": "管理员处理举报请求",
    "required": ["accepted", "action"],
    "properties": {
        "accepted": f("boolean", "举报是否成立", True),
        "action": pref("HandleAction", "处置动作"),
        "note": f("string", "处理说明，将回执给举报人", "已核实，商品强制下架并警告卖家", maxLength=255),
    },
}

S["BanRequest"] = {
    "type": "object",
    "description": "封禁用户请求",
    "required": ["durationDays", "reason"],
    "properties": {
        "durationDays": f("integer", "封禁天数；0 表示永久封禁", 7, minimum=0),
        "reason": f("string", "封禁原因，将展示给用户", "多次发布违禁物品", maxLength=255),
    },
}

S["UnbanRequest"] = {
    "type": "object",
    "description": "解封用户请求",
    "required": ["reason"],
    "properties": {
        "reason": f("string", "解封原因", "申诉材料齐全，已核实", maxLength=255),
    },
}

S["StatsVO"] = {
    "type": "object",
    "description": "管理端数据概览",
    "properties": {
        "userCount": f("integer", "注册用户总数", 1024),
        "onSaleCommodityCount": f("integer", "在售商品数", 236),
        "orderCount": f("integer", "订单总数", 580),
        "pendingReportCount": f("integer", "待处理举报数", 3),
        "pendingAuditCount": f("integer", "待审核商品数", 7),
    },
}

S["FileUploadResult"] = {
    "type": "object",
    "description": "图片上传结果",
    "properties": {
        "url": f("string", "可直接访问的图片 URL", "https://cdn.example.com/imgs/commodities/2026/11/11/uuid.jpg"),
        "fileName": f("string", "服务端文件名", "uuid.jpg"),
        "size": f("integer", "文件大小（字节）", 248512),
    },
}

S["AdminUserPage"] = {
    "type": "object",
    "description": "管理端用户分页结果",
    "properties": {
        "total": f("integer", "总记录数", 1024, format="int64"),
        "pages": f("integer", "总页数", 52),
        "current": f("integer", "当前页码", 1),
        "size": f("integer", "每页条数", 20),
        "records": arrf(ref("AdminUserVO"), "当前页用户列表", []),
    },
}

# ---------------------------------------------------------------- common responses
COMMON_RESPONSES = {
    "BadRequest": {
        "description": "参数校验失败（40001）",
        "content": {
            "application/json": {
                "schema": ref("ApiResponse"),
                "example": {"code": 40001, "message": "参数校验失败：price 必须大于 0", "data": None},
            }
        },
    },
    "Unauthorized": {
        "description": "未登录或 Token 失效（40101）",
        "content": {
            "application/json": {
                "schema": ref("ApiResponse"),
                "example": {"code": 40101, "message": "请先登录或登录已过期", "data": None},
            }
        },
    },
    "Forbidden": {
        "description": "无权限执行该操作（40301）",
        "content": {
            "application/json": {
                "schema": ref("ApiResponse"),
                "example": {"code": 40301, "message": "无权操作该资源", "data": None},
            }
        },
    },
    "NotFound": {
        "description": "资源不存在（40401）",
        "content": {
            "application/json": {
                "schema": ref("ApiResponse"),
                "example": {"code": 40401, "message": "资源不存在", "data": None},
            }
        },
    },
    "Conflict": {
        "description": "业务状态冲突或重复操作（40901）",
        "content": {
            "application/json": {
                "schema": ref("ApiResponse"),
                "example": {"code": 40901, "message": "当前状态不允许该操作", "data": None},
            }
        },
    },
}

# ---------------------------------------------------------------- paths
P = {}

P["/auth/register"] = {
    "post": op(
        "认证",
        "用户注册",
        "无需登录。注册成功后直接返回 JWT，免二次登录。学号、邮箱、昵称、手机号均需唯一，邮箱后缀必须匹配学校域名。",
        "register",
        dict([resp_ok(ref("AuthResult"), "注册成功")] + resp_err("BadRequest", "Conflict")),
        body=json_body("RegisterRequest", "注册信息"),
        security=[],
    )
}

P["/auth/login"] = {
    "post": op(
        "认证",
        "用户登录",
        "无需登录。支持用户名或手机号登录，成功返回 accessToken（JWT，有效期 7 天）。连续失败 5 次锁定 15 分钟。",
        "login",
        dict([resp_ok(ref("AuthResult"), "登录成功")] + resp_err("BadRequest", "Unauthorized")),
        body=json_body("LoginRequest", "登录信息"),
        security=[],
    )
}

P["/auth/logout"] = {
    "post": op(
        "认证",
        "退出登录",
        "将当前 token 加入黑名单，使其立即失效。",
        "logout",
        dict([resp_ok(no_data(), "退出成功")] + resp_err("Unauthorized")),
    )
}

P["/users/me"] = {
    "get": op(
        "用户",
        "获取当前登录用户信息",
        "返回当前登录用户的完整资料（手机号脱敏）。",
        "getCurrentUser",
        dict([resp_ok(ref("UserVO"), "成功")] + resp_err("Unauthorized")),
    ),
    "put": op(
        "用户",
        "修改个人资料",
        "修改昵称、头像、简介、校区，字段可选，传什么改什么。",
        "updateCurrentUser",
        dict([resp_ok(ref("UserVO"), "修改成功，返回最新资料")] + resp_err("BadRequest", "Unauthorized")),
        body=json_body("UpdateProfileRequest", "要修改的资料"),
    ),
}

P["/users/{userId}"] = {
    "get": op(
        "用户",
        "查看他人公开主页",
        "无需登录。返回公开信息（不含手机号、学号），并附带在售商品数、卖出数、信用分等统计。",
        "getUserProfile",
        dict([resp_ok(ref("UserProfileVO"), "成功")] + resp_err("NotFound")),
        params=[pp("userId", "用户 ID", "10001")],
        security=[],
    )
}

P["/categories"] = {
    "get": op(
        "分类",
        "获取商品分类列表",
        "无需登录。按 sort 升序返回全部启用分类，含二级分类。",
        "listCategories",
        dict([resp_ok({"type": "array", "items": ref("Category"), "description": "分类列表"}, "成功")] + resp_err("BadRequest")),
        security=[],
    )
}

P["/commodities"] = {
    "get": op(
        "商品",
        "商品列表 / 搜索",
        "无需登录。支持关键词、分类、价格区间、成色、校区、交易方式筛选与排序；默认只返回在售商品。",
        "listCommodities",
        dict([resp_ok(ref("CommodityPage"), "成功")] + resp_err("BadRequest")),
        params=[
            qp("keyword", "关键词，匹配标题与描述", f("string", "关键词", "iPad")),
            qp("categoryId", "分类 ID，含二级分类", f("string", "分类 ID", "103")),
            qp("minPrice", "最低价格（元）", f("number", "最低价格", 0, minimum=0)),
            qp("maxPrice", "最高价格（元）", f("number", "最高价格", 5000, minimum=0)),
            qp("condition", "成色筛选", ref("Condition")),
            qp("campus", "校区筛选", f("string", "校区", "主校区")),
            qp("tradeType", "交易方式筛选", ref("TradeType")),
            qp(
                "sort",
                "排序方式：latest 最新、price_asc 价格升序、price_desc 价格降序、hot 最热",
                f("string", "排序方式", "latest", enum=["latest", "price_asc", "price_desc", "hot"], default="latest"),
            ),
        ] + page_q(),
        security=[],
    ),
    "post": op(
        "商品",
        "发布商品",
        "发布成功后状态为 ON_SALE。图片需先调用 /files/images 上传获取 URL，单次最多 9 张；标题 4~40 字，描述 10~500 字。",
        "createCommodity",
        dict([resp_ok(ref("CommodityVO"), "发布成功", 201)] + resp_err("BadRequest", "Unauthorized", "Forbidden")),
        body=json_body("CommodityCreateRequest", "商品信息"),
    ),
}

P["/commodities/{id}"] = {
    "get": op(
        "商品",
        "商品详情",
        "无需登录。浏览数 +1；返回卖家公开主页与进行中的订单号（若有）。",
        "getCommodity",
        dict([resp_ok(ref("CommodityDetailVO"), "成功")] + resp_err("NotFound")),
        params=[pp("id", "商品 ID", "20001")],
        security=[],
    ),
    "put": op(
        "商品",
        "编辑商品",
        "仅发布者可编辑；已售出（SOLD）的商品不可编辑。修改核心信息后可能重新进入审核。",
        "updateCommodity",
        dict(
            [resp_ok(ref("CommodityVO"), "修改成功")]
            + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")
        ),
        params=[pp("id", "商品 ID", "20001")],
        body=json_body("CommodityUpdateRequest", "要修改的商品字段"),
    ),
    "delete": op(
        "商品",
        "删除商品",
        "逻辑删除（deleted = 1，状态置为 DELETED）。存在未终态订单时不可删除。",
        "deleteCommodity",
        dict([resp_ok(no_data(), "删除成功")] + resp_err("Unauthorized", "Forbidden", "Conflict")),
        params=[pp("id", "商品 ID", "20001")],
    ),
}

P["/commodities/{id}/status"] = {
    "patch": op(
        "商品",
        "修改商品上下架状态",
        "仅发布者可操作。ON_SALE（上架）与 OFF_SHELF（下架）互转；SOLD 不可回退。",
        "updateCommodityStatus",
        dict([resp_ok(ref("CommodityVO"), "修改成功")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "Conflict")),
        params=[pp("id", "商品 ID", "20001")],
        body=json_body("CommodityStatusUpdateRequest", "目标状态"),
    )
}

P["/users/me/commodities"] = {
    "get": op(
        "商品",
        "我发布的商品",
        "按状态筛选我的商品，分页返回。",
        "listMyCommodities",
        dict([resp_ok(ref("CommodityPage"), "成功")] + resp_err("Unauthorized")),
        params=[qp("status", "商品状态筛选，不传表示全部", ref("CommodityStatus"))] + page_q(),
    )
}

P["/commodities/{id}/favorite"] = {
    "post": op(
        "收藏",
        "收藏商品",
        "幂等性：重复收藏返回 40901；收藏数 +1。",
        "addFavorite",
        dict([resp_ok(no_data(), "收藏成功")] + resp_err("Unauthorized", "NotFound", "Conflict")),
        params=[pp("id", "商品 ID", "20001")],
    ),
    "delete": op(
        "收藏",
        "取消收藏",
        "取消当前用户对该商品的收藏；未收藏时同样返回成功。",
        "removeFavorite",
        dict([resp_ok(no_data(), "取消成功")] + resp_err("Unauthorized")),
        params=[pp("id", "商品 ID", "20001")],
    ),
}

P["/users/me/favorites"] = {
    "get": op(
        "收藏",
        "我的收藏列表",
        "按收藏时间倒序分页返回。",
        "listMyFavorites",
        dict([resp_ok(ref("CommodityPage"), "成功")] + resp_err("Unauthorized")),
        params=page_q(),
    )
}

P["/orders"] = {
    "post": op(
        "订单",
        "创建订单（下单）",
        "校验链：商品存在 → 非本人发布 → 状态为 ON_SALE → 无进行中订单。下单成功后商品锁定，订单状态 PENDING_PAYMENT，30 分钟未支付自动取消。",
        "createOrder",
        dict([resp_ok(ref("OrderVO"), "下单成功", 201)] + resp_err("BadRequest", "Unauthorized", "NotFound", "Conflict")),
        body=json_body("OrderCreateRequest", "下单信息"),
    ),
    "get": op(
        "订单",
        "我的订单列表",
        "按角色（买家/卖家）与状态筛选，按下单时间倒序分页。",
        "listMyOrders",
        dict([resp_ok(ref("OrderPage"), "成功")] + resp_err("Unauthorized")),
        params=[
            qp(
                "role",
                "查询角色：buyer 我买到的、seller 我卖出的",
                f("string", "查询角色", "buyer", enum=["buyer", "seller"], default="buyer"),
            ),
            qp("status", "订单状态筛选，不传表示全部", ref("OrderStatus")),
        ] + page_q(),
    ),
}

P["/orders/{orderId}"] = {
    "get": op(
        "订单",
        "订单详情",
        "仅订单买卖双方可查看，返回商品快照与双方信息。",
        "getOrder",
        dict([resp_ok(ref("OrderDetailVO"), "成功")] + resp_err("Unauthorized", "Forbidden", "NotFound")),
        params=[pp("orderId", "订单 ID", "30001")],
    )
}

P["/orders/{orderId}/pay"] = {
    "post": op(
        "订单",
        "支付订单（模拟支付）",
        "仅买家、仅 PENDING_PAYMENT 可支付。成功后订单 PAID，商品置 SOLD。平台不接真实支付，仅用于推进 MVP 流程。",
        "payOrder",
        dict([resp_ok(ref("OrderVO"), "支付成功")] + resp_err("Unauthorized", "Forbidden", "Conflict")),
        params=[pp("orderId", "订单 ID", "30001")],
    )
}

P["/orders/{orderId}/cancel"] = {
    "post": op(
        "订单",
        "取消订单",
        "仅买家、仅 PENDING_PAYMENT 可取消。取消后商品恢复 ON_SALE，并记录取消原因。",
        "cancelOrder",
        dict([resp_ok(ref("OrderVO"), "取消成功")] + resp_err("Unauthorized", "Forbidden", "Conflict")),
        params=[pp("orderId", "订单 ID", "30001")],
        body=json_body("CancelOrderRequest", "取消原因，可选"),
    )
}

P["/orders/{orderId}/confirm"] = {
    "post": op(
        "订单",
        "确认收货（完成交易）",
        "仅买家、仅 PAID 可确认。成功后订单 COMPLETED，商品 SOLD，双方成交数 +1，进入可评价状态。",
        "confirmOrder",
        dict([resp_ok(ref("OrderVO"), "确认成功")] + resp_err("Unauthorized", "Forbidden", "Conflict")),
        params=[pp("orderId", "订单 ID", "30001")],
    )
}

P["/files/images"] = {
    "post": op(
        "文件",
        "上传图片",
        "支持 jpg/jpeg/png/webp，单文件 ≤ 5MB。按日期分目录存储，返回可直接访问的 URL。",
        "uploadImage",
        dict([resp_ok(ref("FileUploadResult"), "上传成功")] + resp_err("BadRequest", "Unauthorized")),
        body={
            "required": True,
            "description": "图片文件",
            "content": {
                "multipart/form-data": {
                    "schema": {
                        "type": "object",
                        "required": ["file"],
                        "properties": {
                            "file": {"type": "string", "format": "binary", "description": "图片文件，≤5MB"},
                        },
                    }
                }
            },
        },
    )
}

P["/conversations"] = {
    "post": op(
        "会话消息",
        "创建会话",
        "围绕商品创建买家-卖家会话。同一 (商品, 买家, 卖家) 只有一个会话，重复创建直接返回已有会话（幂等）。",
        "createConversation",
        dict([resp_ok(ref("ConversationVO"), "创建成功或返回已有会话")] + resp_err("BadRequest", "Unauthorized", "NotFound", "Conflict")),
        body=json_body("ConversationCreateRequest", "会话信息"),
    ),
    "get": op(
        "会话消息",
        "我的会话列表",
        "按最后消息时间倒序分页，返回当前登录用户的未读数。",
        "listConversations",
        dict([resp_ok(ref("ConversationPage"), "成功")] + resp_err("Unauthorized")),
        params=page_q(),
    ),
}

P["/conversations/{conversationId}"] = {
    "get": op(
        "会话消息",
        "会话详情",
        "仅会话参与方可查看。",
        "getConversation",
        dict([resp_ok(ref("ConversationVO"), "成功")] + resp_err("Unauthorized", "Forbidden", "NotFound")),
        params=[pp("conversationId", "会话 ID", "40001")],
    )
}

P["/conversations/{conversationId}/messages"] = {
    "get": op(
        "会话消息",
        "拉取消息列表",
        "前端每 5~10 秒轮询一次。默认按时间正序返回；传 beforeId 可加载更早的历史消息。",
        "listMessages",
        dict([resp_ok(ref("MessagePage"), "成功")] + resp_err("Unauthorized", "Forbidden", "NotFound")),
        params=[pp("conversationId", "会话 ID", "40001"), qp("beforeId", "加载该消息 ID 之前的历史消息，可选", f("string", "消息 ID", "50001"))] + page_q(),
    ),
    "post": op(
        "会话消息",
        "发送消息",
        "仅会话参与方可发送；文本 ≤500 字，敏感词会被拦截。",
        "sendMessage",
        dict([resp_ok(ref("MessageVO"), "发送成功", 201)] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound")),
        params=[pp("conversationId", "会话 ID", "40001")],
        body=json_body("MessageSendRequest", "消息内容"),
    ),
}

P["/conversations/{conversationId}/read"] = {
    "post": op(
        "会话消息",
        "标记会话已读",
        "将当前登录用户在该会话中的未读数清零。",
        "markConversationRead",
        dict([resp_ok(no_data(), "标记成功")] + resp_err("Unauthorized", "Forbidden", "NotFound")),
        params=[pp("conversationId", "会话 ID", "40001")],
    )
}

P["/orders/{orderId}/reviews"] = {
    "post": op(
        "评价",
        "提交评价",
        "仅订单参与方、订单已完成、7 天内且未评价时可提交。同一订单每人只能评价一次，提交后不可修改。",
        "createReview",
        dict([resp_ok(ref("ReviewVO"), "评价成功", 201)] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("orderId", "订单 ID", "30001")],
        body=json_body("ReviewCreateRequest", "评价内容"),
    ),
    "get": op(
        "评价",
        "查看订单评价",
        "仅订单参与方可查看该订单产生的评价（最多两条：买评卖、卖评买）。",
        "listOrderReviews",
        dict([resp_ok({"type": "array", "items": ref("ReviewVO"), "description": "评价列表"}, "成功")] + resp_err("Unauthorized", "Forbidden", "NotFound")),
        params=[pp("orderId", "订单 ID", "30001")],
    ),
}

P["/commodities/{id}/reviews"] = {
    "get": op(
        "评价",
        "商品评价列表",
        "无需登录。分页返回该商品关联订单的评价，用于商品页展示。",
        "listCommodityReviews",
        dict([resp_ok(ref("ReviewPage"), "成功")] + resp_err("NotFound")),
        params=[pp("id", "商品 ID", "20001")] + page_q(),
        security=[],
    )
}

P["/users/{userId}/reviews"] = {
    "get": op(
        "评价",
        "用户收到的评价",
        "无需登录。分页返回该用户作为被评价人收到的评价，匿名评价不展示评价人信息。",
        "listUserReviews",
        dict([resp_ok(ref("ReviewPage"), "成功")] + resp_err("NotFound")),
        params=[pp("userId", "用户 ID", "10001")] + page_q(),
        security=[],
    )
}

P["/reports"] = {
    "post": op(
        "举报",
        "提交举报",
        "举报商品、用户或消息。同一举报人 7 天内对同一目标重复举报会去重并返回 40901。",
        "createReport",
        dict([resp_ok(ref("ReportVO"), "举报成功", 201)] + resp_err("BadRequest", "Unauthorized", "NotFound", "Conflict")),
        body=json_body("ReportCreateRequest", "举报信息"),
    )
}

P["/users/me/reports"] = {
    "get": op(
        "举报",
        "我的举报记录",
        "按提交时间倒序分页返回当前用户提交的举报及处理结果。",
        "listMyReports",
        dict([resp_ok(ref("ReportPage"), "成功")] + resp_err("Unauthorized")),
        params=page_q(),
    )
}

P["/admin/commodities/pending"] = {
    "get": op(
        "管理-商品",
        "待审核商品队列",
        "管理员查看待审核商品，支持关键词与分类筛选，按提交时间正序（先提交先处理）。",
        "listPendingCommodities",
        dict([resp_ok(ref("CommodityPage"), "成功")] + resp_err("Unauthorized", "Forbidden")),
        params=[
            qp("keyword", "关键词，匹配标题", f("string", "关键词", "iPad")),
            qp("categoryId", "分类 ID", f("string", "分类 ID", "103")),
        ] + page_q(),
    )
}

P["/admin/commodities/{id}/audit"] = {
    "post": op(
        "管理-商品",
        "审核商品",
        "通过则商品转为 ON_SALE；驳回则转为 REJECTED，原因必填并通知卖家。",
        "auditCommodity",
        dict([resp_ok(ref("CommodityVO"), "审核完成")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("id", "商品 ID", "20001")],
        body=json_body("AuditRequest", "审核结果"),
    )
}

P["/admin/commodities/{id}/take-down"] = {
    "post": op(
        "管理-商品",
        "强制下架商品",
        "管理员对违规在售/已预订商品强制下架，状态转为 BANNED，并记录违规次数与操作日志。",
        "takeDownCommodity",
        dict([resp_ok(ref("CommodityVO"), "下架成功")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("id", "商品 ID", "20001")],
        body=json_body("TakeDownRequest", "违规类型与说明"),
    )
}

P["/admin/reports"] = {
    "get": op(
        "管理-举报",
        "举报处理队列",
        "按处理状态与原因筛选举报，默认先展示待处理，按时间正序。",
        "listAdminReports",
        dict([resp_ok(ref("ReportPage"), "成功")] + resp_err("Unauthorized", "Forbidden")),
        params=[
            qp("status", "处理状态，不传表示全部", ref("ReportStatus")),
            qp("reasonType", "举报原因", ref("ReportReasonType")),
        ] + page_q(),
    )
}

P["/admin/reports/{reportId}/handle"] = {
    "post": op(
        "管理-举报",
        "处理举报",
        "判定举报成立/不成立，并执行警告、下架、禁言、封禁等处置，结果回执举报人。",
        "handleReport",
        dict([resp_ok(ref("ReportVO"), "处理完成")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("reportId", "举报 ID", "70001")],
        body=json_body("ReportHandleRequest", "处理结果"),
    )
}

P["/admin/users"] = {
    "get": op(
        "管理-用户",
        "用户查询",
        "按关键词（学号/昵称/手机号）、状态、角色筛选用户，分页返回。",
        "listAdminUsers",
        dict([resp_ok(ref("AdminUserPage"), "成功")] + resp_err("Unauthorized", "Forbidden")),
        params=[
            qp("keyword", "关键词，匹配学号、昵称或手机号", f("string", "关键词", "2023010101")),
            qp("status", "账号状态", ref("UserStatus")),
            qp("role", "账号角色", ref("UserRole")),
        ] + page_q(),
    )
}

P["/admin/users/{userId}/ban"] = {
    "post": op(
        "管理-用户",
        "封禁用户",
        "封禁后用户不可登录，其商品批量强制下架；封禁时长 0 表示永久。",
        "banUser",
        dict([resp_ok(ref("AdminUserVO"), "封禁成功")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("userId", "用户 ID", "10001")],
        body=json_body("BanRequest", "封禁信息"),
    )
}

P["/admin/users/{userId}/unban"] = {
    "post": op(
        "管理-用户",
        "解封用户",
        "解除封禁，状态恢复为 ACTIVE；解封原因必填。",
        "unbanUser",
        dict([resp_ok(ref("AdminUserVO"), "解封成功")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("userId", "用户 ID", "10001")],
        body=json_body("UnbanRequest", "解封原因"),
    )
}

P["/admin/categories"] = {
    "get": op(
        "管理-分类",
        "分类列表（含停用）",
        "管理员查看全部分类，包括停用分类。",
        "listAdminCategories",
        dict([resp_ok({"type": "array", "items": ref("Category"), "description": "分类列表"}, "成功")] + resp_err("Unauthorized", "Forbidden")),
    ),
    "post": op(
        "管理-分类",
        "新增分类",
        "同级分类名称不可重复；parentId 为 0 表示顶级分类。",
        "createCategory",
        dict([resp_ok(ref("Category"), "创建成功", 201)] + resp_err("BadRequest", "Unauthorized", "Forbidden", "Conflict")),
        body=json_body("CategoryCreateRequest", "分类信息"),
    ),
}

P["/admin/categories/{categoryId}"] = {
    "put": op(
        "管理-分类",
        "修改分类",
        "修改分类名称、图标、排序或启用状态。",
        "updateCategory",
        dict([resp_ok(ref("Category"), "修改成功")] + resp_err("BadRequest", "Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("categoryId", "分类 ID", "101")],
        body=json_body("CategoryUpdateRequest", "要修改的分类字段"),
    ),
    "delete": op(
        "管理-分类",
        "删除分类",
        "存在在售商品的分类不可删除，只能停用。",
        "deleteCategory",
        dict([resp_ok(no_data(), "删除成功")] + resp_err("Unauthorized", "Forbidden", "NotFound", "Conflict")),
        params=[pp("categoryId", "分类 ID", "101")],
    ),
}

P["/admin/stats"] = {
    "get": op(
        "管理-统计",
        "数据概览",
        "返回用户数、在售商品数、订单数、待处理举报数、待审核商品数。",
        "getAdminStats",
        dict([resp_ok(ref("StatsVO"), "成功")] + resp_err("Unauthorized", "Forbidden")),
    )
}

# ---------------------------------------------------------------- document
TAGS = [
    {"name": "认证", "description": "注册、登录、退出登录"},
    {"name": "用户", "description": "当前用户资料与他人公开主页"},
    {"name": "分类", "description": "商品分类查询"},
    {"name": "商品", "description": "发布、编辑、上下架、搜索与详情"},
    {"name": "收藏", "description": "商品收藏与我的收藏"},
    {"name": "订单", "description": "下单、模拟支付、取消与确认完成"},
    {"name": "文件", "description": "图片上传"},
    {"name": "会话消息", "description": "围绕商品的会话与站内消息"},
    {"name": "评价", "description": "交易完成后的双向评价"},
    {"name": "举报", "description": "举报商品、用户或消息"},
    {"name": "管理-商品", "description": "待审核队列、审核与强制下架"},
    {"name": "管理-举报", "description": "举报队列与处理"},
    {"name": "管理-用户", "description": "用户查询、封禁与解封"},
    {"name": "管理-分类", "description": "分类增删改查"},
    {"name": "管理-统计", "description": "平台数据概览"},
]

DOC = {
    "openapi": "3.0.3",
    "info": {
        "title": "CampusSwap 校园二手交易平台 API",
        "version": "1.0.0",
        "description": (
            "单校校园二手交易平台后端接口。统一响应为 {code, message, data}："
            "code=0 成功；40001 参数校验失败；40101 未登录或 Token 失效；40301 无权限；"
            "40401 资源不存在；40901 状态冲突或重复操作。\n\n"
            "鉴权：除标注「无需登录」的接口外，均需请求头 Authorization: Bearer <accessToken>。"
            "金额单位为元，时间使用 ISO-8601（Asia/Shanghai）。\n\n"
            "状态说明：商品状态在公开列表使用 ON_SALE/OFF_SHELF/SOLD，我的商品与管理端还可能返回 "
            "PENDING_REVIEW/RESERVED/REJECTED/EXPIRED/BANNED/DELETED；订单状态沿用 Apifox 契约 "
            "PENDING_PAYMENT/PAID/COMPLETED/CANCELLED。"
        ),
    },
    "servers": [
        {"url": "http://localhost:8080/api/v1", "description": "本地开发环境（与前端 api.js 的 baseURL 一致）"}
    ],
    "tags": TAGS,
    "security": [{"bearerAuth": []}],
    "paths": P,
    "components": {
        "securitySchemes": {
            "bearerAuth": {
                "type": "http",
                "scheme": "bearer",
                "bearerFormat": "JWT",
                "description": "登录/注册返回的 accessToken，置于请求头 Authorization: Bearer <token>",
            }
        },
        "responses": COMMON_RESPONSES,
        "schemas": S,
    },
}

os.makedirs(os.path.dirname(OUT_FILE), exist_ok=True)
with open(OUT_FILE, "w", encoding="utf-8") as fp:
    json.dump(DOC, fp, ensure_ascii=False, indent=2)
    fp.write("\n")

print("written:", OUT_FILE)
print("operations:", sum(len(v) for v in P.values()))
print("schemas:", len(S))
