#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""根据 openapi.json 生成黑马苍穹外卖风格的 Markdown 接口文档。"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mdgen_utils import (  # noqa: E402
    append_desc,
    example_for,
    field_rows,
    load_doc,
    md_table,
    normalize,
    type_label,
)

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OPENAPI = os.path.join(BASE, "outputs", "openapi.json")
OUTPUT = os.path.join(BASE, "outputs", "api-doc.md")
METHODS = ("get", "post", "put", "patch", "delete")

# 模块与接口顺序：章节编号按此顺序连续生成
MODULES = [
    ("一", "用户模块", [
        ("register", "用户注册"),
        ("login", "用户登录"),
        ("logout", "退出登录"),
        ("getCurrentUser", "获取当前登录用户信息"),
        ("updateCurrentUser", "修改个人资料"),
        ("getUserProfile", "查看他人公开主页"),
    ]),
    ("二", "商品模块", [
        ("listCategories", "获取商品分类列表"),
        ("listCommodities", "商品列表与搜索"),
        ("getCommodity", "商品详情"),
        ("createCommodity", "发布商品"),
        ("updateCommodity", "编辑商品"),
        ("updateCommodityStatus", "修改商品上下架状态"),
        ("deleteCommodity", "删除商品"),
        ("listMyCommodities", "我发布的商品"),
        ("uploadImage", "上传图片"),
        ("addFavorite", "收藏商品"),
        ("removeFavorite", "取消收藏"),
        ("listMyFavorites", "我的收藏列表"),
    ]),
    ("三", "订单模块", [
        ("createOrder", "创建订单"),
        ("listMyOrders", "我的订单列表"),
        ("getOrder", "订单详情"),
        ("payOrder", "支付订单（模拟支付）"),
        ("cancelOrder", "取消订单"),
        ("confirmOrder", "确认收货"),
    ]),
    ("四", "消息模块", [
        ("createConversation", "创建会话"),
        ("listConversations", "我的会话列表"),
        ("getConversation", "会话详情"),
        ("listMessages", "拉取消息列表"),
        ("sendMessage", "发送消息"),
        ("markConversationRead", "标记会话已读"),
    ]),
    ("五", "评价模块", [
        ("createReview", "提交评价"),
        ("listOrderReviews", "查看订单评价"),
        ("listCommodityReviews", "商品评价列表"),
        ("listUserReviews", "用户收到的评价"),
    ]),
    ("六", "举报模块", [
        ("createReport", "提交举报"),
        ("listMyReports", "我的举报记录"),
    ]),
    ("七", "管理模块", [
        ("listPendingCommodities", "待审核商品队列"),
        ("auditCommodity", "审核商品"),
        ("takeDownCommodity", "强制下架商品"),
        ("listAdminReports", "举报处理队列"),
        ("handleReport", "处理举报"),
        ("listAdminUsers", "用户查询"),
        ("banUser", "封禁用户"),
        ("unbanUser", "解封用户"),
        ("listAdminCategories", "分类列表（含停用）"),
        ("createCategory", "新增分类"),
        ("updateCategory", "修改分类"),
        ("deleteCategory", "删除分类"),
        ("getAdminStats", "数据概览"),
    ]),
]


def is_public(op):
    return op.get("security") == []


def auth_text(op):
    return "否（游客可访问）" if is_public(op) else "是（需要 Bearer JWT）"


def param_rows(params, schemas, location):
    rows = []
    for param in params:
        if param.get("in") != location:
            continue
        schema = param.get("schema", {})
        target = normalize(schema, schemas)
        desc = param.get("description") or target.get("description") or ""

        enum = target.get("enum")
        if enum and "可选值" not in desc:
            desc = append_desc(desc, "可选值：" + " / ".join("`{}`".format(v) for v in enum))

        example = target.get("example")
        if example is not None and "示例" not in desc:
            desc = append_desc(desc, "示例：`{}`".format(example))

        default = target.get("default")
        if default is not None and "默认" not in desc:
            desc = append_desc(desc, "默认：`{}`".format(default))

        rows.append([
            "`{}`".format(param["name"]),
            "`{}`".format(type_label(schema, schemas)),
            "是" if param.get("required") else "否",
            desc or "—",
        ])
    return rows


