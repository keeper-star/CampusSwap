# CampusSwap 校园二手交易平台 接口文档

> 版本：v3.3（2026-12-03 全量代码对齐）
> 事实来源：后端 `src/main/java/com/campusswap/`（Controller 映射、DTO、VO、Entity、Service 实现、Mapper XML）与前端 `nginx-config/campusswap-frontend/assets/js/app.js`、`api.js` 实际读取的字段。
> 覆盖：50 个接口，均有对应后端实现（示例基于真实代码结构）；站内通知模块（第九节）已接入真实接口与 WebSocket 实时推送。
> 注意：「已实现」指接口存在且可调用，不代表行为无差异——附录 C 列出了已知的行为差异与待修项，联调 / 验收时请一并对照。

## 变更记录

### v3.3（2026-12-03）

- **商品状态机收紧**：`PATCH /commodities/{id}/status` 仅允许卖家在 `ON_SALE ↔ OFF_SHELF` 之间切换；`SOLD` 只能由确认收货/系统任务写入，`PENDING_REVIEW / REJECTED` 只能由审核流转；未传 `status` 返回参数提示（不再 NPE）。重新上架刷新 `expire_at = now + 60 天`。
- **商品过期**：审核通过写 `expire_at = now + 60 天`；新增 `ItemExpireTask` 每小时把到期商品置为 `EXPIRED` 并清理商品/我的商品/收藏缓存；商品列表与下单均校验过期。
- **商品详情可见性**：非卖家访问 `PENDING_REVIEW / REJECTED / OFF_SHELF / EXPIRED` 商品统一返回“商品不存在”。
- **编辑商品**：改为先校验后写入，状态重置 `PENDING_REVIEW` 并清空 `publishedAt / expireAt`；新增图片必须属于 `uploads/{userId}/`，图片 1~9 张，标题/描述/地点长度受限；旧图只删本人目录下的文件。
- **上传接口**：对象名改为 `uploads/{userId}/<uuid>.<ext>`，新增 5MB + `Content-Type` + 文件头魔数三重校验。
- **收藏列表**：返回 `status` 与真实 `createdAt`，分页默认 1/10，只返回 `ON_SALE / RESERVED / SOLD` 商品。
- **登录/注册**：登录改为“先学号后昵称”两次精确查询（去掉 `OR ... one()`）；连续失败 5 次锁定 15 分钟；登录成功写 `last_login_at`，登出不再写库；注册加事务与长度校验。
- **评价**：带 `@Transactional`，写前校验被评价人，同一订单同一评价人禁止重复，`tags` 为空写 `NULL`，匿名评价脱敏，评分均值 `HALF_UP` 并清用户缓存。
- **创建订单**：写入 `active_flag = 1`，捕获唯一索引冲突返回“商品已被预定”；下单前校验商品未过期。
- **通知**：删除通知改为逻辑删除（`removeById`）；`ORDER_CONFIRMED` 通知点击跳转买家订单。
- **WebSocket**：来源改为可配置白名单（`WS_ALLOWED_ORIGINS`，默认 `http://localhost:*,http://127.0.0.1:*`），支持同一账号多端在线，跨实例通过 Redis Pub/Sub 广播；封禁立即断开连接。
- **参数校验/异常**：发布商品、评价、举报、注册接口启用 `@Valid`；新增参数校验、请求体解析、缺参、约束冲突等异常的统一响应。

## 目录

