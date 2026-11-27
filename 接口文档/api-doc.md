# CampusSwap 校园二手交易平台 接口文档

> 版本：v3.0（黑马点评风格统一模板）
> 事实来源：后端 `src/main/java/com/campusswap/`（Controller 映射、DTO、VO、Entity、Service 实现、Mapper XML）与前端 `nginx-config/campusswap-frontend/assets/js/app.js`、`api.js` 实际读取的字段。
> 覆盖：45 个接口。已实现 26 个（示例基于真实代码结构）；未实现 19 个（会话消息、评价、举报、管理，给出设计契约并标注【未实现】）。

## 目录

- [通用说明](#通用说明)
- [一、用户模块（6 个）](#一用户模块6-个)
- [二、商品模块（11 个）](#二商品模块11-个)
- [三、订单模块（8 个）](#三订单模块8-个)
- [四、会话与消息模块（6 个，未实现）](#四会话与消息模块6-个未实现)
- [五、评价模块（4 个，未实现）](#五评价模块4-个未实现)
- [六、举报模块（2 个，未实现）](#六举报模块2-个未实现)
- [七、管理模块（7 个，未实现）](#七管理模块7-个未实现)
- [八、文件上传模块（1 个）](#八文件上传模块1-个)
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

- token 存于 Redis `login:token:<token>`，值为用户 ID；有效期 3600 分钟，每次命中有效 token 自动续期 1 小时。
- 白名单（无需登录）：`/auth/register`、`/auth/login`、`/categories`、`/commodities`、`/commodities/{id}`、`/users/{userId}`。
- `/user/me`、`/users/me/commodities`、`/users/me/favorites`、所有写操作与订单接口均需登录。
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
| 缺少必填 Query 参数 | 400 | Spring Boot 默认错误体（`timestamp/status/error/path`），无 `success` 字段 |
| 路径不存在 / 方法不支持 | 404 / 405 | Spring Boot 默认错误体，无 `success` 字段 |
| 参数类型不匹配 | 200 | `{"success":false,"errorMsg":"参数类型错误: 参数名",...}` |
| 未捕获运行时异常 | 200 | `{"success":false,"errorMsg":"服务器异常",...}` |

> 前端 `api.js` 遇到无 `success` 字段的响应会提示「接口响应格式不正确」或「接口异常（HTTP 4xx）」，因此标注为「必填」的参数必须传齐。

### 5. 分页与排序

- Query 参数固定为 `page`（从 1 开始）与 `size`。
- 分页接口的 `data` 是**当前页数组**，`total` 在**响应顶层**，不是 `{records, total}` 包装。
- 例外：`GET /users/me/favorites` 的 `total` 为 `null`，前端以 `data.length` 兜底。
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
| 4.1 | 会话 | POST | `/api/v1/conversations` | 未实现 |
| 4.2 | 会话 | GET | `/api/v1/conversations` | 未实现 |
| 4.3 | 会话 | GET | `/api/v1/conversations/{conversationId}` | 未实现 |
| 4.4 | 会话 | GET | `/api/v1/conversations/{conversationId}/messages` | 未实现 |
| 4.5 | 会话 | POST | `/api/v1/conversations/{conversationId}/messages` | 未实现 |
| 4.6 | 会话 | POST | `/api/v1/conversations/{conversationId}/read` | 未实现 |
| 5.1 | 评价 | POST | `/api/v1/orders/{orderId}/reviews` | 未实现 |
| 5.2 | 评价 | GET | `/api/v1/orders/{orderId}/reviews` | 未实现 |
| 5.3 | 评价 | GET | `/api/v1/commodities/{commodityId}/reviews` | 未实现 |
| 5.4 | 评价 | GET | `/api/v1/users/{userId}/reviews` | 未实现 |
| 6.1 | 举报 | POST | `/api/v1/reports` | 未实现 |
| 6.2 | 举报 | GET | `/api/v1/reports` | 未实现 |
| 7.1 | 管理 | GET | `/api/v1/admin/commodities/pending` | 未实现 |
| 7.2 | 管理 | POST | `/api/v1/admin/commodities/{id}/audit` | 未实现 |
| 7.3 | 管理 | GET | `/api/v1/admin/reports` | 未实现 |
| 7.4 | 管理 | POST | `/api/v1/admin/reports/{id}/handle` | 未实现 |
| 7.5 | 管理 | GET | `/api/v1/admin/users` | 未实现 |
| 7.6 | 管理 | POST | `/api/v1/admin/users/{id}/ban` | 未实现 |
| 7.7 | 管理 | POST | `/api/v1/admin/users/{id}/unban` | 未实现 |
| 8.1 | 文件 | POST | `/api/v1/files/images` | 已实现 |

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
| passwordHash | string | 是 | 密码明文（后端与 `user.password_hash` 直接比对） |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": "3f2c9a7e4b1d4c0e8a6f5d3b2c1e0a9f",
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
| false | 密码错误,请重新输入 | 密码与库中不一致 |

**备注**

- 先查 Redis（`login:user:nick:<昵称>`、`login:user:no:<学号>`），未命中再查 `user` 表。
- 密码为明文比对，未使用 BCrypt 校验。

### 1.2 用户注册

创建账号并直接返回登录 token（注册即登录）。

**【已实现】** 后端已实现，以下请求参数与响应字段均来自真实代码。

**请求方式**：`POST`

**请求路径**：`/api/v1/auth/register`

**请求参数**

Body（`application/json`）：

| 参数名 | 类型 | 是否必填 | 说明 |
| --- | --- | --- | --- |
| studentNo | string | 是 | 学号，全局唯一；前端作为「用户名」 |
| nickname | string | 是 | 昵称，全局唯一 |
| phone | string | 否 | 手机号 |
| passwordHash | string | 是 | 密码明文，原样入库 |
| campus | string | 否 | 校区 |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "token": "9b1d2f7a5e6c4a3b8d0f1e2c3b4a5968",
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

**备注**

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
| page | integer | 否 | 页码，默认 1 |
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
| data[].expireAt | string | 过期时间（发布后 60 天） |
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

- 只返回 `deleted = 0 AND status = 'ON_SALE'` 的商品。
- 图片与卖家信息均为批量查询，无 N+1 问题。
- `condition` 字段在 SQL 中已加反引号，成色筛选可正常执行。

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
| false | 商品不存在 | 商品不存在或 `deleted = 1` |

**备注**

- 白名单接口，可匿名访问。
- 缓存：Redis `commodity:<id>`，30 分钟；收藏、编辑、删除、上下架会主动清理。
- **不返回** `categoryName` 与 `activeOrderId`，前端读取这两个字段会得到 `undefined`（见附录 C）。

**注意**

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
| false | 至少上传一张图片 | `images` 为空 |
| false | 请上传商品封面 | `images[0]` 为空串 |
| false | 请选择商品分类 | `categoryId` 为空或分类不存在 |
| false | 商品分类格式错误 | `categoryId` 不是数字 |

**备注**

- 商品真实落库，但响应 `id` 为 `null`，前端发布成功后回到首页而不是详情页。
- 事务提交后清理「我的商品」与分类列表缓存。

**注意**

- 发布成功后 `data.id` 为真实商品 ID，前端可直接跳转 `#/item/{id}`；`status`、`publishedAt`、`createdAt`、`updatedAt` 仍未回填，为 `null`。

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
| title | string | 否 | 标题，为空则不更新 |
| description | string | 否 | 描述 |
| price | number | 否 | 售价 |
| originalPrice | number | 否 | 原价 |
| categoryId | string | 否 | 分类 ID |
| condition | string | 否 | 成色 |
| campus | string | 否 | 校区 |
| tradeMode | string | 否 | 交付方式 |
| location | string | 否 | 交付地点 |
| images | string[] | 是 | 新图片数组，至少 1 张，全量替换旧图 |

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
| false | 至少上传一张图片 | `images` 为空（此时商品字段已更新，但图片未替换） |

**备注**

- 事务提交后会删除旧 OSS 图片，并清理 `commodity:<id>`、我的商品与分类列表缓存。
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
| status | string | 是 | `ON_SALE` / `OFF_SHELF` / `SOLD` |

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
| false | 状态值无效，可选：ON_SALE / OFF_SHELF / SOLD | 传入其它值 |
| false | 服务器异常 | **未传 `status`**（`switch(null)` 触发 NPE） |

**备注**

- `status` 必须放在 Query，不能放在 JSON body，否则后端拿到 `null`。
- 更新成功后清理商品缓存与列表缓存。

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
| status | string | 否 | 商品状态过滤，空串表示全部 |
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，Controller 默认 50 |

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
| data[].status | string | `ON_SALE` / `OFF_SHELF` / `SOLD` / `RESERVED` |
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

- 取消后清理该用户所有收藏标记与收藏列表缓存，并清理商品缓存。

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
      "tradeMode": "MEETUP",
      "campus": "紫金港校区",
      "coverUrl": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/a1.jpg",
      "createdAt": null,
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
| data[].tradeMode | string | 交付方式 |
| data[].campus | string | 校区 |
| data[].coverUrl | string | 封面图 |
| data[].createdAt | null | SQL 未查询该列，**恒为 `null`** |
| data[].nickname | string | 卖家昵称（兼容字段，与 `sellerNickname` 同值） |
| data[].sellerNickname | string | 卖家昵称（新增标准字段） |
| data[].favoriteCount | integer | 商品收藏数 |
| total | integer | 收藏总数（PageHelper 统计的真实值） |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |

**备注**

- 未使用 PageHelper 的 total，前端只能以 `data.length` 兜底，分页不可靠（见附录 C）。
- 无 `status`、`images`、`sellerId` 字段，前端卡片按成色替代状态标签。

**注意**

- `sellerNickname` 为本轮新增的标准字段，`nickname` 作为旧字段保留，两者取值相同；前端 `it.sellerNickname || it.nickname` 兼容读取。
- 商品主键仍叫 `itemId`（商品模块叫 `id`），前端 `itemId()` 已兼容 `id`/`itemId`/`commodityId`。
- `createdAt` 仍为 `null`（SQL 未查询该列）。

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
| false | 不能购买自己的商品 | 卖家就是当前用户 |

**备注**

- 下单成功后商品 `status` 置为 `RESERVED`，订单进入 30 分钟支付窗口。
- 未支付订单由定时任务每 10 分钟扫描并自动取消（`CANCELLED`），商品恢复 `ON_SALE`。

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

## 四、会话与消息模块（6 个，未实现）

> 本模块 6 个接口后端均未实现：`ConversationController` 仅有类级 `@RequestMapping("/conversation")`，`MessageController` 仅有 `/message`，没有方法映射。前端消息页当前使用本地 Mock，未调用这些接口。
> 以下为**设计契约**：路径、字段与前端页面读取的字段（`peerName`、`peerAvatar`、`itemTitle`、`lastMessagePreview`、`lastMessageAt`、`unread`、`senderId`、`content`、`createdAt`）保持一致，便于后续直接接入。

### 4.1 创建会话

围绕某个商品与对方建立（或复用）一个聊天会话。

**【未实现】** 当前调用：已登录返回 HTTP 404 默认错误体；未登录返回 HTTP 401。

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
| data.lastMessagePreview | string | 最后一条消息摘要，新会话为 `null` |
| data.lastMessageAt | string | 最后消息时间，新会话为 `null` |
| data.unread | integer | 当前用户未读数 |
| data.status | string | `ACTIVE` / `CLOSED` |
| data.createdAt | string | 创建时间 |
| total | null | 固定 `null` |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 商品不存在 | `commodityId` 无效 |
| false | 不能与自己发起会话 | `peerId` 等于当前用户 |
| false | 会话已关闭 | 已存在会话但状态为 `CLOSED` |

**备注**

- 同一商品 + 同一买卖双方只保留一个会话，重复创建返回已有会话。
- 未实现前，前端使用 `CampusMock.chat` 在 localStorage 中模拟。

### 4.2 我的会话列表

分页返回当前用户参与的所有会话，按最后消息时间倒序。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 20 |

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

**【未实现】** 当前调用返回 HTTP 404。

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

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1（按时间倒序取页，前端再反转） |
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
      "type": "TEXT",
      "content": "同学你好，这台 iPad 还在吗？",
      "status": "NORMAL",
      "createdAt": "2026-11-23T19:05:00"
    },
    {
      "id": 9002,
      "conversationId": 301,
      "senderId": 1,
      "senderName": "小满",
      "type": "TEXT",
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

**【未实现】** 当前调用返回 HTTP 404。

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
| content | string | 是 | 消息内容，文本不超过 500 字；图片类型时为 URL |
| type | string | 否 | `TEXT`（默认）/ `IMAGE` |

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
    "type": "TEXT",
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

- 发送成功后应更新会话的 `last_message_at`、`last_message_preview`，并给对方未读数 +1。
- 前端当前在发送后本地追加气泡，接入后改为使用接口返回值。

### 4.6 标记会话已读

把当前用户在该会话的未读数清零。

**【未实现】** 当前调用返回 HTTP 404。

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

## 五、评价模块（4 个，未实现）

> `ReviewController` 仅有类级 `@RequestMapping("/review")`，4 个接口均未实现，当前调用返回 404。

### 5.1 提交评价

订单完成后，买卖双方互相评价。

**【未实现】** 当前调用返回 HTTP 404。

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
| data.reviewerNickname | string | 评价人昵称，匿名时返回「匿名用户」 |
| data.reviewerAvatar | string | 评价人头像，匿名时为空串 |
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
| false | 订单未完成，暂不能评价 | 订单状态不是 `COMPLETED` |
| false | 无权评价该订单 | 当前用户不是买卖双方 |
| false | 已评价，请勿重复提交 | 同一用户对同一订单已评价 |
| false | 评分需在 1~5 之间 | `rating` 越界 |

**备注**

- 每个订单双方各可评价一次。
- 评价写入后应更新被评价人的 `rating_avg`、`rating_count`。

### 5.2 查看订单评价

查看某订单下双方的评价。

**【未实现】** 当前调用返回 HTTP 404。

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
  "total": 2
}
```

**响应字段说明**

| 字段名 | 类型 | 说明 |
| --- | --- | --- |
| data[] | object | 评价对象，字段同 5.1 |
| total | integer | 该订单评价条数（最多 2 条） |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 订单不存在 | 订单 ID 无效 |
| false | 无权查看该订单 | 当前用户不是买卖双方 |

**备注**

- 只返回 `status = VISIBLE` 的评价。

### 5.3 商品评价列表

分页查看某商品收到的评价（买家对卖家的评价）。

**【未实现】** 当前调用返回 HTTP 404（该路径在拦截器白名单内，但仍无映射）。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 10 |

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

### 5.4 用户收到的评价

分页查看某用户收到的评价。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 10 |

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
| total | integer | 该用户收到的评价总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 用户不存在 | 用户 ID 无效 |

**备注**

- 平均星级与评价数建议直接使用 `GET /users/{userId}` 扩展字段，避免前端二次计算。

## 六、举报模块（2 个，未实现）

> `ReportController` 仅有类级 `@RequestMapping("/report")`，2 个接口均未实现，当前调用返回 404。

### 6.1 提交举报

举报商品、用户或消息。

**【未实现】** 当前调用返回 HTTP 404。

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
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 举报目标不存在 | `targetId` 无效 |
| false | 不能举报自己 | `targetType = USER` 且目标是自己 |
| false | 请选择举报原因 | `reasonType` 为空 |
| false | 请勿重复举报 | 同一目标在 24 小时内已举报 |

**备注**

- 举报后商品 `report_count + 1`。
- 前端管理页占位数据中的 `type`、`target`、`reason`、`time` 分别对应 `targetType`、`targetTitle`、`reasonType`、`createdAt`。

### 6.2 我的举报记录

分页查看当前用户提交的举报。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 10 |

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

## 七、管理模块（7 个，未实现）

> 管理接口全部未实现（`AdminLogController` 仅有 `/admin-log` 类级映射），当前调用返回 404。前端管理页为 P1 占位，未接入。以下为设计契约，统一要求 `role = ADMIN` 或 `SUPER_ADMIN`，否则返回 `success:false`。

### 7.1 待审核商品队列

分页查看待审核商品。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 20 |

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

- 当前商品发布流程直接置 `ON_SALE`，并未写入 `PENDING_REVIEW`，该队列需配合「先审后发」改造。

### 7.2 审核商品

通过或驳回待审核商品。

**【未实现】** 当前调用返回 HTTP 404。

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

- 通过后商品置 `ON_SALE`；驳回后置 `REJECTED` 并记录原因。
- 操作应写入管理审计日志。

### 7.3 举报处理队列

分页查看待处理举报。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 20 |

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
| data[].targetTitle | string | 目标标题/昵称（前端管理页 `target`） |
| data[].reasonType | string | 举报原因（前端管理页 `reason`） |
| data[].description | string | 补充说明 |
| data[].evidenceUrls | string[] | 证据图 |
| data[].status | string | 处理状态 |
| data[].createdAt | string | 举报时间（前端管理页 `time`） |
| total | integer | 举报总数 |

**失败情况**

| success | errorMsg | 触发条件 |
| --- | --- | --- |
| false | 请先登录 | 未携带 token（HTTP 401） |
| false | 无权限访问 | 非管理员 |

**备注**

- 建议按 `createdAt` 升序，先到先处理。

### 7.4 处理举报

对举报作出受理/驳回与处置动作。

**【未实现】** 当前调用返回 HTTP 404。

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

### 7.5 用户列表

分页查看平台用户。

**【未实现】** 当前调用返回 HTTP 404。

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
| page | integer | 否 | 页码，默认 1 |
| size | integer | 否 | 每页条数，默认 20 |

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

- 手机号等敏感字段仅管理端可见。

### 7.6 封禁用户

封禁或限制用户账号。

**【未实现】** 当前调用返回 HTTP 404。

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
| durationDays | integer | 否 | 封禁天数；不传表示永久 |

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

### 7.7 解封用户

解除用户封禁。

**【未实现】** 当前调用返回 HTTP 404。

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

## 八、文件上传模块（1 个）

### 8.1 上传图片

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
| file | file | 是 | 图片文件，单文件上限 5MB |

**响应示例**

```json
{
  "success": true,
  "errorMsg": null,
  "data": {
    "url": "https://campus-swap-26dyq.oss-cn-beijing.aliyuncs.com/uploads/7f3c1a2b9d8e4f60a1b2c3d4e5f60718.jpg"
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
| false | 服务器异常 | 文件超过 5MB、OSS 上传失败等未捕获异常 |

**备注**

- 对象名为 `uploads/<uuid>.<ext>`，`Content-Type` 按真实文件类型设置。
- bucket `campus-swap-26dyq`，地域 `cn-beijing`。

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
| `PENDING_REVIEW` | 待审核（当前未写入） | — |
| `ON_SALE` | 在售 | 在售 |
| `RESERVED` | 已下单锁定 | — |
| `SOLD` | 已售出 | 已售出 |
| `OFF_SHELF` | 已下架 | 已下架 |
| `REJECTED` / `EXPIRED` / `BANNED` / `DELETED` | 驳回/过期/封禁/删除（当前未写入） | — |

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

> 2026-11-23 第二轮核对：代码已完成一批字段修复，下列 C.1 为已解决项，C.2/C.3 为仍存在的差异。

### C.1 已解决（本轮代码修复，文档已同步）

| 原编号 | 问题 | 当前实现 |
| --- | --- | --- |
| C1 | 商品详情无 `categoryName` | `Item.categoryName` 已新增，详情实时填充 |
| C2 | 商品详情无 `activeOrderId` | `Item.activeOrderId` 已新增，按进行中订单实时填充 |
| C3 | 他人主页无 `onSaleCount`、`soldCount` | `OtherUserInfoVo` 已新增，按卖家实时统计 |
| C4 | 订单列表无 `completedAt`、`cancelReason` | `OrderPageVo` 已新增并填充 |
| C5 | 订单详情无平铺 `tradeMode` | 详情已返回 `tradeMode` 与 `commodityId`，前端读取平铺字段 |
| C6 | 收藏列表 `total` 为 `null` | 已改为 PageHelper 真实总数 |
| D3 | 收藏列表无 `sellerNickname` | 已新增，`nickname` 保留兼容 |
| D5 | 发布商品 `id` 恒为 `null` | 已回填真实商品 ID |
| D6 | 创建订单 `id` 恒为 `null` | 已回填真实订单 ID |
| D7 | 订单列表元素内冗余 `total` | 已删除，只保留顶层 `total` |

### C.2 仍存在的 C 类（前端读取、后端不返回/为空）

| 编号 | 接口 | 前端读取 | 后端实际 | 表现 |
| --- | --- | --- | --- | --- |
| C7 | `GET /users/me/favorites` | `it.createdAt` | SQL 未查询该列，恒为 `null` | 收藏卡片不显示发布时间 |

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
| O3 | `PATCH /commodities/{id}/status` 未传 `status` 触发 NPE | 返回「服务器异常」而非参数校验提示 |
| O4 | `GET /users/{userId}` 返回学号与手机号未脱敏 | 隐私风险 |
| O5 | `GET /users/me/commodities` 不填充卖家昵称/头像 | 字段存在但恒为 `null`（本人页面无需展示） |