def request_body_section(op, schemas):
    body = op.get("requestBody")
    if not body:
        return ["**JSON 请求体**：无", ""]

    content = body.get("content", {})
    if "application/json" in content:
        ctype = "application/json"
    elif "multipart/form-data" in content:
        ctype = "multipart/form-data"
    elif content:
        ctype = next(iter(content))
    else:
        return ["**JSON 请求体**：无", ""]

    schema = content.get(ctype, {}).get("schema", {})
    label = "**JSON 请求体**" if ctype == "application/json" else "**请求体（{}）**".format(ctype)
    lines = [label + "：", ""]

    rows = field_rows(schema, schemas)
    if rows:
        lines.append(md_table(
            ["参数名", "类型", "是否必须", "说明"],
            [["`{}`".format(r["name"]), "`{}`".format(r["type"]), "是" if r["required"] else "否", r["desc"]] for r in rows],
        ))
        lines.append("")
    else:
        lines.extend(["无", ""])

    if ctype == "application/json":
        example = example_for(schema, schemas)
        lines.extend([
            "请求示例：",
            "",
            "```json",
            json.dumps(example, ensure_ascii=False, indent=2),
            "```",
            "",
        ])
    elif ctype == "multipart/form-data":
        lines.extend([
            "请求示例（multipart/form-data）：",
            "",
            "```text",
            "file=<二进制图片文件>",
            "```",
            "",
        ])
    return lines


def success_data(op):
    for code, resp in op.get("responses", {}).items():
        if not str(code).startswith("2"):
            continue
        schema = resp.get("content", {}).get("application/json", {}).get("schema", {})
        for part in schema.get("allOf", []):
            props = part.get("properties", {})
            if "data" in props:
                return code, props["data"]
        return code, None
    return "200", None


def data_type_label(data_schema, schemas):
    if not data_schema:
        return "null"
    target = normalize(data_schema, schemas)
    if not target.get("type") and not target.get("properties") and not target.get("items"):
        return "null"
    if target.get("type") == "array":
        return "array<{}>".format(type_label(target.get("items", {}), schemas))
    if target.get("properties") or target.get("type") == "object":
        return "object"
    return type_label(data_schema, schemas)


def response_section(op, schemas):
    _, data_schema = success_data(op)
    dtype = data_type_label(data_schema, schemas)

    lines = ["**返回数据**", "", "统一响应结构：", ""]
    lines.append(md_table(
        ["名称", "类型", "说明"],
        [
            ["`code`", "`integer`", "业务状态码，0 表示成功，其他见“常见错误码”"],
            ["`message`", "`string`", "提示信息"],
            [
                "`data`",
                "`{}`".format(dtype),
                "业务数据，结构见下表" if dtype != "null" else "无业务数据，固定为 `null`",
            ],
        ],
    ))
    lines.append("")

    if dtype == "null":
        lines.extend(["`data` 为 `null`，无业务字段。", ""])
    else:
        target = normalize(data_schema, schemas)
        if target.get("type") == "array":
            item = target.get("items", {})
            item_target = normalize(item, schemas)
            if item_target.get("properties"):
                lines.extend(["`data` 数组元素字段：", ""])
                rows = field_rows(item, schemas)
                lines.append(md_table(
                    ["名称", "类型", "说明"],
                    [["`{}`".format(r["name"]), "`{}`".format(r["type"]), r["desc"]] for r in rows],
                ))
                lines.append("")
            else:
                lines.extend(["`data` 为数组，元素类型：`{}`。".format(type_label(item, schemas)), ""])
        elif target.get("properties"):
            lines.extend(["`data` 字段：", ""])
            rows = field_rows(data_schema, schemas)
            lines.append(md_table(
                ["名称", "类型", "说明"],
                [["`{}`".format(r["name"]), "`{}`".format(r["type"]), r["desc"]] for r in rows],
            ))
            lines.append("")
        else:
            lines.extend(["`data` 类型：`{}`。".format(dtype), ""])

    payload = {"code": 0, "message": "OK", "data": example_for(data_schema, schemas)}
    lines.extend([
        "**响应示例**",
        "",
        "```json",
        json.dumps(payload, ensure_ascii=False, indent=2),
        "```",
    ])
    return lines