- [通用说明](#通用说明)
- [一、用户模块（6 个）](#一用户模块6-个)
- [二、商品模块（11 个）](#二商品模块11-个)
- [三、订单模块（8 个）](#三订单模块8-个)
- [四、会话与消息模块（6 个）](#四会话与消息模块6-个)
- [五、评价模块（4 个）](#五评价模块4-个)
- [六、文件上传模块（1 个）](#六文件上传模块1-个)
- [七、举报模块（2 个）](#七举报模块2-个)
- [八、管理模块（7 个）](#八管理模块7-个)
- [九、站内通知模块（5 个，已实现）](#九站内通知模块5-个已实现)
- [附录 A：状态枚举与前后端映射](#附录-a状态枚举与前后端映射)
- [附录 B：订单状态机与时序](#附录-b订单状态机与时序)
- [附录 C：遗留问题（代码 bug）](#附录-c遗留问题代码-bug)

## 通用说明

### 1. 环境与 Base URL

| 项目 | 值 |
| --- | --- |
| 后端服务 | `http://localhost:8080` |
| context-path | `/api/v1` |
| 前端访问入口 | nginx `http://localhost:8082`，`/api` 反向代理到后端 8080，路径不重写 |
| 前端 API 前缀 | `api.js` 中 `apiBase = '/api/v1'` |

本文所有接口的「请求路径」均已包含 `/api/v1` 前缀，可直接拼接域名调用。

### 2. 鉴权

登录/注册成功后返回 `token`，后续请求需放入请求头：

```http
Authorization: Bearer <token>
```

- token 为 JWT（HMAC 签名，携带 `userId` 与 `jti`），签名密钥由环境变量 `JWT_SECRET` 注入（≥ 32 字节，不入库）。服务端验签后还需查 Redis 白名单 `login:jwt:<jti>` 确认未登出、未被封禁；白名单有效期 60 分钟，每次请求自动续期，JWT 的 `expire-days: 7` 仅为硬上限。登出或封禁会立即删除白名单使令牌失效。
- 匿名可调用的接口按「路径 + HTTP 方法」判定：`POST /auth/register`、`POST /auth/login`，以及 `GET /categories`、`GET /commodities`、`GET /commodities/{id}`、`GET /commodities/{id}/reviews`、`GET /users/{userId}`、`GET /users/{userId}/reviews`。**同一路径的写操作（如 `POST /commodities`、`PUT/DELETE /commodities/{id}`）一律需要登录**，未登录返回 HTTP 401。
- `/user/me`、`/users/me/**`、`/users/me/commodities`、`/users/me/favorites`、所有写操作与订单接口均需登录。
- `GET /commodities/{id}` 允许匿名；若携带 token，会额外返回当前用户的 `favorited`。

### 3. 统一响应结构

所有业务响应（含失败）均为：

```json
{
  "success": true,
  "errorMsg": null,
  "data": {},
  "total": null
}
```

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | `true` 成功；`false` 失败 |
| errorMsg | string | 失败文案；成功时为 `null` |
| data | object / array / null | 业务数据；无返回数据时为 `null` |
| total | integer / null | 分页总条数；非分页接口为 `null` |

### 4. HTTP 状态码与异常行为（实测）

| 场景 | HTTP 状态 | 响应体 |
| --- | --- | --- |
| 业务成功 | 200 | 标准 Result，`success: true` |
| 业务失败 | 200 | 标准 Result，`success: false` + `errorMsg` |
| 未登录访问受保护接口 | 401 | `{"success":false,"errorMsg":"请先登录","data":null,"total":null}` |
| 缺少必填 Query 参数 | 200 | `{"success":false,"errorMsg":"缺少必填参数: xxx",...}` |
| `@Valid` 参数校验失败 | 200 | `{"success":false,"errorMsg":"<字段提示>",...}`，多个错误用「；」拼接 |
| 请求体 JSON 解析失败 / 缺请求体 | 200 | `{"success":false,"errorMsg":"请求体格式错误",...}` |
| 数据库唯一索引/约束冲突 | 200 | `{"success":false,"errorMsg":"数据冲突，请稍后重试",...}` |
| 路径不存在 / 方法不支持 | 404 / 405 | Spring Boot 默认错误体，无 `success` 字段 |
| 参数类型不匹配 | 200 | `{"success":false,"errorMsg":"参数类型错误: 参数名",...}` |
| 未捕获运行时异常 | 200 | `{"success":false,"errorMsg":"服务器异常",...}` |

> 前端 `api.js` 遇到无 `success` 字段的响应会提示「接口响应格式不正确」或「接口异常（HTTP 4xx）」，因此标注为「必填」的参数必须传齐。

### 5. 分页与排序

- Query 参数固定为 `page`（从 1 开始）与 `size`；`/users/me/commodities` 与 `/users/me/favorites` 的默认值为 `page=1`、`size=10`。
- 分页接口的 `data` 是**当前页数组**，`total` 在**响应顶层**，不是 `{records, total}` 包装。
- 商品列表、我的商品、收藏列表的 `total` 均为 PageHelper 统计的真实总数。
- 商品列表排序：`sort = price_asc` 价格升序、`price_desc` 价格降序、`hot` 按浏览量降序，其它值按创建时间倒序。

### 6. 字段与类型约定

- 字段名统一 camelCase，与 Java 属性一致。
- 时间字段为无时区 ISO 字符串，如 `2026-11-23T15:16:42`。
- `price`、`originalPrice` 为 JSON 数字（`BigDecimal`），如 `2199.00`。
- ID 为 JSON 数字，不是字符串。
- 图片字段中的地址均为阿里云 OSS 公网 URL。

### 7. 接口总览

| 编号 | 模块 | 方法 | 路径 | 状态 |
| --- | --- | --- | --- | --- |
| 1.1 | 用户 | POST | `/api/v1/auth/login` | 已实现 |
| 1.2 | 用户 | POST | `/api/v1/auth/register` | 已实现 |
| 1.3 | 用户 | POST | `/api/v1/auth/logout` | 已实现 |
| 1.4 | 用户 | GET | `/api/v1/user/me` | 已实现 |
| 1.5 | 用户 | PUT | `/api/v1/user/me` | 已实现 |
| 1.6 | 用户 | GET | `/api/v1/users/{userId}` | 已实现 |
| 2.1 | 商品 | GET | `/api/v1/categories` | 已实现 |
| 2.2 | 商品 | GET | `/api/v1/commodities` | 已实现 |
| 2.3 | 商品 | GET | `/api/v1/commodities/{id}` | 已实现 |
| 2.4 | 商品 | POST | `/api/v1/commodities` | 已实现 |
| 2.5 | 商品 | PUT | `/api/v1/commodities/{id}` | 已实现 |
| 2.6 | 商品 | PATCH | `/api/v1/commodities/{id}/status` | 已实现 |
| 2.7 | 商品 | DELETE | `/api/v1/commodities/{id}` | 已实现 |
| 2.8 | 商品 | GET | `/api/v1/users/me/commodities` | 已实现 |
| 2.9 | 商品 | POST | `/api/v1/commodities/{commodityId}/favorite` | 已实现 |
| 2.10 | 商品 | DELETE | `/api/v1/commodities/{commodityId}/favorite` | 已实现 |
| 2.11 | 商品 | GET | `/api/v1/users/me/favorites` | 已实现 |
| 3.1 | 订单 | POST | `/api/v1/orders` | 已实现 |
| 3.2 | 订单 | GET | `/api/v1/orders` | 已实现 |
| 3.3 | 订单 | GET | `/api/v1/orders/{orderId}` | 已实现 |
| 3.4 | 订单 | POST | `/api/v1/orders/{orderId}/pay` | 已实现 |
| 3.5 | 订单 | POST | `/api/v1/orders/{orderId}/cancel` | 已实现 |
| 3.6 | 订单 | POST | `/api/v1/orders/{orderId}/confirm` | 已实现 |
| 3.7 | 订单 | POST | `/api/v1/orders/{orderId}/ship` | 已实现 |
| 3.8 | 订单 | POST | `/api/v1/orders/{orderId}/reject` | 已实现 |
| 4.1 | 会话 | POST | `/api/v1/conversations` | 已实现 |
| 4.2 | 会话 | GET | `/api/v1/conversations` | 已实现 |
| 4.3 | 会话 | GET | `/api/v1/conversations/{conversationId}` | 已实现 |
| 4.4 | 会话 | GET | `/api/v1/conversations/{conversationId}/messages` | 已实现 |
| 4.5 | 会话 | POST | `/api/v1/conversations/{conversationId}/messages` | 已实现 |
| 4.6 | 会话 | POST | `/api/v1/conversations/{conversationId}/read` | 已实现 |
| 5.1 | 评价 | POST | `/api/v1/orders/{orderId}/reviews` | 已实现 |
| 5.2 | 评价 | GET | `/api/v1/orders/{orderId}/reviews` | 已实现 |
| 5.3 | 评价 | GET | `/api/v1/commodities/{commodityId}/reviews` | 已实现 |
| 5.4 | 评价 | GET | `/api/v1/users/{userId}/reviews` | 已实现 |
| 6.1 | 文件 | POST | `/api/v1/files/images` | 已实现 |
| 7.1 | 举报 | POST | `/api/v1/reports` | 已实现 |
| 7.2 | 举报 | GET | `/api/v1/reports` | 已实现 |
| 8.1 | 管理 | GET | `/api/v1/admin/commodities/pending` | 已实现 |
| 8.2 | 管理 | POST | `/api/v1/admin/commodities/{id}/audit` | 已实现 |
| 8.3 | 管理 | GET | `/api/v1/admin/reports` | 已实现 |
| 8.4 | 管理 | POST | `/api/v1/admin/reports/{id}/handle` | 已实现 |
| 8.5 | 管理 | GET | `/api/v1/admin/users` | 已实现 |
| 8.6 | 管理 | POST | `/api/v1/admin/users/{id}/ban` | 已实现 |
| 8.7 | 管理 | POST | `/api/v1/admin/users/{id}/unban` | 已实现 |
| 9.1 | 通知 | GET | `/api/v1/notifications` | 已实现 |
| 9.2 | 通知 | GET | `/api/v1/notifications/unread-count` | 已实现 |
| 9.3 | 通知 | POST | `/api/v1/notifications/{notificationId}/read` | 已实现 |
| 9.4 | 通知 | POST | `/api/v1/notifications/read-all` | 已实现 |
| 9.5 | 通知 | DELETE | `/api/v1/notifications/{notificationId}` | 已实现 |

## 一、用户模块（6 个）

### 1.1 用户登录

用学号或昵称加密码登录，成功后返回 token 与用户资料。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/auth/login`

**请求参数**

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| studentNo | string | 否 | 学号；与 nickname 至少填一项。前端把登录框输入同时填入该字段 |
| nickname | string | 否 | 昵称；与 studentNo 至少填一项，任一匹配即可 |
| passwordHash | string | 是 | 登录密码原文（字段名沿用历史命名）；后端用 BCrypt 与 `user.password_hash` 校验，不做明文比对 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZXhwIjoxNzY0MDAwMDAwMCwianRpIjoiOGY3YjFjMmQifQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c",
    "id": 1,
    "studentNo": "2023010101",
    "nickname": "小满",
    "avatarUrl": "",
    "phone": "13800000000",
    "campus": "紫金港校区",
    "bio": "大三，出闲置回血",
    "creditScore": 100,
    "createdAt": "2026-11-11T09:30:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否登录成功 |
| errorMsg | string | 失败文案，成功为 `null` |
| data.token | string | 登录凭证，放入 `Authorization: Bearer <token>` |
| data.id | integer | 用户 ID |
| data.studentNo | string | 学号 |
| data.nickname | string | 昵称 |
| data.avatarUrl | string | 头像地址，可能为空串 |
| data.phone | string | 手机号 |
| data.campus | string | 校区 |
| data.bio | string | 个人简介 |
| data.creditScore | integer | 信用分，初始 100 |
| data.createdAt | string | 注册时间（无时区 ISO） |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 昵称或学号不能为空 | `studentNo` 与 `nickname` 都为空 |
| false | 用户不存在,请先注册账号 | 两个条件均查不到用户 |
| false | 密码错误,请重新输入 | 密码与库中不一致（累计失败次数 +1） |
| false | 密码错误次数过多，账号已锁定，请 15 分钟后再试 | `locked_until > now`，处于锁定窗口内 |
| false | 密码错误次数过多，账号锁定 15 分钟 | 本次失败使连续失败次数达到 5 次，写入锁定时间 |
| false | 账号已被封禁，请联系管理员 | `status = BANNED` |
| false | 账号已注销 | `status = DELETED` |
| false | 学号长度不能超过 20 位 / 昵称长度不能超过 20 个字符 / 密码长度不合法 | 字段超长，被 `@Valid` 拦截 |

**备注**

- 先查 Redis（`login:user:nick:<昵称>`、`login:user:no:<学号>`），未命中再查 `user` 表：**先按学号精确查询，未命中再按昵称查询**（不再使用 `OR ... one()`，避免多结果抛异常）。
- 密码使用 BCrypt 校验：注册时即以 BCrypt 哈希写入 `password_hash`；历史上遗留的明文账号在首次成功登录时会透明升级为 BCrypt。
- 密码校验通过后，会**以数据库记录为准**检查 `status`：`BANNED` / `DELETED` 拒绝登录（Redis 用户缓存可能仍是封禁前的 `ACTIVE`，不能用缓存判断）。封禁时后端还会撤销该用户全部 JWT 白名单并断开在线 WebSocket，实现即时下线。
- **连续登录失败 5 次锁定 15 分钟**：失败时 `login_fail_count` 原子递增，达到阈值写入 `locked_until = now + 15min` 并把计数归零；登录成功时清空失败计数与锁定时间，同时写入 `last_login_at`。
- 登录成功后先失效旧缓存，再缓存数据库中的最新用户对象（避免昵称/学号索引指向旧数据）。
- 响应中的 `token` 为 JWT 三段式字符串（`header.payload.signature`）；payload 里的 `jti` 是 32 位 hex，仅作为白名单键名，**不是登录 token 本身**。上文示例为结构示意，非有效签名。
- 登出（1.3）只删除 Redis 用户缓存与 JWT 白名单，**不再写库更新最后登录时间**。

### 1.2 用户注册

创建账号并直接返回登录 token（注册即登录）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/auth/register`

**请求参数**

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| studentNo | string | 是 | 学号，全局唯一；≤20 位；前端作为「用户名」 |
| nickname | string | 是 | 昵称，全局唯一；≤20 个字符 |
| phone | string | 否 | 手机号 |
| passwordHash | string | 是 | 注册密码原文，长度 8~32；后端用 BCrypt 加密后写入 `password_hash`，不会明文入库 |
| campus | string | 否 | 校区 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxNSIsImV4cCI6MTc2NDAwMDAwMDAsImp0aSI6IjliMWQyZjdhNWU2YzRhM2I4In0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c",
    "id": 15,
    "studentNo": "2023010115",
    "nickname": "新同学",
    "avatarUrl": "",
    "phone": "13900000000",
    "campus": "紫金港校区",
    "bio": null,
    "creditScore": 100,
    "createdAt": "2026-11-23T10:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data | object | 与 1.1 的登录返回结构完全一致（`UserRegisterVO extends UserLoginVO`） |
| data.token | string | 新账号的登录凭证 |
| data.id | integer | 新用户 ID |
| data.studentNo | string | 学号 |
| data.nickname | string | 昵称 |
| data.avatarUrl | string | 头像，新用户为空串 |
| data.phone | string | 手机号 |
| data.campus | string | 校区 |
| data.bio | string | 简介，新用户为 `null` |
| data.creditScore | integer | 信用分 100 |
| data.createdAt | string | 注册时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 学号已被注册 | `student_no` 已存在 |
| false | 昵称已被使用 | `nickname` 已存在 |
| false | 学号、昵称、密码不能为空 | 三个必填字段任一为空（`@Valid` 也会先行拦截并返回下面三条具体文案） |
| false | 学号不能为空 / 昵称不能为空 / 密码不能为空 | `@Valid` 校验失败 |
| false | 学号长度不能超过 20 位 / 昵称长度不能超过 20 个字符 / 密码长度需为 8~32 位 | 长度不合法 |

**备注**

- 注册方法带 `@Transactional`，写用户与后续缓存步骤出现异常会整体回滚。
- 不校验手机号格式，不校验邮箱验证码；`email` 字段未使用。
- 注册成功后同时写入 Redis 用户缓存与 token。

### 1.3 退出登录

删除 Redis 中的 token 与用户缓存，关闭线程上下文。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/auth/logout`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 未登录,无法登出 | token 已失效，上下文中无 token |

**备注**

- 调用后前端应清除本地 `cs_token` 与 `cs_user`。

### 1.4 获取当前登录用户信息

读取当前 token 对应用户的资料。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/user/me`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": null,
    "id": 1,
    "studentNo": "2023010101",
    "nickname": "小满",
    "avatarUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/7f3c1a2b.jpg",
    "phone": "13800000000",
    "campus": "紫金港校区",
    "bio": "大三，出闲置回血",
    "creditScore": 100,
    "createdAt": "2026-11-11T09:30:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.token | null | `UserInfoVo` 继承登录 VO，但该接口不回填 token |
| data.id | integer | 用户 ID |
| data.studentNo | string | 学号 |
| data.nickname | string | 昵称 |
| data.avatarUrl | string | 头像地址 |
| data.phone | string | 手机号 |
| data.campus | string | 校区 |
| data.bio | string | 简介 |
| data.creditScore | integer | 信用分 |
| data.createdAt | string | 注册时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 用户不存在 | 库与缓存均查不到 |

**备注**

- 优先读 Redis `login:user:<id>`，未命中回查数据库并回填缓存。

### 1.5 修改个人资料

修改昵称、头像、简介、校区，返回更新后的完整资料。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`PUT`

**请求路径**：`/api/v1/user/me`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| nickname | string | 是 | 新昵称，不能为空且不能与他人重复 |
| avatar | string | 否 | 新头像 URL（字段名是 `avatar`，不是 `avatarUrl`） |
| bio | string | 否 | 个人简介 |
| campus | string | 否 | 校区 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": null,
    "id": 1,
    "studentNo": "2023010101",
    "nickname": "小满同学",
    "avatarUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/avatar.jpg",
    "phone": "13800000000",
    "campus": "紫金港校区",
    "bio": "计算机大三",
    "creditScore": 100,
    "createdAt": "2026-11-11T09:30:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data | object | `UpdateUserInfoVo`，字段同 1.4 |
| data.token | null | 不回填 |
| data.id | integer | 用户 ID |
| data.studentNo | string | 学号 |
| data.nickname | string | 更新后的昵称 |
| data.avatarUrl | string | 由请求体 `avatar` 写入后回显 |
| data.phone | string | 手机号 |
| data.campus | string | 校区 |
| data.bio | string | 简介 |
| data.creditScore | integer | 信用分 |
| data.createdAt | string | 注册时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 用户不存在 | 当前用户查不到 |
| false | 昵称不能为空 | `nickname` 为空或空串 |
| false | 昵称已存在 | 新昵称被其他用户占用 |
| false | 修改失败 | 数据库更新 0 行 |

**备注**

- 请求字段 `avatar` 与响应字段 `avatarUrl` 名称不同，前端已做兼容读取。
- 事务提交后清理旧昵称、旧学号对应的 Redis 键。

**注意**

- **D 命名不一致**：请求体字段为 `avatar`，响应字段为 `avatarUrl`；前端 `api.js` 已将 `avatarUrl` 归一化为 `avatar` 后使用。

### 1.6 查看他人公开主页

查看指定用户的公开资料。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/users/{userId}`

**请求参数**

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| userId | integer | 是 | 目标用户 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": null,
    "id": 1,
    "studentNo": "2023010101",
    "nickname": "小满",
    "avatarUrl": "",
    "phone": "13800000000",
    "campus": "紫金港校区",
    "bio": "大三，出闲置回血",
    "creditScore": 100,
    "createdAt": "2026-11-11T09:30:00",
    "onSaleCount": 3,
    "soldCount": 5
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data | object | `OtherUserInfoVo`，直接拷贝 User 实体 |
| data.token | null | 继承字段，本接口不回填 |
| data.id | integer | 用户 ID |
| data.studentNo | string | 学号（当前未脱敏） |
| data.nickname | string | 昵称 |
| data.avatarUrl | string | 头像 |
| data.phone | string | 手机号（当前未脱敏） |
| data.campus | string | 校区 |
| data.bio | string | 简介 |
| data.creditScore | integer | 信用分 |
| data.createdAt | string | 注册时间 |
| data.onSaleCount | integer | 该用户作为卖家在售中的商品数（实时统计） |
| data.soldCount | integer | 该用户作为卖家状态为 `COMPLETED` 的订单数（实时统计） |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 用户不存在 | 用户 ID 查不到 |

**备注**

- 白名单接口，无需登录。
- **不返回** `onSaleCount`、`soldCount`，但前端个人中心与卖家卡片读取这两个字段，当前显示 `—`（见附录 C）。

**注意**

- `onSaleCount`、`soldCount` 均为**按该用户作为卖家**实时统计的数值，不是数据库冗余字段。
- **D 隐私字段**：`studentNo`、`phone` 原样返回，未脱敏。

## 二、商品模块（11 个）

### 2.1 获取商品分类列表

返回所有启用状态的商品分类（平表结构，无 children 嵌套）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/categories`

**请求参数**

无（无需登录）。

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 1,
      "name": "数码电子",
      "parentId": 0,
      "level": 1,
      "iconUrl": "📱",
      "sort": 1,
      "status": "ENABLED",
      "itemCount": 12
    },
    {
      "id": 2,
      "name": "手机",
      "parentId": 1,
      "level": 2,
      "iconUrl": "📱",
      "sort": 2,
      "status": "ENABLED",
      "itemCount": 8
    }
  ],
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 分类 ID |
| data[].name | string | 分类名称，如「手机」 |
| data[].parentId | integer | 父分类 ID，顶级为 0 |
| data[].level | integer | 层级：1 顶级 / 2 二级 |
| data[].iconUrl | string | 图标 URL 或 emoji |
| data[].sort | integer | 排序值，升序展示 |
| data[].status | string | `ENABLED` / `DISABLED`，本接口只返回 `ENABLED` |
| data[].itemCount | integer | 数据库冗余统计值，非实时计算 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 服务器异常 | Redis 不可用等运行时异常 |

**备注**

- 结果缓存于 Redis `category:`，有效期 30 分钟。
- 前端按 `parentId` 自行分组为一级/二级分类，接口不返回 `children` 字段。

### 2.2 商品列表与搜索

按关键词、分类、价格、成色、校区、交易方式筛选，分页返回在售商品。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/commodities`

**请求参数**

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| keyword | string | 否 | 模糊匹配标题或描述 |
| categoryId | string | 否 | 分类 ID，同时匹配该分类及其子分类 |
| minPrice | number | 否 | 最低价，SQL 为严格大于 |
| maxPrice | number | 否 | 最高价，SQL 为小于等于 |
| condition | string | 否 | 成色：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR` |
| campus | string | 否 | 校区，精确匹配 |
| tradeMode | string | 否 | `MEETUP` / `DELIVERY` |
| sort | string | 否 | `price_asc` / `price_desc` / `hot`，其它值按创建时间倒序 |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 否 | 每页条数，默认 12 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 101,
      "sellerId": 1,
      "sellerNickname": "小满",
      "avatarUrl": "",
      "categoryName": null,
      "activeOrderId": null,
      "categoryId": 2,
      "title": "九成新 iPad Air 5 64G 深空灰",
      "description": "自用一年，无磕碰，配件齐全，可当面验机。",
      "price": 2199.00,
      "originalPrice": 4399.00,
      "condition": "LIKE_NEW",
      "tradeMode": "MEETUP",
      "location": "东门快递点",
      "campus": "紫金港校区",
      "status": "ON_SALE",
      "images": [
        "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
        "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a2.jpg"
      ],
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "viewCount": 128,
      "favoriteCount": 6,
      "favorited": null,
      "reportCount": 0,
      "violationCount": 0,
      "rejectReason": null,
      "publishedAt": "2026-11-11T10:00:00",
      "expireAt": "2027-01-10T10:00:00",
      "soldAt": null,
      "deleted": false,
      "createdAt": "2026-11-11T10:00:00",
      "updatedAt": "2026-11-11T10:00:00"
    },
    {
      "id": 102,
      "sellerId": 3,
      "sellerNickname": "阿泽",
      "avatarUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/u3.jpg",
      "categoryName": null,
      "activeOrderId": null,
      "categoryId": 2,
      "title": "小米 13 12+256 黑色",
      "description": "毕业出，屏幕无划痕，附原装充电器。",
      "price": 1599.00,
      "originalPrice": 3999.00,
      "condition": "GOOD",
      "tradeMode": "DELIVERY",
      "location": "紫金港校区 3 号宿舍楼",
      "campus": "紫金港校区",
      "status": "ON_SALE",
      "images": [
        "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/b1.jpg"
      ],
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/b1.jpg",
      "viewCount": 76,
      "favoriteCount": 2,
      "favorited": null,
      "reportCount": 0,
      "violationCount": 0,
      "rejectReason": null,
      "publishedAt": "2026-11-12T14:20:00",
      "expireAt": "2027-01-11T14:20:00",
      "soldAt": null,
      "deleted": false,
      "createdAt": "2026-11-12T14:20:00",
      "updatedAt": "2026-11-12T14:20:00"
    }
  ],
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 商品 ID |
| data[].sellerId | integer | 卖家用户 ID |
| data[].sellerNickname | string | 卖家昵称（批量 join user 表填充） |
| data[].avatarUrl | string | 卖家头像（批量 join user 表填充） |
| data[].categoryName | null | 字段存在，但列表接口不填充，恒为 `null` |
| data[].activeOrderId | null | 字段存在，但列表接口不填充，恒为 `null` |
| data[].categoryId | integer | 分类 ID |
| data[].title | string | 标题 |
| data[].description | string | 描述 |
| data[].price | number | 售价 |
| data[].originalPrice | number | 原价，可为 `null` |
| data[].condition | string | 成色枚举 |
| data[].tradeMode | string | 交付方式 |
| data[].location | string | 交付地点文本 |
| data[].campus | string | 校区 |
| data[].status | string | 本接口固定 `ON_SALE` |
| data[].images | string[] | 图片地址数组，按 sort 升序 |
| data[].coverUrl | string | 封面图，为空时取首图 |
| data[].viewCount | integer | 浏览量 |
| data[].favoriteCount | integer | 收藏数 |
| data[].favorited | null | 列表接口不填充，恒为 `null` |
| data[].reportCount | integer | 被举报次数 |
| data[].violationCount | integer | 违规次数 |
| data[].rejectReason | string | 审核驳回/下架原因 |
| data[].publishedAt | string | 首次上架时间 |
| data[].expireAt | string | 过期时间（审核通过/重新上架后 60 天；到期由定时任务下架） |
| data[].soldAt | string | 售出时间 |
| data[].deleted | boolean | 逻辑删除标记，列表恒为 `false` |
| data[].createdAt | string | 创建时间 |
| data[].updatedAt | string | 更新时间 |
| total | integer | 满足条件的总条数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 服务器异常 | 数据库或缓存异常 |

**备注**

- 只返回 `deleted = 0 AND status = 'ON_SALE' AND (expire_at IS NULL OR expire_at > now())` 的商品（已过期但定时任务尚未处理时也不会出现在列表里）。
- 图片与卖家信息均为批量查询，无 N+1 问题。
- `condition` 字段在 SQL 中已加反引号，成色筛选可正常执行。
- 列表结果由 PageHelper 分页，`total` 为真实总数。

### 2.3 商品详情

返回单个商品详情，带图片、卖家信息与当前用户收藏状态。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/commodities/{id}`

**请求参数**

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 商品 ID |

Header（可选）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 否 | 携带时计算 `favorited` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 101,
    "sellerId": 1,
    "sellerNickname": "小满",
    "avatarUrl": "",
    "categoryName": "手机",
    "activeOrderId": null,
    "categoryId": 2,
    "title": "九成新 iPad Air 5 64G 深空灰",
    "description": "自用一年，无磕碰，配件齐全，可当面验机。",
    "price": 2199.00,
    "originalPrice": 4399.00,
    "condition": "LIKE_NEW",
    "tradeMode": "MEETUP",
    "location": "东门快递点",
    "campus": "紫金港校区",
    "status": "ON_SALE",
    "images": [
      "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a2.jpg"
    ],
    "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
    "viewCount": 128,
    "favoriteCount": 6,
    "favorited": true,
    "reportCount": 0,
    "violationCount": 0,
    "rejectReason": null,
    "publishedAt": "2026-11-11T10:00:00",
    "expireAt": "2027-01-10T10:00:00",
    "soldAt": null,
    "deleted": false,
    "createdAt": "2026-11-11T10:00:00",
    "updatedAt": "2026-11-11T10:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 商品 ID |
| data.sellerId | integer | 卖家用户 ID |
| data.avatarUrl | string | 卖家头像 |
| data.sellerNickname | string | 卖家昵称 |
| data.categoryName | string | 分类名称，按 `categoryId` 实时查询填充（不写缓存） |
| data.activeOrderId | integer | 该商品当前进行中订单 ID，无则为 `null`（实时查询，不写缓存） |
| data.categoryId | integer | 分类 ID |
| data.title | string | 标题 |
| data.description | string | 描述 |
| data.price | number | 售价 |
| data.originalPrice | number | 原价 |
| data.condition | string | 成色 |
| data.tradeMode | string | 交付方式 |
| data.location | string | 交付地点 |
| data.campus | string | 校区 |
| data.status | string | 商品状态 |
| data.images | string[] | 商品图片数组 |
| data.coverUrl | string | 封面图 |
| data.viewCount | integer | 浏览量 |
| data.favoriteCount | integer | 收藏数 |
| data.favorited | boolean | 当前用户是否已收藏；匿名请求为 `false` |
| data.reportCount | integer | 被举报次数 |
| data.violationCount | integer | 违规次数 |
| data.rejectReason | string | 审核驳回/下架原因 |
| data.publishedAt | string | 首次上架时间 |
| data.expireAt | string | 过期时间 |
| data.soldAt | string | 售出时间 |
| data.deleted | boolean | 逻辑删除标记，正常为 `false` |
| data.createdAt | string | 创建时间 |
| data.updatedAt | string | 更新时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 商品不存在 | 商品不存在、`deleted = 1`，或**当前用户不是卖家且商品状态不是 `ON_SALE / RESERVED / SOLD`** |

**备注**

- 白名单接口，可匿名访问。
- 缓存：Redis `commodity:<id>`，30 分钟；收藏、编辑、删除、上下架、过期下架会主动清理。
- **可见性**：卖家本人可查看自己任意状态的商品（含待审核、驳回）；其他用户与匿名请求只能看到 `ON_SALE / RESERVED / SOLD`，其余状态统一返回“商品不存在”，避免按 id 探测待审核/驳回商品及驳回原因。
- `categoryName`、`activeOrderId` 是 `Item` 上 `@TableField(exist=false)` 的字段，**商品详情缓存中不包含这两个值**，每次请求实时查询后填充，避免订单状态变化导致缓存不一致。

### 2.4 发布商品

发布二手商品，写入商品表与图片表。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/commodities`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| title | string | 是 | 标题 |
| description | string | 是 | 描述 |
| price | number | 是 | 售价 |
| originalPrice | number | 否 | 原价 |
| categoryId | string | 是 | 分类 ID（字符串传参，后端转 Long 并校验存在） |
| condition | string | 是 | 成色枚举 |
| campus | string | 否 | 校区 |
| tradeMode | string | 是 | `MEETUP` / `DELIVERY` |
| location | string | 否 | 交付地点 |
| images | string[] | 是 | 图片 URL 数组，至少 1 张，首张为封面 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 110,
    "sellerId": 1,
    "sellerNickname": "小满",
    "categoryId": 2,
    "categoryName": "手机",
    "title": "九成新 iPad Air 5 64G 深空灰",
    "description": "自用一年，无磕碰，配件齐全，可当面验机。",
    "price": 2199.00,
    "originalPrice": 4399.00,
    "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
    "condition": "LIKE_NEW",
    "tradeMode": "MEETUP",
    "location": "东门快递点",
    "campus": "紫金港校区",
    "status": null,
    "images": [
      "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a2.jpg"
    ],
    "viewCount": 0,
    "favorited": false,
    "favoriteCount": 0,
    "publishedAt": null,
    "createdAt": null,
    "updatedAt": null
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 新建商品的真实 ID（`item.getId()` 回填） |
| data.sellerId | integer | 当前用户 ID |
| data.sellerNickname | string | 当前用户昵称 |
| data.categoryId | integer | 分类 ID |
| data.categoryName | string | 分类名称 |
| data.title | string | 标题 |
| data.description | string | 描述 |
| data.price | number | 售价 |
| data.originalPrice | number | 原价 |
| data.coverUrl | string | 首图地址 |
| data.condition | string | 成色 |
| data.tradeMode | string | 交付方式 |
| data.location | string | 交付地点 |
| data.campus | string | 校区 |
| data.status | null | 未赋值 |
| data.images | string[] | 回显提交的图片数组 |
| data.viewCount | integer | 固定 0 |
| data.favorited | boolean | 固定 `false` |
| data.favoriteCount | integer | 固定 0 |
| data.publishedAt | null | 未赋值 |
| data.createdAt | null | 未赋值 |
| data.updatedAt | null | 未赋值 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 至少上传一张图片 | `images` 为空（`@Valid` 与 service 双重校验） |
| false | 请上传商品封面 | `images[0]` 为空串 |
| false | 请选择商品分类 | `categoryId` 为空或分类不存在 |
| false | 商品分类格式错误 | `categoryId` 不是数字 |
| false | 商品标题不能为空 / 售价不能为空 / 请选择商品分类 | `@Valid` 必填校验失败 |
| false | 商品标题不能超过 40 个字符 / 商品描述不能超过 1000 个字符 | `@Valid` 长度校验失败 |
| false | 最多上传 9 张图片 | `images.size() > 9` |
| false | 请求体格式错误 | JSON 无法解析（`HttpMessageNotReadableException`） |

**备注**

- 商品落库后状态为 `PENDING_REVIEW`（先审后发），需管理员审核通过（§8.2）才置 `ON_SALE` 上架展示；审核通过时写入 `publishedAt = now`、`expireAt = now + 60 天`。
- 图片必须通过 §6.1 上传，地址形如 `https://<bucket>.<endpoint>/uploads/{userId}/<uuid>.<ext>`。
- 事务提交后清理「我的商品」缓存；因商品尚未上架，不写入商品详情缓存（审核通过后由 8.2 写入）。
- 响应 `id` 为真实商品 ID。

**注意**

- 发布成功后 `data.id` 为真实商品 ID，前端可直接跳转 `#/item/{id}`；`status`、`publishedAt`、`createdAt`、`updatedAt` 仍未回填，为 `null`（数据库已落库 `PENDING_REVIEW`）。

### 2.5 编辑商品

卖家修改自己发布的商品，图片全量替换。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`PUT`

**请求路径**：`/api/v1/commodities/{id}`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 商品 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| title | string | 否 | 标题，为空则不更新；最长 40 字符 |
| description | string | 否 | 描述，最长 1000 字符 |
| price | number | 否 | 售价 |
| originalPrice | number | 否 | 原价 |
| categoryId | string | 否 | 分类 ID |
| condition | string | 否 | 成色 |
| campus | string | 否 | 校区 |
| tradeMode | string | 否 | 交付方式 |
| location | string | 否 | 交付地点，最长 100 字符 |
| images | string[] | 是 | 新图片数组，1~9 张，全量替换旧图；新增图片必须是当前用户上传目录 `uploads/{userId}/` 下的文件，沿用旧图不校验 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 101,
    "title": "九成新 iPad Air 5 64G 深空灰（可小刀）",
    "tradeMode": "MEETUP",
    "images": null,
    "updatedAt": "2026-11-23T11:20:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 商品 ID |
| data.title | string | 更新后的标题 |
| data.tradeMode | string | 交付方式 |
| data.images | null | **未填充，恒为 `null`** |
| data.updatedAt | string | 更新时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | 商品 ID 查不到 |
| false | 无权限更新 | 当前用户不是卖家 |
| false | 商品交易中或已售出，暂不能编辑 | 商品状态为 `RESERVED` / `SOLD` |
| false | 至少上传一张图片 | `images` 为空 |
| false | 最多上传 9 张图片 | `images.size() > 9` |
| false | 商品标题不能超过 40 个字符 / 商品描述不能超过 1000 个字符 / 交付地点不能超过 100 个字符 | 字段超长 |
| false | 图片地址不能为空 | `images` 中存在空字符串 |
| false | 图片地址不合法，请重新上传 | 新增图片不属于 `uploads/{userId}/` 目录 |

**备注**

- 支持**部分字段更新**：未传或传空串的字段不会写入；该接口不做 DTO 全量校验，必填与长度由 service 校验兜底。
- **所有校验都在写库之前完成**，校验失败不会产生任何写入，也不会删除旧图。
- **编辑成功后商品状态重置为 `PENDING_REVIEW`（重新审核）**，同时清空 `publishedAt` / `expireAt`；审核通过（8.2）后才重新上架并写入新的过期时间。
- 事务提交后只删除“本次编辑移除、且属于本人上传目录”的旧 OSS 图片；历史 `uploads/` 目录下无归属的旧图跳过不删。
- 清理 `commodity:<id>` 与我的商品列表缓存。
- 响应 VO 只回显 5 个字段，前端编辑后不使用该响应渲染详情。

### 2.6 修改商品上下架状态

卖家切换商品为在售、下架或已售出。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`PATCH`

**请求路径**：`/api/v1/commodities/{id}/status`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 商品 ID |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| status | string | 是 | 仅允许 `ON_SALE` / `OFF_SHELF`（`SOLD`、`PENDING_REVIEW`、`RESERVED` 等由系统流转） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否更新成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | 商品 ID 查不到 |
| false | 无权限更新状态 | 当前用户不是卖家 |
| false | 状态值不能为空 | 未传 `status`（Controller 拦截） |
| false | 状态值无效，仅支持 ON_SALE / OFF_SHELF | 传入 `SOLD` 或其它值 |
| false | 当前状态不允许上下架操作 | 商品当前状态不是 `ON_SALE` / `OFF_SHELF`（如待审核、交易中、已售出、已驳回） |

**备注**

- `status` 必须放在 Query，不能放在 JSON body，否则后端拿到 `null` 并返回“状态值不能为空”。
- **状态机**：仅允许卖家执行 `ON_SALE ↔ OFF_SHELF`；`SOLD` 只能由确认收货（3.6）或系统任务写入，`PENDING_REVIEW / REJECTED` 只能由审核流转。
- 重新上架（`OFF_SHELF → ON_SALE`）时刷新 `expireAt = now + 60 天`；`publishedAt` 为空时才补写，保留首次上架时间语义。
- 更新成功后清理商品缓存与我的商品列表缓存。

### 2.7 删除商品

卖家删除商品（逻辑删除，并清理图片、收藏与 OSS 文件）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`DELETE`

**请求路径**：`/api/v1/commodities/{id}`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 商品 ID（后端按 Integer 接收） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否删除成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品ID不能为空 | 路径参数为空 |
| false | 商品不存在 | 商品不存在或已删除 |
| false | 无权限删除 | 当前用户不是卖家 |

**备注**

- 逻辑删除 `item.deleted = 1`，同时删除 `item_image` 与该商品的 `favorite` 记录。
- 事务提交后删除 OSS 图片，并清理商品、列表、收藏相关缓存。

### 2.8 我发布的商品

分页返回当前用户发布的商品，可按状态筛选。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/users/me/commodities`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| status | string | 否 | 商品状态过滤，空串表示全部；常用值：`PENDING_REVIEW` / `ON_SALE` / `RESERVED` / `OFF_SHELF` / `REJECTED` / `EXPIRED` / `SOLD` |
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 10（前端固定传 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 101,
      "sellerId": 1,
      "avatarUrl": null,
      "sellerNickname": null,
      "categoryName": null,
      "activeOrderId": null,
      "categoryId": 2,
      "title": "九成新 iPad Air 5 64G 深空灰",
      "description": "自用一年，无磕碰，配件齐全，可当面验机。",
      "price": 2199.00,
      "originalPrice": 4399.00,
      "condition": "LIKE_NEW",
      "tradeMode": "MEETUP",
      "location": "东门快递点",
      "campus": "紫金港校区",
      "status": "ON_SALE",
      "images": [
        "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg"
      ],
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "viewCount": 128,
      "favoriteCount": 6,
      "favorited": null,
      "reportCount": 0,
      "violationCount": 0,
      "rejectReason": null,
      "publishedAt": "2026-11-11T10:00:00",
      "expireAt": "2027-01-10T10:00:00",
      "soldAt": null,
      "deleted": false,
      "createdAt": "2026-11-11T10:00:00",
      "updatedAt": "2026-11-11T10:00:00"
    },
    {
      "id": 96,
      "sellerId": 1,
      "avatarUrl": null,
      "sellerNickname": null,
      "categoryName": null,
      "activeOrderId": null,
      "categoryId": 5,
      "title": "宿舍折叠桌 60cm",
      "description": "搬家闲置，桌面有轻微划痕。",
      "price": 35.00,
      "originalPrice": 89.00,
      "condition": "GOOD",
      "tradeMode": "MEETUP",
      "location": "3 号宿舍楼下",
      "campus": "紫金港校区",
      "status": "OFF_SHELF",
      "images": [],
      "coverUrl": null,
      "viewCount": 12,
      "favoriteCount": 0,
      "favorited": null,
      "reportCount": 0,
      "violationCount": 0,
      "rejectReason": null,
      "publishedAt": "2026-10-20T08:00:00",
      "expireAt": "2026-12-19T08:00:00",
      "soldAt": null,
      "deleted": false,
      "createdAt": "2026-10-20T08:00:00",
      "updatedAt": "2026-11-01T09:00:00"
    }
  ],
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 商品 ID |
| data[].sellerId | integer | 卖家用户 ID（本人） |
| data[].avatarUrl | null | 本接口不填充卖家头像，恒为 `null` |
| data[].sellerNickname | null | 本接口不填充卖家昵称，恒为 `null` |
| data[].categoryName | null | 字段存在，本接口不填充，恒为 `null` |
| data[].activeOrderId | null | 字段存在，本接口不填充，恒为 `null` |
| data[].categoryId | integer | 分类 ID |
| data[].title | string | 标题 |
| data[].description | string | 描述 |
| data[].price | number | 售价 |
| data[].originalPrice | number | 原价 |
| data[].condition | string | 成色 |
| data[].tradeMode | string | 交付方式 |
| data[].location | string | 交付地点 |
| data[].campus | string | 校区 |
| data[].status | string | `PENDING_REVIEW` / `ON_SALE` / `OFF_SHELF` / `SOLD` / `RESERVED` / `REJECTED` |
| data[].images | string[] | 图片数组，可能为空数组 |
| data[].coverUrl | string | 封面，可能为 `null` |
| data[].viewCount | integer | 浏览量 |
| data[].favoriteCount | integer | 收藏数 |
| data[].favorited | null | 不填充，恒为 `null` |
| data[].reportCount | integer | 被举报次数 |
| data[].violationCount | integer | 违规次数 |
| data[].rejectReason | string | 审核驳回/下架原因 |
| data[].publishedAt | string | 首次上架时间 |
| data[].expireAt | string | 过期时间 |
| data[].soldAt | string | 售出时间 |
| data[].deleted | boolean | 逻辑删除标记，恒为 `false` |
| data[].createdAt | string | 创建时间 |
| data[].updatedAt | string | 更新时间 |
| total | integer | 当前筛选条件下的总条数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无上架商品 | 查询结果为 `null`（正常空列表不会触发） |

**备注**

- 不填充卖家昵称/头像（就是本人）。
- 缓存键：`mycommodity:<userId>:<status>:p<page>:s<size>`，30 分钟。

### 2.9 收藏商品

收藏在售商品，并使商品收藏数 +1。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/commodities/{commodityId}/favorite`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| commodityId | integer | 是 | 商品 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否收藏成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | 商品不存在或当前不是 `ON_SALE` |
| false | 已收藏,请勿重复收藏 | Redis 标记为 1，或库中记录未删除 |

**备注**

- 曾经取消收藏的记录会被「复活」（`deleted` 置 0），不新增行。
- 仅状态真正翻转时才会 `favorite_count + 1`。
- 事务提交后写收藏标记 `favorite:{userId}:{itemId} = 1`（30 分钟），清理商品详情缓存，并清理该用户的收藏列表缓存（`favorite:{userId}:p*`），保证新收藏立即出现在列表。

### 2.10 取消收藏

取消收藏，并使商品收藏数 -1（不低于 0）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`DELETE`

**请求路径**：`/api/v1/commodities/{commodityId}/favorite`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| commodityId | integer | 是 | 商品 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否取消成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | 商品不存在或当前不是 `ON_SALE` |
| false | 未收藏,无法取消收藏 | 无收藏记录 |
| false | 已取消收藏 | 记录已是 `deleted = 1` |

**备注**

- 取消后把该商品的收藏标记置为 `favorite:{userId}:{itemId} = 0`（30 分钟），清理商品缓存，并清理该用户的收藏列表缓存（`favorite:{userId}:p*`）。

### 2.11 我的收藏列表

分页返回当前用户收藏的商品卡片信息。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/users/me/favorites`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 10 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "itemId": 101,
      "title": "九成新 iPad Air 5 64G 深空灰",
      "price": 2199.00,
      "originalPrice": 4399.00,
      "condition": "LIKE_NEW",
      "status": "ON_SALE",
      "tradeMode": "MEETUP",
      "campus": "紫金港校区",
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/1/a1.jpg",
      "createdAt": "2026-11-20T10:00:00",
      "nickname": "小满",
      "sellerNickname": "小满",
      "favoriteCount": 6
    },
    {
      "itemId": 102,
      "title": "小米 13 12+256 黑色",
      "price": 1599.00,
      "originalPrice": 3999.00,
      "condition": "GOOD",
      "tradeMode": "DELIVERY",
      "campus": "紫金港校区",
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/b1.jpg",
      "createdAt": null,
      "nickname": "阿泽",
      "sellerNickname": "阿泽",
      "favoriteCount": 2
    }
  ],
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].itemId | integer | 商品 ID（不是 `id`，前端做兼容读取） |
| data[].title | string | 商品标题 |
| data[].price | number | 售价 |
| data[].originalPrice | number | 原价 |
| data[].condition | string | 成色 |
| data[].status | string | 商品状态：`ON_SALE` / `RESERVED` / `SOLD` |
| data[].tradeMode | string | 交付方式 |
| data[].campus | string | 校区 |
| data[].coverUrl | string | 封面图 |
| data[].createdAt | string | 商品发布时间（取自 `item.created_at`） |
| data[].nickname | string | 卖家昵称（兼容字段，与 `sellerNickname` 同值） |
| data[].sellerNickname | string | 卖家昵称（新增标准字段） |
| data[].favoriteCount | integer | 商品收藏数 |
| total | integer | 收藏总数（PageHelper 统计的真实值） |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 使用 PageHelper 分页，`total` 为真实收藏总数；列表以 `{records, total}` 形式缓存 30 分钟（key: `favorite:{userId}:p{page}:s{size}`）。
- **只返回状态为 `ON_SALE / RESERVED / SOLD` 的商品**：已下架、待审核、已驳回、已过期的商品不会出现在收藏列表（详情接口同样不可见）。
- 收藏、取消收藏、商品删除、商品过期下架都会主动清理该用户的收藏列表缓存。

**注意**

- `sellerNickname` 与 `nickname` 取值相同，前端按 `it.sellerNickname || it.nickname` 兼容读取。
- 商品主键仍叫 `itemId`（商品模块叫 `id`），前端 `itemId()` 已兼容 `id`/`itemId`/`commodityId`。
- `createdAt` 为商品发布时间；列表排序按收藏时间（`favorite.created_at DESC`）。

## 三、订单模块（8 个）

> 完整状态机与时序见 [附录 B](#附录-b订单状态机与时序)。

### 3.1 创建订单

买家对在售商品下单，商品被锁定为 `RESERVED`。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| commodityId | integer | 是 | 商品 ID |
| tradePlace | string | 否 | 约定交易地点，写入 `trade_order.agree_place` |
| remark | string | 否 | 给卖家的留言，写入 `trade_order.buyer_message` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 8,
    "orderNo": "CS202611230001",
    "sellerId": 1,
    "buyerId": 2,
    "itemId": 101,
    "price": 2199.00,
    "status": "PENDING_SELLER",
    "confirmDeadTime": "2026-11-24T11:30:00",
    "buyerMessage": null
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 新建订单的真实 ID（`tradeOrder.getId()` 回填） |
| data.orderNo | string | 业务订单号，格式 `CS + yyyyMMdd + 4 位序号` |
| data.sellerId | integer | 卖家 ID |
| data.buyerId | integer | 买家 ID |
| data.itemId | integer | 商品 ID |
| data.price | number | 成交价快照 |
| data.status | string | 固定 `PENDING_SELLER` |
| data.confirmDeadTime | string | 卖家确认截止时间（创建后 24 小时） |
| data.buyerMessage | null | 未赋值 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | 商品不存在或状态不是 `ON_SALE` |
| false | 商品已过期 | `expire_at` 已到期（定时任务尚未下架的时间窗内也会拦） |
| false | 不能购买自己的商品 | 卖家就是当前用户 |
| false | 商品已被预定 | 占位 SQL 未更新到行（并发/已被他人下单），或 `active_flag` 唯一索引冲突 |

**备注**

- 下单成功后商品 `status` 置为 `RESERVED`，订单写入 `active_flag = 1`，订单进入 30 分钟支付窗口；`active_flag` 配合唯一索引保证同一商品同时只有一条进行中订单。
- 并发下若唯一索引冲突，事务会回滚并返回“商品已被预定”，商品不会停留在无订单的 `RESERVED` 状态。
- 未支付订单由定时任务每 10 分钟扫描并自动取消（`CANCELLED`、`active_flag = NULL`），商品恢复 `ON_SALE`。
- 取消 / 拒绝 / 确认收货 / 超时任务都会清空 `active_flag`，订单进入终态后不再占用商品。

**注意**

- 下单成功后 `data.id` 为真实订单 ID，可直接用于支付、取消等后续操作。

### 3.2 我的订单列表

按身份与状态分页查询订单，返回前端状态值。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/orders`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| role | string | 是 | `seller` 查我卖出的；其它值（前端传 `buyer`）查我买到的 |
| status | string | 否 | 前端值：`PENDING_PAYMENT` / `PENDING_SHIP` / `PAID` / `COMPLETED` / `CANCELLED` / `REJECTED`，空表示全部 |
| page | integer | 是 | 页码（缺失返回 HTTP 400） |
| size | integer | 是 | 每页条数（缺失返回 HTTP 400） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 8,
      "orderNo": "CS202611231754",
      "commodityId": 101,
      "commodityTitle": "九成新 iPad Air 5 64G 深空灰",
      "commodityCover": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "price": 2199.00,
      "status": "PAID",
      "createdAt": "2026-11-23T17:54:00",
      "expireAt": "2026-11-23T18:24:00",
      "agreePlace": "东门快递点",
      "buyerId": 2,
      "buyerNickname": "阿泽",
      "sellerId": 1,
      "sellerNickname": "小满",
      "rejectReason": null,
      "cancelReason": null,
      "completedAt": null
    },
    {
      "id": 10,
      "orderNo": "CS202611221130",
      "commodityId": 96,
      "commodityTitle": "宿舍折叠桌 60cm",
      "commodityCover": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/c1.jpg",
      "price": 35.00,
      "status": "COMPLETED",
      "createdAt": "2026-11-22T11:30:00",
      "expireAt": "2026-11-22T12:00:00",
      "agreePlace": "3 号宿舍楼下",
      "buyerId": 2,
      "buyerNickname": "阿泽",
      "sellerId": 1,
      "sellerNickname": "小满",
      "rejectReason": null,
      "cancelReason": null,
      "completedAt": "2026-11-23T09:10:00"
    },
    {
      "id": 11,
      "orderNo": "CS202611211015",
      "commodityId": 88,
      "commodityTitle": "考研英语真题 2010-2025",
      "commodityCover": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/d1.jpg",
      "price": 28.00,
      "status": "CANCELLED",
      "createdAt": "2026-11-21T10:15:00",
      "expireAt": "2026-11-21T10:45:00",
      "agreePlace": "图书馆门口",
      "buyerId": 2,
      "buyerNickname": "阿泽",
      "sellerId": 4,
      "sellerNickname": "小林",
      "rejectReason": null,
      "cancelReason": "临时不想要了",
      "completedAt": null
    }
  ],
  "total": 3
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 订单 ID |
| data[].orderNo | string | 业务订单号 |
| data[].commodityId | integer | 商品 ID（取 `item_id`） |
| data[].commodityTitle | string | 商品标题快照 |
| data[].commodityCover | string | 商品封面快照 |
| data[].price | number | 成交价 |
| data[].status | string | **前端状态值**，见映射表 |
| data[].createdAt | string | 下单时间 |
| data[].expireAt | string | 支付截止时间，由 `createdAt + 30 分钟` 计算，非数据库字段 |
| data[].agreePlace | string | 约定交易地点 |
| data[].buyerId | integer | 买家 ID |
| data[].buyerNickname | string | 买家昵称 |
| data[].sellerId | integer | 卖家 ID |
| data[].sellerNickname | string | 卖家昵称 |
| data[].rejectReason | string | 卖家拒绝理由，未拒绝时为 `null` |
| data[].cancelReason | string | 买家取消原因，未取消时为 `null` |
| data[].completedAt | string | 订单完成时间（`COMPLETED` 时有值），否则为 `null` |
| total | integer | 总条数（**只在顶层返回，元素内不再有 `total`**） |

状态映射：

| 前端 status | 后端查询条件 | 含义 |
| --- | --- | --- |
| `PENDING_PAYMENT` | `PENDING_SELLER` | 待支付 |
| `PENDING_SHIP` | `AGREED` | 待发货 |
| `PAID` | `DELIVERED` | 待收货 |
| `COMPLETED` | `COMPLETED` | 已完成 |
| `CANCELLED` | `CANCELLED` | 已取消 |
| `REJECTED` | `REJECTED` | 已拒绝 |
| 空 | 不过滤 | 全部 |

**失败情况**

| success / 现象 | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| — | HTTP 400 默认错误体 | 缺少 `role` / `page` / `size` |
| false | 服务器异常 | 其它运行时异常 |

**备注**

- 列表按创建时间倒序。
- `OrderPageVo` **不含** `agreeTime`、`remark`；前端「已完成/已取消」备注所需的 `completedAt`、`cancelReason` 已返回。
- `total` 只在响应顶层返回，**元素内已删除冗余的 `total`**。

**注意**

- `expireAt` 仍由 `createdAt + 30 分钟` 计算，仅用于支付倒计时，不是数据库字段。

### 3.3 订单详情

返回订单完整信息，含买卖双方昵称、留言、约定地点与时间。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/orders/{orderId}`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单主键 ID（不是 orderNo） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 8,
    "orderNo": "CS202611231754",
    "itemId": 101,
    "commodityId": 101,
    "buyerId": 2,
    "buyerNickname": "阿泽",
    "sellerId": 1,
    "sellerNickname": "小满",
    "role": null,
    "commodityTitle": "九成新 iPad Air 5 64G 深空灰",
    "commodityCover": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
    "tradeMode": "MEETUP",
    "price": 2199.00,
    "status": "PAID",
    "remark": "周六下午方便，麻烦提前说一声",
    "agreeTime": "2026-11-23T18:00:00",
    "agreePlace": "东门快递点",
    "rejectReason": null,
    "cancelReason": null,
    "cancelBy": null,
    "confirmDeadline": "2026-11-24T17:54:00",
    "receiveDeadline": "2026-11-25T18:00:00",
    "completedAt": null,
    "activeFlag": 1,
    "deleted": false,
    "createdAt": "2026-11-23T17:54:00",
    "updatedAt": "2026-11-23T18:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 订单 ID |
| data.orderNo | string | 业务订单号 |
| data.itemId | integer | 商品 ID |
| data.commodityId | integer | 商品 ID 的平铺别名（= `itemId`，方便前端直接读取） |
| data.buyerId | integer | 买家 ID |
| data.buyerNickname | string | 买家昵称 |
| data.sellerId | integer | 卖家 ID |
| data.sellerNickname | string | 卖家昵称 |
| data.role | null | 非数据库字段，详情中为 `null` |
| data.commodityTitle | string | 商品标题快照（列 `item_title`） |
| data.commodityCover | string | 商品封面快照（列 `item_cover`） |
| data.tradeMode | string | 商品交付方式，按 `item_id` 实时查询商品表填充；商品已删除时为 `null` |
| data.price | number | 成交价 |
| data.status | string | 前端状态值 |
| data.remark | string | 买家留言（列 `buyer_message`） |
| data.agreeTime | string | 付款时间/约定时间 |
| data.agreePlace | string | 约定交易地点 |
| data.rejectReason | string | 卖家拒绝理由 |
| data.cancelReason | string | 取消原因 |
| data.cancelBy | string | `BUYER` / `SELLER` / `SYSTEM` / `ADMIN` |
| data.confirmDeadline | string | 卖家确认截止时间 |
| data.receiveDeadline | string | 买家确认收货截止时间 |
| data.completedAt | string | 完成时间 |
| data.activeFlag | integer | 进行中标记，终态为 `null` |
| data.deleted | boolean | 逻辑删除标记 |
| data.createdAt | string | 下单时间 |
| data.updatedAt | string | 更新时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 服务器异常 | `orderId` 非数字等 |

**备注**

- 详情直接返回 `TradeOrder` 实体，**无 `expireAt`、无 `commodity` 嵌套对象**。
- 新增平铺字段 `commodityId`（= `itemId`）与 `tradeMode`（按 `item_id` 查商品表），前端已改为读取平铺 `o.tradeMode`，旧的 `o.commodity.tradeMode` 仅作兜底。

**注意**

- `commodityId` 与 `itemId` 同时返回且取值相同，任选其一即可。
- 详情无 `expireAt`，支付倒计时请使用列表接口的 `expireAt`。

### 3.4 支付订单（模拟支付）

买家模拟支付，订单从「待支付」进入「待发货」。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/pay`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 8,
    "orderNo": "CS202611231754",
    "status": "PENDING_SHIP"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 订单 ID |
| data.orderNo | string | 业务订单号 |
| data.status | string | 固定 `PENDING_SHIP`（前端值） |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 无权操作该订单 | 当前用户不是买家 |
| false | 订单状态异常 | 订单状态不是 `PENDING_SELLER` |

**备注**

- 后端实际把订单状态改为 `AGREED`，写入 `agreeTime`；**商品仍为 `RESERVED`，不会变为 `SOLD`**，与前端支付弹窗文案不符（见附录 C）。
- 付款后由卖家决定发货或拒绝发货。

### 3.5 取消订单

买家在待支付阶段取消订单，商品重新上架。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/cancel`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| reason | string | 否 | 取消原因，写入 `cancel_reason` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否取消成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 无权操作该订单 | 当前用户不是买家 |
| false | 订单状态异常 | 订单不是 `PENDING_SELLER`（已支付不可取消） |
| false | 商品不存在 | 商品记录缺失 |

**备注**

- 订单置 `CANCELLED`，`cancelBy = BUYER`，商品恢复 `ON_SALE`。
- 不会把订单标记为逻辑删除。

### 3.6 确认收货

买家确认已收到商品，交易完成。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/confirm`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否确认成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 无权操作该订单 | 当前用户不是买家 |
| false | 订单状态异常 | 订单不是 `DELIVERED` |
| false | 商品不存在 | 商品记录缺失 |

**备注**

- 订单置 `COMPLETED` 并写 `completedAt`；商品置 `SOLD` 并写 `soldAt`。

### 3.7 卖家发货

卖家在买家付款后发货，订单进入「待收货」。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/ship`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

Body：无。

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否发货成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 无权操作该订单 | 当前用户不是卖家 |
| false | 订单状态异常 | 订单不是 `AGREED`（未支付或已发货） |

**备注**

- 订单置 `DELIVERED`，并设置 `receiveDeadline = 当前时间 + 48 小时`。
- 48 小时后未确认收货的订单会被定时任务自动置为 `COMPLETED`。

### 3.8 卖家拒绝发货

卖家拒绝发货，订单关闭且商品重新上架。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/reject`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| reason | string | 否 | 拒绝理由，写入 `reject_reason`；前端默认传「卖家拒绝发货」 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否拒绝成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 查不到 |
| false | 无权操作该订单 | 当前用户不是卖家 |
| false | 订单状态异常 | 订单不是 `AGREED` |
| false | 商品不存在 | 商品记录缺失 |

**备注**

- 订单置 `REJECTED`，`cancelBy = SELLER`，写入 `reject_reason`，商品恢复 `ON_SALE`。
- 拒绝后买家可在订单列表看到拒绝理由（来自 `rejectReason`）。

## 四、会话与消息模块（6 个）

> 本模块 6 个接口由 `ConversationController`（4.1–4.3、4.6）与 `MessageController`（4.4、4.5 消息拉取与发送）共同实现，聊天实时帧由 WebSocket 的 `ChatSocketHandler` 推送；前端消息页已接入真实接口，不再使用本地 Mock。
> 下列字段即前端消息页实际读取的字段（`peerName`、`peerAvatar`、`itemTitle`、`lastMessagePreview`、`lastMessageAt`、`unread`、`senderId`、`senderName`、`content`、`type`、`createdAt`），示例值取自真实响应结构。

### 4.1 创建会话

围绕某个商品与对方建立（或复用）一个聊天会话。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/conversations`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| commodityId | integer | 是 | 关联商品 ID |
| peerId | integer | 是 | 对方用户 ID（卖家或买家） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 301,
    "itemId": 101,
    "itemTitle": "九成新 iPad Air 5 64G 深空灰",
    "peerId": 1,
    "peerName": "小满",
    "peerAvatar": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/u1.jpg",
    "lastMessagePreview": null,
    "lastMessageAt": null,
    "unread": 0,
    "status": "ACTIVE",
    "createdAt": "2026-11-23T19:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 会话 ID |
| data.itemId | integer | 关联商品 ID |
| data.itemTitle | string | 商品标题，前端会话列表展示「关于：xxx」 |
| data.peerId | integer | 对方用户 ID |
| data.peerName | string | 对方昵称 |
| data.peerAvatar | string | 对方头像 |
| data.lastMessagePreview | string | 最后一条消息摘要；新建会话时为「您与{对方昵称}的会话」 |
| data.lastMessageAt | string | 最后消息时间；新建会话时取会话创建时间 |
| data.unread | integer | 当前用户未读数 |
| data.status | string | `ACTIVE` / `CLOSED` |
| data.createdAt | string | 创建时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | `commodityId` 无效 |
| false | 卖家不能与自己会话 | 当前用户就是该商品的卖家 |
| false | 对方不是该商品卖家 | `peerId` 与商品 `sellerId` 不一致 |

**备注**

- 同一商品 + 同一买卖双方只保留一个会话，重复创建返回已有会话。
- 校验顺序：商品 ID 为空 → 对方 ID 为空 → 对方用户不存在 → 商品不存在 → 对方不是该商品卖家 → 卖家不能与自己会话；已存在 ACTIVE 会话时直接复用并返回同一 ID。

### 4.2 我的会话列表

分页返回当前用户参与的所有会话。当前实现未显式 `ORDER BY`，按主键顺序返回，前端按 `lastMessageAt` 自行排序（见附录 C）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/conversations`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 301,
      "itemId": 101,
      "itemTitle": "九成新 iPad Air 5 64G 深空灰",
      "peerId": 1,
      "peerName": "小满",
      "peerAvatar": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/u1.jpg",
      "lastMessagePreview": "周六下午三点东门可以吗？",
      "lastMessageAt": "2026-11-23T19:12:00",
      "unread": 1,
      "status": "ACTIVE",
      "createdAt": "2026-11-23T19:00:00"
    },
    {
      "id": 298,
      "itemId": 96,
      "itemTitle": "宿舍折叠桌 60cm",
      "peerId": 3,
      "peerName": "阿泽",
      "peerAvatar": "",
      "lastMessagePreview": "好的，明天见",
      "lastMessageAt": "2026-11-22T20:30:00",
      "unread": 0,
      "status": "ACTIVE",
      "createdAt": "2026-11-22T20:00:00"
    }
  ],
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 会话 ID |
| data[].itemId | integer | 关联商品 ID |
| data[].itemTitle | string | 商品标题 |
| data[].peerId | integer | 对方用户 ID |
| data[].peerName | string | 对方昵称 |
| data[].peerAvatar | string | 对方头像，可为空串 |
| data[].lastMessagePreview | string | 最后一条消息摘要 |
| data[].lastMessageAt | string | 最后消息时间，用于排序与「x 分钟前」 |
| data[].unread | integer | 当前用户未读数，前端显示红点 |
| data[].status | string | `ACTIVE` / `CLOSED` |
| data[].createdAt | string | 创建时间 |
| total | integer | 会话总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 只返回 `status = ACTIVE` 且未逻辑删除的会话。
- 未读数按当前用户身份取 `buyer_unread` 或 `seller_unread`。

### 4.3 会话详情

返回单个会话信息。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/conversations/{conversationId}`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | integer | 是 | 会话 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 301,
    "itemId": 101,
    "itemTitle": "九成新 iPad Air 5 64G 深空灰",
    "peerId": 1,
    "peerName": "小满",
    "peerAvatar": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/u1.jpg",
    "lastMessagePreview": "周六下午三点东门可以吗？",
    "lastMessageAt": "2026-11-23T19:12:00",
    "unread": 1,
    "status": "ACTIVE",
    "createdAt": "2026-11-23T19:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data | object | 会话对象，字段同 4.2 的单个元素 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 会话不存在 | 会话 ID 无效或已删除 |
| false | 无权查看该会话 | 当前用户不是会话参与方 |

**备注**

- 非参与方不应能查看会话，需做归属校验。

### 4.4 拉取消息列表

按时间分页拉取某会话的消息。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/conversations/{conversationId}/messages`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | integer | 是 | 会话 ID |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 否 | 页码，必填；@RequestParam 未设默认值，按时间倒序取页，前端再反转 |
| size | integer | 否 | 每页条数，默认 30 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 9001,
      "conversationId": 301,
      "senderId": 2,
      "senderName": "阿泽",
      "type": null,
      "content": "同学你好，这台 iPad 还在吗？",
      "status": "NORMAL",
      "createdAt": "2026-11-23T19:05:00"
    },
    {
      "id": 9002,
      "conversationId": 301,
      "senderId": 1,
      "senderName": "小满",
      "type": null,
      "content": "在的，周六下午三点东门可以吗？",
      "status": "NORMAL",
      "createdAt": "2026-11-23T19:12:00"
    }
  ],
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 消息 ID |
| data[].conversationId | integer | 会话 ID |
| data[].senderId | integer | 发送者 ID，前端据此判断是否「我的消息」 |
| data[].senderName | string | 发送者昵称 |
| data[].type | string | `TEXT` / `IMAGE` / `SYSTEM` |
| data[].content | string | 文本内容；`IMAGE` 类型时为图片 URL |
| data[].status | string | `NORMAL` / `BLOCKED`（命中敏感词） |
| data[].createdAt | string | 发送时间，前端按此排序与展示 |
| total | integer | 消息总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 会话不存在 | 会话 ID 无效 |
| false | 无权查看该会话 | 当前用户不是参与方 |

**备注**

- `type = SYSTEM` 的消息用于展示「订单已创建」「卖家已发货」等系统提示。
- 前端聊天窗口按 `senderId === 当前用户 id` 区分左右气泡。

### 4.5 发送消息

在当前会话中发送一条消息。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/conversations/{conversationId}/messages`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | integer | 是 | 会话 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| content | string | 是 | 消息正文，纯文本，最多 500 字；超长返回「内容不能超过500个字符」。当前实现不支持图片消息 |
| type | string | 否 | 预留字段；当前实现未写入，响应中 `type` 恒为 `null`（见附录 C） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 9003,
    "conversationId": 301,
    "senderId": 2,
    "senderName": "阿泽",
    "type": null,
    "content": "好的，就周六下午三点。",
    "status": "NORMAL",
    "createdAt": "2026-11-23T19:15:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 新消息 ID |
| data.conversationId | integer | 会话 ID |
| data.senderId | integer | 发送者 ID |
| data.senderName | string | 发送者昵称 |
| data.type | string | 消息类型 |
| data.content | string | 消息内容（可能被敏感词替换） |
| data.status | string | `NORMAL` / `BLOCKED` |
| data.createdAt | string | 发送时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 会话不存在 | 会话 ID 无效 |
| false | 无权操作该会话 | 当前用户不是参与方 |
| false | 消息内容不能为空 | `content` 为空或全空格 |
| false | 消息内容包含违规词 | 命中敏感词库 |

**备注**

- 发送成功后给对方未读数 +1，并通过 WebSocket 推 `NEW_MESSAGE` 帧。当前实现未回写会话的 `last_message_at` / `last_message_preview`，会话列表摘要停留在建会话时的文案（见附录 C）。
- 前端当前在发送后本地追加气泡，接入后改为使用接口返回值。

### 4.6 标记会话已读

把当前用户在该会话的未读数清零。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/conversations/{conversationId}/read`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| conversationId | integer | 是 | 会话 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否标记成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 会话不存在 | 会话 ID 无效 |
| false | 无权操作该会话 | 当前用户不是参与方 |

**备注**

- 按当前身份清 `buyer_unread` 或 `seller_unread`，不修改对方未读数。

## 五、评价模块（4 个）

> `ReviewController` 已实现全部 4 个接口；评价数据落 `review` 表，提交后同步更新被评价人的 `rating_avg` 与 `rating_count`。

### 5.1 提交评价

订单完成后，买卖双方互相评价。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/orders/{orderId}/reviews`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| rating | integer | 是 | 星级 1~5 |
| content | string | 否 | 文字评价，不超过 200 字 |
| tags | string[] | 否 | 标签数组，如 `["描述相符","发货快"]` |
| anonymous | boolean | 否 | 是否匿名，默认 `false` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 501,
    "orderId": 8,
    "itemId": 101,
    "reviewerId": 2,
    "reviewerNickname": "阿泽",
    "reviewerAvatar": "",
    "revieweeId": 1,
    "role": "BUYER_TO_SELLER",
    "rating": 5,
    "tags": ["描述相符", "沟通顺畅"],
    "content": "成色和描述一致，交易很顺利。",
    "anonymous": false,
    "status": "VISIBLE",
    "createdAt": "2026-11-24T10:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 评价 ID |
| data.orderId | integer | 订单 ID |
| data.itemId | integer | 商品 ID（冗余，便于商品页聚合） |
| data.reviewerId | integer | 评价人 ID |
| data.reviewerNickname | string | 评价人昵称；`anonymous = true` 时固定返回 `"匿名用户"` |
| data.reviewerAvatar | string | 评价人头像；`anonymous = true` 时为 `null` |
| data.revieweeId | integer | 被评价人 ID |
| data.role | string | `BUYER_TO_SELLER` / `SELLER_TO_BUYER` |
| data.rating | integer | 星级 1~5 |
| data.tags | string[] | 标签数组（库中以逗号字符串存储，接口转数组） |
| data.content | string | 文字评价 |
| data.anonymous | boolean | 是否匿名 |
| data.status | string | `VISIBLE` / `HIDDEN` |
| data.createdAt | string | 评价时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 无效 |
| false | 订单状态错误 | 订单状态不是 `COMPLETED` |
| false | 无权限查看该订单的评价 | 当前用户不是买卖双方 |
| false | 订单 ID 为空 | 路径参数 `orderId` 缺失 |
| false | 被评价用户不存在 | 对方账号已被删除或查不到 |
| false | 您已评价过该订单 | 同一 `orderId + reviewerId` 已有未删除的评价 |
| false | 评分不能为空 / 评分必须在 1 到 5 之间 | `rating` 缺失或越界（`@Valid` 校验） |
| false | 评价内容不能超过 500 个字符 / 标签最多 10 个 | 字段超长 |

**备注**

- 方法带 `@Transactional`：评价写入与 `rating_avg / rating_count` 更新在同一事务内。
- **重复提交**：同一订单同一评价人只允许一条评价，重复提交返回“您已评价过该订单”。
- `tags` 为空时库中写 `NULL`（不再写字符串 `"null"`），读取时统一转成空数组。
- 评分均值保留 1 位小数，使用 `RoundingMode.HALF_UP`；更新后清理被评价人的用户缓存（`login:user:*`、nick、no 三类 key）。
- `anonymous = true` 的提交响应与列表响应都会隐藏真实昵称与头像。

### 5.2 查看订单评价

查看某订单下双方的评价。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/orders/{orderId}/reviews`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| orderId | integer | 是 | 订单 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 501,
      "orderId": 8,
      "itemId": 101,
      "reviewerId": 2,
      "reviewerNickname": "阿泽",
      "reviewerAvatar": "",
      "revieweeId": 1,
      "role": "BUYER_TO_SELLER",
      "rating": 5,
      "tags": ["描述相符", "沟通顺畅"],
      "content": "成色和描述一致，交易很顺利。",
      "anonymous": false,
      "status": "VISIBLE",
      "createdAt": "2026-11-24T10:00:00"
    },
    {
      "id": 502,
      "orderId": 8,
      "itemId": 101,
      "reviewerId": 1,
      "reviewerNickname": "小满",
      "reviewerAvatar": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/u1.jpg",
      "revieweeId": 2,
      "role": "SELLER_TO_BUYER",
      "rating": 5,
      "tags": ["付款及时"],
      "content": "买家很爽快，当面交易。",
      "anonymous": false,
      "status": "VISIBLE",
      "createdAt": "2026-11-24T10:05:00"
    }
  ],
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[] | object | 评价对象，字段同 5.1 |
| total | null | 固定 `null` —— 该接口不分页，`Result.ok(list)` 未回填 total |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 无效 |
| false | 无权查看该订单 | 当前用户不是买卖双方 |

**备注**

- 只返回 `status = VISIBLE` 的评价。

### 5.3 商品评价列表

分页查看某商品的评价（按 `item_id` 聚合，不区分买家评价卖家还是卖家评价买家）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/commodities/{commodityId}/reviews`

**请求参数**

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| commodityId | integer | 是 | 商品 ID |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 501,
      "orderId": 8,
      "itemId": 101,
      "reviewerId": 2,
      "reviewerNickname": "阿泽",
      "reviewerAvatar": "",
      "revieweeId": 1,
      "role": "BUYER_TO_SELLER",
      "rating": 5,
      "tags": ["描述相符", "沟通顺畅"],
      "content": "成色和描述一致，交易很顺利。",
      "anonymous": false,
      "status": "VISIBLE",
      "createdAt": "2026-11-24T10:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[] | object | 评价对象，字段同 5.1 |
| total | integer | 该商品评价总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 商品不存在 | 商品 ID 无效 |

**备注**

- 白名单接口，可匿名访问。

### 5.4 用户评价列表

分页查看某用户的评价。注意：当前实现按 `reviewer_id` 过滤，返回的是该用户「发出」的评价；按 `reviewee_id` 统计「收到的评价」尚未实现（见附录 C）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/users/{userId}/reviews`

**请求参数**

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| userId | integer | 是 | 被评价用户 ID |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 501,
      "orderId": 8,
      "itemId": 101,
      "reviewerId": 2,
      "reviewerNickname": "阿泽",
      "reviewerAvatar": "",
      "revieweeId": 1,
      "role": "BUYER_TO_SELLER",
      "rating": 5,
      "tags": ["描述相符"],
      "content": "成色和描述一致。",
      "anonymous": false,
      "status": "VISIBLE",
      "createdAt": "2026-11-24T10:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[] | object | 评价对象，字段同 5.1 |
| total | integer | 该用户发出的评价总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 用户不存在 | 用户 ID 无效 |

**备注**

- `user` 表已有 `rating_avg` / `rating_count` 字段，但 `GET /users/{userId}`（`OtherUserInfoVo`）未返回，前端目前无法直接展示平均星级与评价总数（见附录 C）。

## 六、文件上传模块（1 个）

### 6.1 上传图片

上传图片到阿里云 OSS，返回公网访问地址；商品图与头像共用。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/files/images`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`multipart/form-data`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | 图片文件；上限 5MB；仅允许 `jpg / jpeg / png / webp` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "url": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/3/7f3c1a2b9d8e4f60a1b2c3d4e5f60718.jpg"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.url | string | OSS 公网地址，可直接用于 `images` 或 `avatar` |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 仅支持 5MB 以内的 jpg/jpeg/png/webp 图片 | 文件为空、超过 5MB、`Content-Type` 不是 `image/*`，或文件头魔数不是 JPEG/PNG/WEBP |
| false | 服务器异常 | OSS 上传失败等未捕获异常 |

**备注**

- 对象名为 `uploads/{userId}/<uuid>.<ext>`，按用户分目录，便于编辑/删除时校验归属；`Content-Type` 按真实文件类型设置。
- 上传前做**大小 + Content-Type + 文件头魔数**三重校验，伪造扩展名无法上传。
- 商品编辑（§2.5）只接受本人目录下的新图；删除商品/替换图片时也只删本人目录下的文件。
- bucket `campus-swap-26dyq`，地域 `cn-beijing`。

## 七、举报模块（2 个）

> `ReportController` 已实现 2 个接口：提交举报、查看我的举报记录。以下请求参数与响应字段均来自真实代码。

### 7.1 提交举报

举报商品、用户或消息。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/reports`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| targetType | string | 是 | `ITEM` / `USER` / `MESSAGE` |
| targetId | integer | 是 | 目标 ID |
| reasonType | string | 是 | `PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER` |
| description | string | 否 | 补充说明 |
| evidenceUrls | string[] | 否 | 证据图片 URL 数组 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "id": 601,
    "reporterId": 2,
    "targetType": "ITEM",
    "targetId": 101,
    "targetTitle": "九成新 iPad Air 5 64G 深空灰",
    "reasonType": "FAKE_DESCRIPTION",
    "description": "描述写 64G，实际是 32G",
    "evidenceUrls": [
      "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/e1.jpg"
    ],
    "status": "PENDING",
    "handleAction": null,
    "handleNote": null,
    "handledAt": null,
    "createdAt": "2026-11-23T20:00:00"
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data.id | integer | 举报 ID |
| data.reporterId | integer | 举报人 ID |
| data.targetType | string | 目标类型 |
| data.targetId | integer | 目标 ID |
| data.targetTitle | string | 目标标题/昵称，便于列表展示 |
| data.reasonType | string | 举报原因枚举 |
| data.description | string | 补充说明 |
| data.evidenceUrls | string[] | 证据图片数组（库中以 JSON 字符串存储） |
| data.status | string | `PENDING` / `ACCEPTED` / `REJECTED` |
| data.handleAction | string | 处置动作，未处理为 `null` |
| data.handleNote | string | 处理说明，未处理为 `null` |
| data.handledAt | string | 处理时间，未处理为 `null` |
| data.createdAt | string | 提交时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 用户未登录 | 未携带 token 或上下文无用户（HTTP 401） |
| false | 举报目标不能为空 | `targetType` / `targetId` 为空，或 `targetId = 0` |
| false | 不能举报自己 | `targetType = USER` 且目标是自己 |

**备注**

- 举报后商品 `report_count + 1`。
- 举报记录的真实字段为 `targetType` / `targetTitle` / `reasonType` / `createdAt`（旧版前端占位页曾写作 `type` / `target` / `reason` / `time`，该占位页已移除）。

### 7.2 我的举报记录

分页查看当前用户提交的举报。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/reports`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 601,
      "reporterId": 2,
      "targetType": "ITEM",
      "targetId": 101,
      "targetTitle": "九成新 iPad Air 5 64G 深空灰",
      "reasonType": "FAKE_DESCRIPTION",
      "description": "描述写 64G，实际是 32G",
      "evidenceUrls": [],
      "status": "ACCEPTED",
      "handleAction": "TAKE_DOWN",
      "handleNote": "已核实并下架商品",
      "handledAt": "2026-11-24T09:00:00",
      "createdAt": "2026-11-23T20:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[] | object | 举报对象，字段同 6.1 |
| data[].status | string | 当前处理状态 |
| data[].handleAction | string | 处置结果：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN` |
| total | integer | 举报总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 仅返回 `reporter_id = 当前用户` 的记录。

## 八、管理模块（7 个）

> `AdminController` 已实现 7 个接口（待审核商品、审核商品、举报处理队列、处理举报、用户列表、封禁用户、解封用户），统一要求 `role = ADMIN` 或 `SUPER_ADMIN`，否则返回 `success:false`、`errorMsg = 无权限访问`。以下请求参数与响应字段均来自真实代码。

> 前端管理页 `#/admin` 已接入本节全部 7 个接口，分「商品审核 / 举报处理 / 用户管理」三个 Tab，分页统一传 `page` + `size`，读 `data`（数组）与顶层 `total`。由于登录态与 `/user/me` 均不返回 `role`，个人中心的「管理后台」入口由前端试探调用 `GET /admin/commodities/pending?page=1&size=1` 判定：返回 `无权限访问` 则不显示入口，结果按 token 缓存在 `sessionStorage`。管理员直接访问 `#/admin` 时由页面兜底展示「无权限访问」。管理页对学号做脱敏展示，不呈现手机号明文；`TAKE_DOWN` / `BAN` 选项按 `targetType` 收敛，避免出现「操作成功但无联动」。

### 8.1 待审核商品队列

分页查看待审核商品。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/admin/commodities/pending`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 110,
      "title": "AirPods 4 全新未拆",
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/p1.jpg",
      "price": 899.00,
      "categoryId": 2,
      "categoryName": "手机",
      "sellerId": 5,
      "sellerNickname": "小雨",
      "status": "PENDING_REVIEW",
      "reportCount": 0,
      "createdAt": "2026-11-23T09:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 商品 ID |
| data[].title | string | 标题（前端管理页展示字段） |
| data[].coverUrl | string | 封面图 |
| data[].price | number | 售价（前端展示字段） |
| data[].categoryId | integer | 分类 ID（前端展示字段） |
| data[].categoryName | string | 分类名称 |
| data[].sellerId | integer | 卖家 ID（前端展示字段） |
| data[].sellerNickname | string | 卖家昵称 |
| data[].status | string | 固定 `PENDING_REVIEW` |
| data[].reportCount | integer | 被举报次数 |
| data[].createdAt | string | 发布时间 |
| total | integer | 待审核总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 当前用户非管理员 |

**备注**

- 商品发布流程已实现「先审后发」：发布即写入 `PENDING_REVIEW`，本队列返回所有待审核商品，按 `created_at` 升序。

### 8.2 审核商品

通过或驳回待审核商品。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/admin/commodities/{id}/audit`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 商品 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| action | string | 是 | `APPROVE` 通过 / `REJECT` 驳回 |
| reason | string | 否 | 驳回原因，写入 `item.reject_reason` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否审核成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |
| false | 商品不存在 | 商品 ID 无效 |
| false | 商品状态异常 | 不是 `PENDING_REVIEW` |
| false | 驳回必须填写原因 | `action = REJECT` 且 `reason` 为空 |

**备注**

- 通过后商品置 `ON_SALE`，回填 `published_at = now`、`expire_at = now + 60 天`，事务提交后写入商品详情缓存；驳回后置 `REJECTED` 并记录原因、删除可能存在的缓存。
- 商品到期后由 `ItemExpireTask`（每小时）置为 `EXPIRED` 并清理商品/我的商品/收藏列表缓存。
- 两种情况下均清理卖家「我的商品」缓存，使状态变化即时可见。
- 操作写入管理审计日志。

### 8.3 举报处理队列

分页查看待处理举报。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/admin/reports`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| status | string | 否 | `PENDING` / `ACCEPTED` / `REJECTED`，默认 `PENDING` |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 601,
      "reporterId": 2,
      "reporterNickname": "阿泽",
      "targetType": "ITEM",
      "targetId": 101,
      "targetTitle": "九成新 iPad Air 5 64G 深空灰",
      "reasonType": "FAKE_DESCRIPTION",
      "description": "描述写 64G，实际是 32G",
      "evidenceUrls": [
        "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/e1.jpg"
      ],
      "status": "PENDING",
      "createdAt": "2026-11-23T20:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 举报 ID |
| data[].reporterId | integer | 举报人 ID |
| data[].reporterNickname | string | 举报人昵称 |
| data[].targetType | string | 目标类型 |
| data[].targetId | integer | 目标 ID |
| data[].targetTitle | string | 目标标题/昵称（前端管理页直接读取，无 `target` 别名） |
| data[].reasonType | string | 举报原因（前端管理页直接读取，无 `reason` 别名） |
| data[].description | string | 补充说明 |
| data[].evidenceUrls | string[] | 证据图；VO 中已是 List\<String\>，前端同时兼容 JSON 字符串 |
| data[].status | string | 处理状态 |
| data[].handleAction | string | 处置动作；`PENDING` 记录为 `null`。`AdminReportVo` 实际有此字段 |
| data[].handleNote | string | 处理备注；`PENDING` 记录为 `null`。`AdminReportVo` 实际有此字段 |
| data[].createdAt | string | 举报时间（前端管理页直接读取，无 `time` 别名） |
| total | integer | 举报总数 |

> `AdminReportVo` 未定义 `handledAt`，虽然 `ReportMapper.xml` 查询了 `handled_at`，响应里不会返回处理时间；前端已处理记录只展示处置动作与备注。

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |

**备注**

- 建议按 `createdAt` 升序，先到先处理。

### 8.4 处理举报

对举报作出受理/驳回与处置动作。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/admin/reports/{id}/handle`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 举报 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| status | string | 是 | `ACCEPTED` 受理 / `REJECTED` 驳回 |
| handleAction | string | 否 | `NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN` |
| handleNote | string | 否 | 处理说明 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否处理成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |
| false | 举报不存在 | 举报 ID 无效 |
| false | 举报已处理 | 状态不是 `PENDING` |
| false | 受理时必须选择处置动作 | `status = ACCEPTED` 且 `handleAction` 为空 |

**备注**

- 处置为 `TAKE_DOWN` 时联动商品下架；`BAN` 时联动用户封禁。
- 写入 `handler_id`、`handled_at` 与管理审计日志。

### 8.5 用户列表

分页查看平台用户。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/admin/users`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| keyword | string | 否 | 昵称或学号模糊搜索 |
| status | string | 否 | `ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED` |
| page | integer | 是 | 页码；@RequestParam 未设默认值，不传返回 HTTP 400 |
| size | integer | 是 | 每页条数；未设默认值，必须传（service 内空值兜底 10） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 2,
      "studentNo": "2023010102",
      "nickname": "阿泽",
      "avatarUrl": "",
      "campus": "紫金港校区",
      "phone": "13900000002",
      "creditScore": 98,
      "role": "STUDENT",
      "status": "ACTIVE",
      "identityVerified": true,
      "ratingAvg": 4.8,
      "ratingCount": 12,
      "soldCount": 5,
      "createdAt": "2026-11-12T09:00:00"
    }
  ],
  "total": 1
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[].id | integer | 用户 ID |
| data[].studentNo | string | 学号（管理端可展示） |
| data[].nickname | string | 昵称 |
| data[].avatarUrl | string | 头像 |
| data[].campus | string | 校区 |
| data[].phone | string | 手机号 |
| data[].creditScore | integer | 信用分 |
| data[].role | string | 用户角色 |
| data[].status | string | 用户状态 |
| data[].identityVerified | boolean | 是否通过学籍校验 |
| data[].ratingAvg | number | 平均星级 |
| data[].ratingCount | integer | 评价数 |
| data[].soldCount | integer | 累计卖出数 |
| data[].createdAt | string | 注册时间 |
| total | integer | 用户总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |

**备注**

- 手机号等敏感字段仅管理端可见；前端管理页不渲染手机号，学号按 `前 3 位 + **** + 后 2 位` 脱敏展示（后端响应仍为明文，接口调用方需自行保护）。

### 8.6 封禁用户

封禁或限制用户账号。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/admin/users/{id}/ban`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 用户 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| reason | string | 是 | 封禁原因 |
| durationDays | integer | 否 | 仅拼入审计日志 detail，无业务效果：不实现到期自动解封，无论是否传入都是永久封禁，只能调 8.7 手动解封。前端管理页不传此字段 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否封禁成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |
| false | 用户不存在 | 用户 ID 无效 |
| false | 不能封禁管理员 | 目标用户是管理员 |
| false | 封禁原因不能为空 | `reason` 为空 |

**备注**

- 封禁后用户 `status = BANNED`，同时清理其登录 token。
- 需写管理审计日志。

### 8.7 解封用户

解除用户封禁。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/admin/users/{id}/unban`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| id | integer | 是 | 用户 ID |

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| reason | string | 否 | 解封说明 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否解封成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |
| false | 用户不存在 | 用户 ID 无效 |
| false | 用户当前未被封禁 | 状态不是 `BANNED` |

**备注**

- 解封后用户 `status = ACTIVE`，可正常登录。

## 九、站内通知模块（5 个，已实现）

站内通知把「订单状态变化、商品审核结果、举报处理结果」等事件沉淀成可回查的消息中心。它与第四节的聊天消息是两条独立链路：聊天消息落 `message` 表、走 4.4 / 4.5 拉取，站内通知落 `notification` 表、走本章接口拉取；两者只在「消息」页并列展示，不共用 ID，也不共用未读计数。

**【已实现】** `NotificationController` 类级 `@RequestMapping("/notifications")`，提供 9.1–9.5 五个接口；`INotificationService` / `NotificationServiceImpl` 已实现分页查询（按 `type` / `readFlag` 条件过滤）、未读数统计、单条已读、全部已读、逻辑删除，均校验登录态与通知归属；返回 `NotificationVo`（`id` / `type` / `title` / `content` / `readFlag` / `refId` / `createdAt`）。前端「消息」页的通知 tab 已接入真实接口，不再使用 Mock。

**写入与推送链路**：`TradeOrderServiceImpl` 的支付、取消、确认收货、发货、拒单，`OrderTask` 的超时自动取消 / 超时自动确认收货，以及 `AdminServiceImpl` 的商品审核（8.2）与举报处理（8.4），都会在事务提交后（`TransactionAfterCommitUtil.afterCommit`）写 `notification` 表，并通过 `ChatSocketHandler.sendToUser` 定向推送 `NOTIFICATION` 帧（帧结构见 9.6）。通知写入或推送失败只记日志，不影响审核 / 举报处理的主流程。

**通知类型与触发时机（按当前代码）**

| type | 触发事件 | 写入的接收人 | refId 含义 | 当前是否已触发 |
| --- | --- | --- | --- | --- |
| `ORDER_PAID` | 买家支付成功（3.4） | 卖家 | orderId | 是 |
| `ORDER_SHIPPED` | 卖家发货（3.7） | 买家 | orderId | 是 |
| `ORDER_COMPLETED` | 买家确认收货（3.6） | 卖家 | orderId | 是 |
| `ORDER_CONFIRMED` | 超时自动确认收货（`OrderTask`） | 买家 | orderId | 是 |
| `ORDER_CANCELLED` | 买家取消（3.5）/ 超时自动取消（`OrderTask`） | 卖家 / 买家 | orderId | 是 |
| `ORDER_UPDATED` | 卖家拒单 | 买家 | orderId | 是 |
| `ITEM_AUDITED` | 商品审核通过或驳回（8.2） | 卖家 | itemId | 是 |
| `REPORT_RESULT` | 举报处理完成（8.4） | 举报人 | reportId | 是 |

> 说明：前端 `NOTIF_TYPE` / `NOTIF_FILTERS` 已覆盖上表全部 8 种类型；点击 `ITEM_AUDITED` 按 `refId` 跳商品详情，`REPORT_RESULT` 跳「我的举报」，其余订单类跳订单列表。

### 9.1 获取我的通知列表

分页拉取当前登录用户收到的站内通知，按创建时间倒序。

**【已实现】** 后端已提供该接口，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/notifications`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Query：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| page | integer | 否 | 页码，从 1 开始，默认 1 |
| size | integer | 否 | 每页条数，默认 20，最大 50 |
| type | string | 否 | 按通知类型过滤，取值见上表，如 `ORDER_PAID` |
| readFlag | boolean | 否 | 传 `false` 只看未读；不传则全部 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": [
    {
      "id": 1001,
      "type": "ORDER_PAID",
      "title": "买家已付款",
      "content": "「iPad 第 9 代 64G WiFi 深空灰」买家已支付 2199.00 元，请尽快约定交易时间。",
      "readFlag": false,
      "refId": 88,
      "createdAt": "2026-11-28T17:20:11"
    },
    {
      "id": 998,
      "type": "ITEM_AUDITED",
      "title": "商品审核通过",
      "content": "你发布的「斯伯丁篮球 7 号」已通过审核并上架。",
      "readFlag": true,
      "refId": 9021,
      "createdAt": "2026-11-28T09:12:40"
    }
  ],
  "total": 12
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| id | integer | 通知 ID |
| type | string | 通知类型，见上表枚举 |
| title | string | 通知标题，列表页主文案 |
| content | string | 通知正文，建议一行内展示，超出省略 |
| readFlag | boolean | 是否已读；`false` 时列表显示未读圆点 |
| refId | integer | 关联业务 ID，点击通知按 `type` 跳转对应详情页 |
| createdAt | string | 创建时间，无时区 ISO 字符串 |
| total | integer | 分页总条数（响应顶层，不在 `data` 里） |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 参数类型错误: page | page / size / readFlag 传了非数字或非布尔值 |

**备注**

- 只返回 `user_id = 当前登录用户` 且 `deleted = 0` 的记录，不返回别人的通知。
- 分页遵循「通用说明 5」：`data` 是当前页数组，`total` 在响应顶层，不是 `{records, total}` 包装。
- 返回的 VO 不含 `userId` / `deleted` / `updatedAt`，前端不需要也不应依赖这三个字段。
- 通知内容在写入时就已定稿（标题、正文都存表），列表不做二次渲染，避免历史通知随商品改名而变。

### 9.2 获取未读通知数量

给顶栏 / 「消息」页 tab 的红点用，只返回一个数字。

**【已实现】** 后端已提供该接口，以下请求参数与响应字段均来自真实代码。

**请求方式**：`GET`

**请求路径**：`/api/v1/notifications/unread-count`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "unread": 3
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| unread | integer | 未读通知总数；无未读时为 0，不是 `null` |
| total | null | 固定 `null`（非分页接口） |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 等价于 `select count(*) from notification where user_id = ? and read_flag = 0 and deleted = 0`。
- 建议与 9.6 推送配合：收到推送时本地 +1 立即刷新红点，进入「消息」页或刷新页面时再调本接口校正，不要只靠本地累加。
- 与 4.2 会话列表的未读是两套数字，不要相加成一个角标；顶栏「消息」角标可以显示两者之和，但点击后应分两组展示。

### 9.3 标记单条通知已读

用户点开某条通知时调用。

**【已实现】** 后端已提供该接口，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/notifications/{notificationId}/read`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| notificationId | integer | 是 | 通知 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| success | boolean | 是否标记成功 |
| errorMsg | string | 失败文案 |
| data | null | 无业务数据 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 通知不存在 | ID 无效，或 `deleted = 1` |
| false | 无权操作该通知 | `user_id` 不是当前登录用户 |

**备注**

- 幂等：已读的通知再调一次仍返回 `success = true`，前端可以在 onload 时无脑调用，不必先判断 `readFlag`。
- 只改 `read_flag` 与 `updated_at`，不改标题和正文，避免「点开后历史文案被重写」。

### 9.4 全部标记已读

「消息」页右上角「全部已读」。

**【已实现】** 后端已提供该接口，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/notifications/read-all`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "updated": 8
  },
  "total": null
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| updated | integer | 本次实际置为已读的条数；原本已读的不计入，`0` 表示没有未读 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 只影响当前登录用户，不会清别人的未读。
- 路径 `/notifications/read-all` 是字面量，与 `/notifications/{notificationId}` 不冲突；Spring 会优先匹配字面量映射，不要把它注册成 `{notificationId} = "read-all"`。

### 9.5 删除通知

用户左滑 / 点删除，仅对自己可见。

**【已实现】** 后端已提供该接口，以下请求参数与响应字段均来自真实代码。

**请求方式**：`DELETE`

**请求路径**：`/api/v1/notifications/{notificationId}`

**请求参数**

Header：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| Authorization | string | 是 | `Bearer <token>` |

Path：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| notificationId | integer | 是 | 通知 ID |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": null,
  "total": null
}
```

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 通知不存在 | ID 无效，或已删除 |
| false | 无权操作该通知 | `user_id` 不是当前登录用户 |

**备注**

- 逻辑删除：只把 `deleted` 置 1，不物理删除，便于后台审计与纠纷追溯。
- 幂等：重复删除返回 `success = true`，前端不必处理「已删除」的二次提示。

### 9.6 通知实时推送（WebSocket，非 HTTP 接口）

复用第四节的 `/api/v1/ws` 长连接与 token 鉴权。业务动作落库成功后，服务端向接收人推一帧：

```json
{
  "type": "NOTIFICATION",
  "data": {
    "id": 1001,
    "type": "ORDER_PAID",
    "title": "买家已付款",
    "content": "「iPad 第 9 代 64G WiFi 深空灰」买家已支付 2199.00 元，请尽快约定交易时间。",
    "readFlag": false,
    "refId": 88,
    "createdAt": "2026-11-28T17:20:11"
  }
}
```

**备注**

- `data` 结构与 9.1 的单条通知完全一致，前端可直接 unshift 到列表顶部，不必再拉一次列表。
- 必须与 `NEW_MESSAGE` 分开处理：`NEW_MESSAGE` 追加聊天气泡并清会话未读；`NOTIFICATION` 只加通知红点 + toast，不要混进聊天窗口。
- 实时帧是「尽力投递」，对方离线就丢；上线后仍以 9.2 的数量和 9.1 的列表为准，不要靠本地累加长期维持计数。
- 推送时机必须在事务提交之后（可复用 `TransactionAfterCommitUtil.afterCommit`），否则前端收到帧立刻拉列表，可能读到尚未提交的数据。

## 附录 A：状态枚举与前后端映射

### A.1 订单状态

| 后端 `trade_order.status` | 含义 | 前端值 | 前端文案 |
| --- | --- | --- | --- |
| `PENDING_SELLER` | 待买家支付 | `PENDING_PAYMENT` | 待支付 |
| `AGREED` | 已付款，待卖家发货 | `PENDING_SHIP` | 待发货 |
| `DELIVERED` | 已发货，待确认收货 | `PAID` | 待收货 |
| `COMPLETED` | 交易完成 | `COMPLETED` | 已完成 |
| `CANCELLED` | 已取消 | `CANCELLED` | 已取消 |
| `REJECTED` | 卖家拒绝发货 | `REJECTED` | 已拒绝 |
| `EXPIRED` | 超时（当前未写入） | — | — |
| `DISPUTED` | 纠纷（当前未写入） | — | — |

### A.2 商品状态

| 值 | 含义 | 前端文案 |
| --- | --- | --- |
| `PENDING_REVIEW` | 待审核（发布/编辑后写入，先审后发） | 待审核 |
| `ON_SALE` | 在售（审核通过或卖家重新上架） | 在售 |
| `RESERVED` | 已下单锁定 | 交易中 |
| `SOLD` | 已售出（确认收货/系统自动确认写入） | 已售出 |
| `OFF_SHELF` | 已下架（卖家主动下架或系统过期下架） | 已下架 |
| `REJECTED` | 审核驳回（8.2 写入） | 已驳回 |
| `EXPIRED` | 已过期（上架满 60 天，`ItemExpireTask` 每小时扫描写入） | 已过期 |
| `BANNED` / `DELETED` | 封禁/删除（当前未写入） | — |

**可见性规则**：非卖家只能看到 `ON_SALE / RESERVED / SOLD`；卖家本人可看到自己商品的全部状态。商品列表只返回 `ON_SALE` 且未过期（`expire_at is null or expire_at > now()`）的商品，收藏列表只返回 `ON_SALE / RESERVED / SOLD`。

### A.3 商品成色

| 值 | 含义 |
| --- | --- |
| `BRAND_NEW` | 全新未拆 |
| `LIKE_NEW` | 九成新 |
| `GOOD` | 七成新 |
| `FAIR` | 五成新 |

### A.4 交付方式

| 值 | 含义 |
| --- | --- |
| `MEETUP` | 面交 |
| `DELIVERY` | 校内送达 |

### A.5 其他枚举

| 枚举 | 取值 |
| --- | --- |
| 分类状态 | `ENABLED` / `DISABLED` |
| 订单取消方 `cancelBy` | `BUYER` / `SELLER` / `SYSTEM` / `ADMIN` |
| 用户角色 | `STUDENT` / `ADMIN` / `SUPER_ADMIN` |
| 用户状态 | `ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED` |
| 会话状态 | `ACTIVE` / `CLOSED` |
| 消息类型 | `TEXT` / `IMAGE` / `SYSTEM` |
| 消息状态 | `NORMAL` / `BLOCKED` |
| 评价方向 | `BUYER_TO_SELLER` / `SELLER_TO_BUYER` |
| 评价状态 | `VISIBLE` / `HIDDEN` |
| 举报目标 | `ITEM` / `USER` / `MESSAGE` |
| 举报原因 | `PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER` |
| 举报状态 | `PENDING` / `ACCEPTED` / `REJECTED` |
| 举报处置 | `NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN` |

## 附录 B：订单状态机与时序

### B.1 状态机

```
                    买家下单 POST /orders
                              │
                              ▼
                    PENDING_SELLER（前端 PENDING_PAYMENT）
                      │                       │
      买家支付 pay     │                       │ 买家取消 cancel
                      ▼                       ▼
                  AGREED                CANCELLED
          （前端 PENDING_SHIP）      （商品恢复 ON_SALE）
            │               │
   卖家发货 ship │               │ 卖家拒绝 reject
            ▼               ▼
        DELIVERED         REJECTED
    （前端 PAID）      （商品恢复 ON_SALE）
            │
   买家确认 confirm / 48h 自动完成
            ▼
        COMPLETED（商品 SOLD）
```

### B.2 正常交易时序

| 步骤 | 操作方 | 接口 | 订单状态（后端 / 前端） | 商品状态 |
| --- | --- | --- | --- | --- |
| 1 | 买家 | `POST /orders` | `PENDING_SELLER` / 待支付 | `RESERVED` |
| 2 | 买家 | `POST /orders/{id}/pay` | `AGREED` / 待发货 | `RESERVED` |
| 3 | 卖家 | `POST /orders/{id}/ship` | `DELIVERED` / 待收货 | `RESERVED` |
| 4 | 买家 | `POST /orders/{id}/confirm` | `COMPLETED` / 已完成 | `SOLD` |

### B.3 异常分支

| 分支 | 触发 | 订单状态 | 商品状态 |
| --- | --- | --- | --- |
| 超时未支付 | 定时任务（每 10 分钟，创建超过 30 分钟） | `CANCELLED` | `ON_SALE` |
| 买家取消 | `POST /orders/{id}/cancel`（仅待支付） | `CANCELLED` | `ON_SALE` |
| 卖家拒绝发货 | `POST /orders/{id}/reject`（仅待发货） | `REJECTED` | `ON_SALE` |
| 超时未确认收货 | 定时任务（超过 `receive_deadline`） | `COMPLETED` | `SOLD` |

## 附录 C：遗留问题（代码 bug）

> 2026-12-03 第五轮核对：商品状态机、过期、上传、收藏、登录注册、评价、下单并发、通知与 WebSocket 已按最新代码校正，C.1 为已解决项，C.4 为仍未修复的行为/数据问题。

### C.1 已解决（代码修复，文档已同步）

| 原编号 | 问题 | 当前实现 |
| --- | --- | --- |
| C1 | 商品详情无 `categoryName` | `Item.categoryName` 已新增，详情实时填充 |
| C2 | 商品详情无 `activeOrderId` | `Item.activeOrderId` 已新增，按进行中订单实时填充 |
| C3 | 他人主页无 `onSaleCount`、`soldCount` | `OtherUserInfoVo` 已新增，按卖家实时统计 |
| C4 | 订单列表无 `completedAt`、`cancelReason` | `OrderPageVo` 已新增并填充 |
| C5 | 订单详情无平铺 `tradeMode` | 详情已返回 `tradeMode` 与 `commodityId`，前端读取平铺字段 |
| C6 | 收藏列表 `total` 为 `null` | 已改为 PageHelper 真实总数 |
| C7 | 收藏列表 `createdAt` 恒为 `null` | SQL 已查询 `i.created_at`，并新增 `status` 字段 |
| D3 | 收藏列表无 `sellerNickname` | 已新增，`nickname` 保留兼容 |
| D5 | 发布商品 `id` 恒为 `null` | 已回填真实商品 ID |
| D6 | 创建订单 `id` 恒为 `null` | 已回填真实订单 ID |
| D7 | 订单列表元素内冗余 `total` | 已删除，只保留顶层 `total` |
| O3 | `PATCH /commodities/{id}/status` 未传 `status` 触发 NPE | 返回“状态值不能为空”，且只允许 `ON_SALE ↔ OFF_SHELF` |
| O7 | 评价可重复提交、匿名未脱敏 | 同订单同评价人禁止重复；`anonymous = true` 返回“匿名用户”+ `null` 头像 |
| O10 | 订单动作不写通知、不推 WebSocket | 已实现：五类订单动作与两个定时任务均落库通知，事务提交后推送 `NOTIFICATION` 帧 |
| N1 | 商品永不过期 | 审核通过写 `expire_at = now + 60 天`，`ItemExpireTask` 每小时下架过期商品 |
| N2 | 非卖家可按 id 查看待审核/驳回商品 | 非卖家仅可见 `ON_SALE / RESERVED / SOLD` |
| N3 | 收藏列表可能展示已下架/过期商品 | 只返回 `ON_SALE / RESERVED / SOLD`，过期任务同步清收藏列表缓存 |
| N4 | 上传对象名无用户归属、未校验真实图片 | 改为 `uploads/{userId}/<uuid>.<ext>`，5MB + Content-Type + 魔数校验 |

### C.2 仍存在的 C 类（前端读取、后端不返回/为空）

| 编号 | 接口 | 前端读取 | 后端实际 | 表现 |
| --- | --- | --- | --- | --- |
| — | 暂无 | — | — | — |

### C.3 仍存在的 D 类（命名差异，未影响功能）

| 编号 | 位置 | 前端写法 | 后端实际 | 说明 |
| --- | --- | --- | --- | --- |
| D1 | `PUT /user/me` | 请求 `avatar` | 响应 `avatarUrl` | 前端 `api.js` 已归一化为 `avatar`，保持现状 |
| D2 | 收藏列表 | 商品主键 `id` | `itemId` | 前端 `itemId()` 已兼容 `id`/`itemId`/`commodityId` |
| D4 | 订单详情 | `commodityId` | 同时返回 `itemId` + `commodityId` | 两者同值，前端读 `commodityId` |

### C.4 其他行为/数据问题（仍未修复）

| 编号 | 问题 | 影响 |
| --- | --- | --- |
| O1 | 订单列表 `expireAt = createdAt + 30 分钟` | 与库中 `confirm_deadline`（24 小时）不一致，仅用于支付倒计时 |
| O2 | 支付后订单为 `AGREED`，商品仍为 `RESERVED` | 与前端「商品将变为已售出」文案不符 |
| O4 | `GET /users/{userId}` 返回学号与手机号未脱敏 | 隐私风险 |
| O5 | `GET /users/me/commodities` 不填充卖家昵称/头像 | 字段存在但恒为 `null`（本人页面无需展示） |
| O6 | `GET /users/{userId}/reviews` 按 `reviewer_id` 过滤 | 返回的是该用户「发出」的评价，不是「收到」的评价；前端用户主页需按此语义展示 |
| O8 | 发消息不回写会话摘要 | `last_message_at` / `last_message_preview` 停留在建会话时的「您与 xx 的会话」 |
| O9 | 会话列表无 `ORDER BY` | 按主键顺序返回，最新会话不一定排在最前，需前端自行排序 |
| O11 | `GET /users/{userId}` 未返回 `rating_avg`、`rating_count` | 前端无法展示平均星级与评价总数，只能显示评价条数 |