def render_op(number, title, entry, schemas):
    op = entry["op"]
    path = entry["path"]
    method = entry["method"]
    anchor = "api-{}".format(number.replace(".", "-"))

    lines = [
        '<a id="{}"></a>'.format(anchor),
        "### {} {}".format(number, title),
        "",
        "**请求路径**：`{}`".format(path),
        "",
        "**请求方式**：`{}`".format(method),
        "",
        "**是否需要登录**：{}".format(auth_text(op)),
        "",
        "**请求参数**",
        "",
        "路径参数：",
        "",
    ]

    path_rows = param_rows(op.get("parameters", []), schemas, "path")
    lines.append(md_table(["参数名", "类型", "是否必须", "说明"], path_rows) if path_rows else "无")
    lines.extend(["", "Query 参数：", ""])
    query_rows = param_rows(op.get("parameters", []), schemas, "query")
    lines.append(md_table(["参数名", "类型", "是否必须", "说明"], query_rows) if query_rows else "无")
    lines.append("")

    lines.extend(request_body_section(op, schemas))
    lines.extend(response_section(op, schemas))
    return "\n".join(lines)


def build_toc():
    lines = ["## 目录", ""]
    for mi, (cn, name, items) in enumerate(MODULES, 1):
        lines.append("- **{}、{}（{} 个）**".format(cn, name, len(items)))
        for si, (op_id, title) in enumerate(items, 1):
            entry = OPS[op_id]
            mark = "（免登录）" if is_public(entry["op"]) else ""
            lines.append("  - [{}.{} {}{}](#api-{}-{})".format(mi, si, title, mark, mi, si))
    lines.append("")
    return "\n".join(lines)


def build_general():
    response_rows = [
        ["`code`", "`integer`", "业务状态码，0 表示成功"],
        ["`message`", "`string`", "提示信息"],
        ["`data`", "`object / array / null`", "业务数据，具体结构见各接口的“返回数据”"],
    ]
    error_rows = [
        ["`40001`", "参数校验失败"],
        ["`40101`", "未登录或 Token 失效"],
        ["`40301`", "无权限执行该操作"],
        ["`40401`", "资源不存在"],
        ["`40901`", "业务状态冲突或重复操作"],
    ]
    page_rows = [
        ["`total`", "`integer`", "总记录数"],
        ["`pages`", "`integer`", "总页数"],
        ["`current`", "`integer`", "当前页码"],
        ["`size`", "`integer`", "每页条数"],
        ["`records`", "`array`", "当前页数据列表"],
    ]
    lines = [
        "## 通用说明",
        "",
        "### Base URL",
        "",
        "- 本地后端地址：`http://localhost:8080/api/v1`",
        "- context path：`/api/v1`",
        "- 前端经 nginx（8082）访问时，`/api/v1` 原样反向代理到后端 8080，不做路径重写。",
        "",
        "### 鉴权方式",
        "",
        "除标注为“否（游客可访问）”的接口外，其余接口均需在请求头携带 JWT：",
        "",
        "```http",
        "Authorization: Bearer <accessToken>",
        "```",
        "",
        "`accessToken` 由登录或注册接口返回，默认有效期 7 天。",
        "",
        "### 统一响应结构",
        "",
        md_table(["名称", "类型", "说明"], response_rows),
        "",
        "### 分页约定",
        "",
        "分页接口统一使用 Query 参数：",
        "",
        md_table(
            ["参数名", "类型", "是否必须", "说明"],
            [
                ["`page`", "`integer`", "否", "页码，从 1 开始，默认 `1`"],
                ["`size`", "`integer`", "否", "每页条数，默认 `20`，最大 `50`"],
            ],
        ),
        "",
        "分页返回的 `data` 结构：",
        "",
        md_table(["名称", "类型", "说明"], page_rows),
        "",
        "### 常见错误码",
        "",
        md_table(["业务码", "说明"], error_rows),
        "",
        "成功响应的 HTTP 状态码为 `200` 或 `201`；失败时返回对应 `4xx`，并同时给出上表中的业务码。",
        "",
        "### 字段约定",
        "",
        "- 金额单位为元，时间格式为 ISO-8601（`Asia/Shanghai`），例如 `2026-11-11T10:00:00+08:00`。",
        "- 路径参数中的 `{id}`、`{userId}`、`{orderId}` 等均为字符串形式的数字 ID。",
        "- 未登录可访问的接口共 8 个，已在目录中标注“免登录”。",
        "",
    ]
    return "\n".join(lines)


def build_appendix():
    item_rows = [
        ["`PENDING_REVIEW`", "待审核", "发布后命中敏感词或需要人工审核"],
        ["`ON_SALE`", "在售", "公开列表可见，买家可发起订单"],
        ["`RESERVED`", "已预订", "存在进行中的订单，暂停对其他买家可售"],
        ["`SOLD`", "已售出", "交易完成"],
        ["`OFF_SHELF`", "已下架", "卖家主动下架"],
        ["`REJECTED`", "审核驳回", "管理员驳回，卖家修改后可重新提交"],
        ["`EXPIRED`", "已过期", "发布 60 天后自动下架"],
        ["`BANNED`", "违规下架", "管理员强制下架"],
        ["`DELETED`", "已删除", "逻辑删除"],
    ]
    order_rows = [
        ["`PENDING_SELLER`", "待卖家确认", "买家下单后，等待卖家在 24 小时内处理"],
        ["`AGREED`", "已同意待交付", "卖家同意购买意向，约定交付时间地点"],
        ["`DELIVERED`", "已交付待确认", "卖家标记已交付，等待买家确认"],
        ["`COMPLETED`", "已完成", "买家确认收货，或交付 48 小时后自动完成"],
        ["`CANCELLED`", "已取消", "买家、卖家、系统或管理员取消"],
        ["`REJECTED`", "卖家拒绝", "卖家拒绝本次购买意向"],
        ["`EXPIRED`", "超时失效", "卖家 24 小时未处理，系统自动拒绝"],
        ["`DISPUTED`", "争议中", "交付后出现申诉或举报，等待管理员处理"],
    ]
    api_map_rows = [
        ["`PENDING_PAYMENT`", "`PENDING_SELLER`", "已下单，待卖家确认"],
        ["`PAID`", "`AGREED` / `DELIVERED`", "卖家已同意，待交付或已交付"],
        ["`COMPLETED`", "`COMPLETED`", "交易完成"],
        ["`CANCELLED`", "`CANCELLED` / `REJECTED` / `EXPIRED`", "取消、拒绝或超时"],
    ]
    lines = [
        "## 附录：状态取值",
        "",
        "### 商品状态（9 种）",
        "",
        md_table(["状态值", "含义", "说明"], item_rows),
        "",
        "### 订单状态（8 种）",
        "",
        md_table(["状态值", "含义", "说明"], order_rows),
        "",
        "> 说明：OpenAPI 为兼容既有前端，订单对外仍保留 4 个枚举值；数据库按上表 8 状态机存储，服务层负责映射。",
        "",
        "### 订单状态 API 枚举映射",
        "",
        md_table(["API 枚举", "数据库状态", "说明"], api_map_rows),
        "",
    ]
    return "\n".join(lines)


def main():
    global OPS
    doc = load_doc(OPENAPI)
    schemas = doc.get("components", {}).get("schemas", {})

    OPS = {}
    for path, item in doc.get("paths", {}).items():
        for method, op in item.items():
            if method in METHODS:
                OPS[op["operationId"]] = {"path": path, "method": method.upper(), "op": op}

    expected = [op_id for _, _, items in MODULES for op_id, _ in items]
    missing = [op_id for op_id in expected if op_id not in OPS]
    extra = [op_id for op_id in OPS if op_id not in expected]
    if missing or extra:
        raise SystemExit("接口映射不一致，missing={} extra={}".format(missing, extra))
    if len(expected) != 49:
        raise SystemExit("接口数量不是 49，实际 {}".format(len(expected)))

    lines = [
        "# CampusSwap 校园二手交易平台接口文档",
        "",
        "> 数据源：`outputs/openapi.json`（49 个操作、58 个 schema）",
        "> 覆盖范围：openapi.json 中全部 49 个操作",
        "",
    ]
    lines.append(build_toc())
    lines.append(build_general())

    for mi, (cn, name, items) in enumerate(MODULES, 1):
        lines.extend([
            '<a id="module-{}"></a>'.format(mi),
            "## {}、{}（{} 个）".format(cn, name, len(items)),
            "",
        ])
        for si, (op_id, title) in enumerate(items, 1):
            lines.append(render_op("{}.{}".format(mi, si), title, OPS[op_id], schemas))
            lines.extend(["", "---", ""])

    lines.append(build_appendix())

    text = "\n".join(lines)
    with open(OUTPUT, "w", encoding="utf-8") as fp:
        fp.write(text)
        if not text.endswith("\n"):
            fp.write("\n")

    print("written:", OUTPUT)
    print("operations:", len(expected))
    print("modules:", len(MODULES))
    print("lines:", text.count("\n") + 1)
    print("chars:", len(text))


if __name__ == "__main__":
    main()
