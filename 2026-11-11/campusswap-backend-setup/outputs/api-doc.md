# CampusSwap 校园二手交易平台接口文档

> 数据源：`outputs/openapi.json`（49 个操作、58 个 schema）
> 覆盖范围：openapi.json 中全部 49 个操作

## 目录

- **一、用户模块（6 个）**
  - [1.1 用户注册（免登录）](#api-1-1)
  - [1.2 用户登录（免登录）](#api-1-2)
  - [1.3 退出登录](#api-1-3)
  - [1.4 获取当前登录用户信息](#api-1-4)
  - [1.5 修改个人资料](#api-1-5)
  - [1.6 查看他人公开主页（免登录）](#api-1-6)
- **二、商品模块（12 个）**
  - [2.1 获取商品分类列表（免登录）](#api-2-1)
  - [2.2 商品列表与搜索（免登录）](#api-2-2)
  - [2.3 商品详情（免登录）](#api-2-3)
  - [2.4 发布商品](#api-2-4)
  - [2.5 编辑商品](#api-2-5)
  - [2.6 修改商品上下架状态](#api-2-6)
  - [2.7 删除商品](#api-2-7)
  - [2.8 我发布的商品](#api-2-8)
  - [2.9 上传图片](#api-2-9)
  - [2.10 收藏商品](#api-2-10)
  - [2.11 取消收藏](#api-2-11)
  - [2.12 我的收藏列表](#api-2-12)
- **三、订单模块（6 个）**
  - [3.1 创建订单](#api-3-1)
  - [3.2 我的订单列表](#api-3-2)
  - [3.3 订单详情](#api-3-3)
  - [3.4 支付订单（模拟支付）](#api-3-4)
  - [3.5 取消订单](#api-3-5)
  - [3.6 确认收货](#api-3-6)
- **四、消息模块（6 个）**
  - [4.1 创建会话](#api-4-1)
  - [4.2 我的会话列表](#api-4-2)
  - [4.3 会话详情](#api-4-3)
  - [4.4 拉取消息列表](#api-4-4)
  - [4.5 发送消息](#api-4-5)
  - [4.6 标记会话已读](#api-4-6)
- **五、评价模块（4 个）**
  - [5.1 提交评价](#api-5-1)
  - [5.2 查看订单评价](#api-5-2)
  - [5.3 商品评价列表（免登录）](#api-5-3)
  - [5.4 用户收到的评价（免登录）](#api-5-4)
- **六、举报模块（2 个）**
  - [6.1 提交举报](#api-6-1)
  - [6.2 我的举报记录](#api-6-2)
- **七、管理模块（13 个）**
  - [7.1 待审核商品队列](#api-7-1)
  - [7.2 审核商品](#api-7-2)
  - [7.3 强制下架商品](#api-7-3)
  - [7.4 举报处理队列](#api-7-4)
  - [7.5 处理举报](#api-7-5)
  - [7.6 用户查询](#api-7-6)
  - [7.7 封禁用户](#api-7-7)
  - [7.8 解封用户](#api-7-8)
  - [7.9 分类列表（含停用）](#api-7-9)
  - [7.10 新增分类](#api-7-10)
  - [7.11 修改分类](#api-7-11)
  - [7.12 删除分类](#api-7-12)
  - [7.13 数据概览](#api-7-13)

## 通用说明

### Base URL

- 本地后端地址：`http://localhost:8080/api/v1`
- context path：`/api/v1`
- 前端经 nginx（8082）访问时，`/api/v1` 原样反向代理到后端 8080，不做路径重写。

### 鉴权方式

除标注为“否（游客可访问）”的接口外，其余接口均需在请求头携带 JWT：

```http
Authorization: Bearer <accessToken>
```

`accessToken` 由登录或注册接口返回，默认有效期 7 天。

### 统一响应结构

后端统一返回如下结构，HTTP 状态码始终为 `200`，成功与否看 `success`：

| 名称 | 类型 | 是否可空 | 说明 |
| --- | --- | --- | --- |
| `success` | `boolean` | 否 | `true` 表示成功，`false` 表示失败 |
| `errorMsg` | `string` | 是 | 失败提示文案，成功时为 `null` |
| `data` | `object / array / null` | 是 | 业务数据，失败时为 `null` |
| `total` | `integer` | 是 | 分页/列表总条数，非分页接口为 `null` |

成功示例：

```json
{ "success": true, "errorMsg": null, "data": { }, "total": null }
```

失败示例：

```json
{ "success": false, "errorMsg": "密码错误,请重新输入", "data": null, "total": null }
```

### 分页约定

分页接口统一使用 Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始，默认 `1` |
| `size` | `integer` | 否 | 每页条数，默认 `20`，最大 `50` |

分页响应的 `data` 直接是当前页数组，总条数放在顶层 `total`，不再返回 `pages` / `current` / `size`。

### 失败约定

失败时 HTTP 状态码仍为 `200`，通过 `success=false` 与 `errorMsg` 判断，常见文案：

| `errorMsg` | 说明 |
| --- | --- |
| `用户不存在` | 账号不存在，或 Token 已失效 |
| `密码错误,请重新输入` | 密码不匹配 |
| `学号已被注册` / `昵称已被使用` | 唯一性冲突 |
| `未登录,无法登出` | 未携带有效 Token |
| `服务器异常` | 后端未捕获异常 |

鉴权头为 `Authorization: Bearer <token>`，`token` 取自登录/注册接口返回的 `data.token`。

### 字段约定

- 金额单位为元，时间格式为 ISO-8601（`Asia/Shanghai`），例如 `2026-11-11T10:00:00+08:00`。
- 路径参数中的 `{id}`、`{userId}`、`{orderId}` 等均为字符串形式的数字 ID。
- 未登录可访问的接口共 8 个，已在目录中标注“免登录”。

<a id="module-1"></a>
## 一、用户模块（6 个）

<a id="api-1-1"></a>
### 1.1 用户注册

**请求路径**：`/auth/register`

**请求方式**：`POST`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `username` | `string` | 是 | 学号/用户名，全局唯一，4~20 位；示例：`2023010101` |
| `nickname` | `string` | 是 | 昵称，2~20 位，需通过敏感词校验；示例：`小明` |
| `phone` | `string` | 是 | 手机号，全局唯一，11 位；示例：`13800138000` |
| `password` | `string` | 是 | 登录密码，8~32 位，需包含字母与数字；示例：`Passw0rd!` |
| `campus` | `string` | 否 | 校区，可选；示例：`主校区` |

请求示例：

```json
{
  "username": "2023010101",
  "nickname": "小明",
  "phone": "13800138000",
  "password": "Passw0rd!",
  "campus": "主校区"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `accessToken` | `string` | JWT 访问令牌，放在 Authorization: Bearer <token> 中；示例：`eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMDAwMSJ9.abc123` |
| `tokenType` | `string` | 令牌类型，固定为 Bearer；示例：`Bearer` |
| `expiresIn` | `integer` | 有效期（秒），默认 7 天；示例：`604800` |
| `user` | `UserVO` | 当前登录用户信息 |
| `user.id` | `string` | 用户 ID；示例：`10001` |
| `user.username` | `string` | 学号/用户名；示例：`2023010101` |
| `user.nickname` | `string` | 昵称；示例：`小明` |
| `user.avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `user.phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `user.campus` | `string` | 校区；示例：`主校区` |
| `user.bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `user.creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `user.createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMDAwMSJ9.abc123",
    "tokenType": "Bearer",
    "expiresIn": 604800,
    "user": {
      "id": "10001",
      "username": "2023010101",
      "nickname": "小明",
      "avatar": "https://cdn.example.com/avatar/10001.png",
      "phone": "138****8000",
      "campus": "主校区",
      "bio": "数码爱好者，交易爽快",
      "creditScore": 100,
      "createdAt": "2026-09-01T09:00:00+08:00"
    }
  }
}
```

---

<a id="api-1-2"></a>
### 1.2 用户登录

**请求路径**：`/auth/login`

**请求方式**：`POST`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `account` | `string` | 是 | 用户名或手机号；示例：`2023010101` |
| `password` | `string` | 是 | 登录密码；示例：`Passw0rd!` |

请求示例：

```json
{
  "account": "2023010101",
  "password": "Passw0rd!"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `accessToken` | `string` | JWT 访问令牌，放在 Authorization: Bearer <token> 中；示例：`eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMDAwMSJ9.abc123` |
| `tokenType` | `string` | 令牌类型，固定为 Bearer；示例：`Bearer` |
| `expiresIn` | `integer` | 有效期（秒），默认 7 天；示例：`604800` |
| `user` | `UserVO` | 当前登录用户信息 |
| `user.id` | `string` | 用户 ID；示例：`10001` |
| `user.username` | `string` | 学号/用户名；示例：`2023010101` |
| `user.nickname` | `string` | 昵称；示例：`小明` |
| `user.avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `user.phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `user.campus` | `string` | 校区；示例：`主校区` |
| `user.bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `user.creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `user.createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMDAwMSJ9.abc123",
    "tokenType": "Bearer",
    "expiresIn": 604800,
    "user": {
      "id": "10001",
      "username": "2023010101",
      "nickname": "小明",
      "avatar": "https://cdn.example.com/avatar/10001.png",
      "phone": "138****8000",
      "campus": "主校区",
      "bio": "数码爱好者，交易爽快",
      "creditScore": 100,
      "createdAt": "2026-09-01T09:00:00+08:00"
    }
  }
}
```

---

<a id="api-1-3"></a>
### 1.3 退出登录

**请求路径**：`/auth/logout`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="api-1-4"></a>
### 1.4 获取当前登录用户信息

**请求路径**：`/users/me`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 用户 ID；示例：`10001` |
| `username` | `string` | 学号/用户名；示例：`2023010101` |
| `nickname` | `string` | 昵称；示例：`小明` |
| `avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `campus` | `string` | 校区；示例：`主校区` |
| `bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "10001",
    "username": "2023010101",
    "nickname": "小明",
    "avatar": "https://cdn.example.com/avatar/10001.png",
    "phone": "138****8000",
    "campus": "主校区",
    "bio": "数码爱好者，交易爽快",
    "creditScore": 100,
    "createdAt": "2026-09-01T09:00:00+08:00"
  }
}
```

---

<a id="api-1-5"></a>
### 1.5 修改个人资料

**请求路径**：`/users/me`

**请求方式**：`PUT`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `nickname` | `string` | 否 | 昵称，2~20 位；示例：`小明` |
| `avatar` | `string` | 否 | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `bio` | `string` | 否 | 个人简介；示例：`数码爱好者，交易爽快` |
| `campus` | `string` | 否 | 校区；示例：`主校区` |

请求示例：

```json
{
  "nickname": "小明",
  "avatar": "https://cdn.example.com/avatar/10001.png",
  "bio": "数码爱好者，交易爽快",
  "campus": "主校区"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 用户 ID；示例：`10001` |
| `username` | `string` | 学号/用户名；示例：`2023010101` |
| `nickname` | `string` | 昵称；示例：`小明` |
| `avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `campus` | `string` | 校区；示例：`主校区` |
| `bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "10001",
    "username": "2023010101",
    "nickname": "小明",
    "avatar": "https://cdn.example.com/avatar/10001.png",
    "phone": "138****8000",
    "campus": "主校区",
    "bio": "数码爱好者，交易爽快",
    "creditScore": 100,
    "createdAt": "2026-09-01T09:00:00+08:00"
  }
}
```

---

<a id="api-1-6"></a>
### 1.6 查看他人公开主页

**请求路径**：`/users/{userId}`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `userId` | `string` | 是 | 用户 ID；示例：`10001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 用户 ID；示例：`10001` |
| `nickname` | `string` | 昵称；示例：`小明` |
| `avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `campus` | `string` | 校区；示例：`主校区` |
| `bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `creditScore` | `integer` | 信用分；示例：`100` |
| `onSaleCount` | `integer` | 在售商品数；示例：`6` |
| `soldCount` | `integer` | 累计卖出数；示例：`12` |
| `registeredAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "10001",
    "nickname": "小明",
    "avatar": "https://cdn.example.com/avatar/10001.png",
    "campus": "主校区",
    "bio": "数码爱好者，交易爽快",
    "creditScore": 100,
    "onSaleCount": 6,
    "soldCount": 12,
    "registeredAt": "2026-09-01T09:00:00+08:00"
  }
}
```

---

<a id="module-2"></a>
## 二、商品模块（12 个）

<a id="api-2-1"></a>
### 2.1 获取商品分类列表

**请求路径**：`/categories`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `array<Category>` | 业务数据，结构见下表 |

`data` 数组元素字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 分类 ID；示例：`101` |
| `name` | `string` | 分类名称；示例：`手机` |
| `parentId` | `string` | 父分类 ID，顶级为 0；示例：`1` |
| `level` | `integer` | 层级，1 或 2；示例：`2` |
| `icon` | `string` | 图标地址或 emoji；示例：`📱` |
| `sort` | `integer` | 排序值，升序展示；示例：`10` |
| `itemCount` | `integer` | 在售商品数；示例：`36` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": [
    {
      "id": "101",
      "name": "手机",
      "parentId": "1",
      "level": 2,
      "icon": "📱",
      "sort": 10,
      "itemCount": 36
    }
  ]
}
```

---

<a id="api-2-2"></a>
### 2.2 商品列表与搜索

**请求路径**：`/commodities`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `keyword` | `string` | 否 | 关键词，匹配标题与描述；示例：`iPad` |
| `categoryId` | `string` | 否 | 分类 ID，含二级分类；示例：`103` |
| `minPrice` | `number` | 否 | 最低价格（元）；示例：`0` |
| `maxPrice` | `number` | 否 | 最高价格（元）；示例：`5000` |
| `condition` | `string` | 否 | 成色筛选；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `campus` | `string` | 否 | 校区筛选；示例：`主校区` |
| `tradeType` | `string` | 否 | 交易方式筛选；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `sort` | `string` | 否 | 排序方式：latest 最新、price_asc 价格升序、price_desc 价格降序、hot 最热；可选值：`latest` / `price_asc` / `price_desc` / `hot`；示例：`latest`；默认：`latest` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`128` |
| `pages` | `integer` | 总页数；示例：`7` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<CommodityVO>` | 当前页商品列表 |
| `records[].id` | `string` | 商品 ID；示例：`20001` |
| `records[].title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `records[].description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `records[].price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `records[].originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `records[].cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].images` | `array<string>` | 图片 URL 列表 |
| `records[].categoryId` | `string` | 分类 ID；示例：`103` |
| `records[].categoryName` | `string` | 分类名称；示例：`平板` |
| `records[].condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `records[].tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `records[].campus` | `string` | 校区；示例：`主校区` |
| `records[].tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `records[].status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `records[].favoriteCount` | `integer` | 收藏数；示例：`8` |
| `records[].viewCount` | `integer` | 浏览数；示例：`126` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `records[].createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `records[].updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 128,
    "pages": 7,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "20001",
        "title": "九成新 iPad Air 5",
        "description": "2024 年购入，日常看网课用，无磕碰。",
        "price": 2899.0,
        "originalPrice": 4399.0,
        "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "images": [
          "https://cdn.example.com/imgs/ipad-1.jpg"
        ],
        "categoryId": "103",
        "categoryName": "平板",
        "condition": "LIKE_NEW",
        "tradeType": "MEETUP",
        "campus": "主校区",
        "tradePlace": "图书馆一楼大厅",
        "status": "ON_SALE",
        "favoriteCount": 8,
        "viewCount": 126,
        "sellerId": "10001",
        "sellerNickname": "小明",
        "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
        "favorited": false,
        "createdAt": "2026-11-10T16:20:00+08:00",
        "updatedAt": "2026-11-10T16:20:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-2-3"></a>
### 2.3 商品详情

**请求路径**：`/commodities/{id}`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |
| `sellerProfile` | `UserProfileVO` | 卖家公开主页 |
| `sellerProfile.id` | `string` | 用户 ID；示例：`10001` |
| `sellerProfile.nickname` | `string` | 昵称；示例：`小明` |
| `sellerProfile.avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `sellerProfile.campus` | `string` | 校区；示例：`主校区` |
| `sellerProfile.bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `sellerProfile.creditScore` | `integer` | 信用分；示例：`100` |
| `sellerProfile.onSaleCount` | `integer` | 在售商品数；示例：`6` |
| `sellerProfile.soldCount` | `integer` | 累计卖出数；示例：`12` |
| `sellerProfile.registeredAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |
| `activeOrderId` | `string` | 若存在进行中的订单，返回其订单号，前端据此禁用下单按钮；示例：`CS202611110001`；可为 `null` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00",
    "sellerProfile": {
      "id": "10001",
      "nickname": "小明",
      "avatar": "https://cdn.example.com/avatar/10001.png",
      "campus": "主校区",
      "bio": "数码爱好者，交易爽快",
      "creditScore": 100,
      "onSaleCount": 6,
      "soldCount": 12,
      "registeredAt": "2026-09-01T09:00:00+08:00"
    },
    "activeOrderId": "CS202611110001"
  }
}
```

---

<a id="api-2-4"></a>
### 2.4 发布商品

**请求路径**：`/commodities`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `title` | `string` | 是 | 商品标题，4~40 字；示例：`九成新 iPad Air 5` |
| `description` | `string` | 是 | 商品描述，10~500 字；示例：`2024 年购入，日常看网课用，无磕碰，配原装充电器。` |
| `price` | `number(double)` | 是 | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 否 | 原价（元），可选；示例：`4399.0` |
| `categoryId` | `string` | 是 | 分类 ID；示例：`103` |
| `condition` | `string` | 是 | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 是 | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 否 | 校区；示例：`主校区` |
| `tradePlace` | `string` | 否 | 期望交付地点；示例：`图书馆一楼大厅` |
| `images` | `array<string>` | 是 | 图片 URL 列表，1~9 张，首图为封面 |

请求示例：

```json
{
  "title": "九成新 iPad Air 5",
  "description": "2024 年购入，日常看网课用，无磕碰，配原装充电器。",
  "price": 2899.0,
  "originalPrice": 4399.0,
  "categoryId": "103",
  "condition": "LIKE_NEW",
  "tradeType": "MEETUP",
  "campus": "主校区",
  "tradePlace": "图书馆一楼大厅",
  "images": [
    "https://cdn.example.com/imgs/ipad-1.jpg"
  ]
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00"
  }
}
```

---

<a id="api-2-5"></a>
### 2.5 编辑商品

**请求路径**：`/commodities/{id}`

**请求方式**：`PUT`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `title` | `string` | 否 | 商品标题，4~40 字；示例：`九成新 iPad Air 5` |
| `description` | `string` | 否 | 商品描述，10~500 字；示例：`2024 年购入，无磕碰，配原装充电器。` |
| `price` | `number(double)` | 否 | 售价（元）；示例：`2799.0` |
| `originalPrice` | `number(double)` | 否 | 原价（元）；示例：`4399.0` |
| `categoryId` | `string` | 否 | 分类 ID；示例：`103` |
| `condition` | `string` | 否 | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 否 | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 否 | 校区；示例：`主校区` |
| `tradePlace` | `string` | 否 | 期望交付地点；示例：`图书馆一楼大厅` |
| `images` | `array<string>` | 否 | 图片 URL 列表，1~9 张，首图为封面 |

请求示例：

```json
{
  "title": "九成新 iPad Air 5",
  "description": "2024 年购入，无磕碰，配原装充电器。",
  "price": 2799.0,
  "originalPrice": 4399.0,
  "categoryId": "103",
  "condition": "LIKE_NEW",
  "tradeType": "MEETUP",
  "campus": "主校区",
  "tradePlace": "图书馆一楼大厅",
  "images": [
    "https://cdn.example.com/imgs/ipad-1.jpg"
  ]
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00"
  }
}
```

---

<a id="api-2-6"></a>
### 2.6 修改商品上下架状态

**请求路径**：`/commodities/{id}/status`

**请求方式**：`PATCH`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `status` | `string` | 是 | 目标状态：ON_SALE 上架、OFF_SHELF 下架；可选值：`ON_SALE` / `OFF_SHELF`；示例：`OFF_SHELF` |

请求示例：

```json
{
  "status": "OFF_SHELF"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00"
  }
}
```

---

<a id="api-2-7"></a>
### 2.7 删除商品

**请求路径**：`/commodities/{id}`

**请求方式**：`DELETE`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="api-2-8"></a>
### 2.8 我发布的商品

**请求路径**：`/users/me/commodities`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `status` | `string` | 否 | 商品状态筛选，不传表示全部；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`128` |
| `pages` | `integer` | 总页数；示例：`7` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<CommodityVO>` | 当前页商品列表 |
| `records[].id` | `string` | 商品 ID；示例：`20001` |
| `records[].title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `records[].description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `records[].price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `records[].originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `records[].cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].images` | `array<string>` | 图片 URL 列表 |
| `records[].categoryId` | `string` | 分类 ID；示例：`103` |
| `records[].categoryName` | `string` | 分类名称；示例：`平板` |
| `records[].condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `records[].tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `records[].campus` | `string` | 校区；示例：`主校区` |
| `records[].tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `records[].status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `records[].favoriteCount` | `integer` | 收藏数；示例：`8` |
| `records[].viewCount` | `integer` | 浏览数；示例：`126` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `records[].createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `records[].updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 128,
    "pages": 7,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "20001",
        "title": "九成新 iPad Air 5",
        "description": "2024 年购入，日常看网课用，无磕碰。",
        "price": 2899.0,
        "originalPrice": 4399.0,
        "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "images": [
          "https://cdn.example.com/imgs/ipad-1.jpg"
        ],
        "categoryId": "103",
        "categoryName": "平板",
        "condition": "LIKE_NEW",
        "tradeType": "MEETUP",
        "campus": "主校区",
        "tradePlace": "图书馆一楼大厅",
        "status": "ON_SALE",
        "favoriteCount": 8,
        "viewCount": 126,
        "sellerId": "10001",
        "sellerNickname": "小明",
        "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
        "favorited": false,
        "createdAt": "2026-11-10T16:20:00+08:00",
        "updatedAt": "2026-11-10T16:20:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-2-9"></a>
### 2.9 上传图片

**请求路径**：`/files/images`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**请求体（multipart/form-data）**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `file` | `string(binary)` | 是 | 图片文件，≤5MB |

请求示例（multipart/form-data）：

```text
file=<二进制图片文件>
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `url` | `string` | 可直接访问的图片 URL；示例：`https://cdn.example.com/imgs/commodities/2026/11/11/uuid.jpg` |
| `fileName` | `string` | 服务端文件名；示例：`uuid.jpg` |
| `size` | `integer` | 文件大小（字节）；示例：`248512` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "url": "https://cdn.example.com/imgs/commodities/2026/11/11/uuid.jpg",
    "fileName": "uuid.jpg",
    "size": 248512
  }
}
```

---

<a id="api-2-10"></a>
### 2.10 收藏商品

**请求路径**：`/commodities/{id}/favorite`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="api-2-11"></a>
### 2.11 取消收藏

**请求路径**：`/commodities/{id}/favorite`

**请求方式**：`DELETE`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="api-2-12"></a>
### 2.12 我的收藏列表

**请求路径**：`/users/me/favorites`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`128` |
| `pages` | `integer` | 总页数；示例：`7` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<CommodityVO>` | 当前页商品列表 |
| `records[].id` | `string` | 商品 ID；示例：`20001` |
| `records[].title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `records[].description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `records[].price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `records[].originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `records[].cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].images` | `array<string>` | 图片 URL 列表 |
| `records[].categoryId` | `string` | 分类 ID；示例：`103` |
| `records[].categoryName` | `string` | 分类名称；示例：`平板` |
| `records[].condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `records[].tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `records[].campus` | `string` | 校区；示例：`主校区` |
| `records[].tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `records[].status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `records[].favoriteCount` | `integer` | 收藏数；示例：`8` |
| `records[].viewCount` | `integer` | 浏览数；示例：`126` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `records[].createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `records[].updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 128,
    "pages": 7,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "20001",
        "title": "九成新 iPad Air 5",
        "description": "2024 年购入，日常看网课用，无磕碰。",
        "price": 2899.0,
        "originalPrice": 4399.0,
        "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "images": [
          "https://cdn.example.com/imgs/ipad-1.jpg"
        ],
        "categoryId": "103",
        "categoryName": "平板",
        "condition": "LIKE_NEW",
        "tradeType": "MEETUP",
        "campus": "主校区",
        "tradePlace": "图书馆一楼大厅",
        "status": "ON_SALE",
        "favoriteCount": 8,
        "viewCount": 126,
        "sellerId": "10001",
        "sellerNickname": "小明",
        "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
        "favorited": false,
        "createdAt": "2026-11-10T16:20:00+08:00",
        "updatedAt": "2026-11-10T16:20:00+08:00"
      }
    ]
  }
}
```

---

<a id="module-3"></a>
## 三、订单模块（6 个）

<a id="api-3-1"></a>
### 3.1 创建订单

**请求路径**：`/orders`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `commodityId` | `string` | 是 | 商品 ID；示例：`20001` |
| `tradePlace` | `string` | 否 | 交易地点，面交时必填；示例：`图书馆一楼大厅` |
| `remark` | `string` | 否 | 给卖家的留言；示例：`今晚 7 点方便面交吗？` |

请求示例：

```json
{
  "commodityId": "20001",
  "tradePlace": "图书馆一楼大厅",
  "remark": "今晚 7 点方便面交吗？"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 订单 ID；示例：`30001` |
| `orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "30001",
    "orderNo": "CS202611110001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "price": 2899.0,
    "status": "PENDING_PAYMENT",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "tradePlace": "图书馆一楼大厅",
    "remark": "今晚 7 点方便面交吗？",
    "cancelReason": "临时有事，改天再约",
    "expireAt": "2026-11-11T11:00:00+08:00",
    "paidAt": "2026-11-11T10:35:00+08:00",
    "completedAt": "2026-11-11T20:10:00+08:00",
    "createdAt": "2026-11-11T10:30:00+08:00"
  }
}
```

---

<a id="api-3-2"></a>
### 3.2 我的订单列表

**请求路径**：`/orders`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `role` | `string` | 否 | 查询角色：buyer 我买到的、seller 我卖出的；可选值：`buyer` / `seller`；示例：`buyer`；默认：`buyer` |
| `status` | `string` | 否 | 订单状态筛选，不传表示全部；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`32` |
| `pages` | `integer` | 总页数；示例：`2` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<OrderVO>` | 当前页订单列表 |
| `records[].id` | `string` | 订单 ID；示例：`30001` |
| `records[].orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `records[].commodityId` | `string` | 商品 ID；示例：`20001` |
| `records[].commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `records[].commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `records[].status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `records[].buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `records[].buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `records[].remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `records[].cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `records[].expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `records[].paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `records[].completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `records[].createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 32,
    "pages": 2,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "30001",
        "orderNo": "CS202611110001",
        "commodityId": "20001",
        "commodityTitle": "九成新 iPad Air 5",
        "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "price": 2899.0,
        "status": "PENDING_PAYMENT",
        "buyerId": "10002",
        "buyerNickname": "小红",
        "sellerId": "10001",
        "sellerNickname": "小明",
        "tradePlace": "图书馆一楼大厅",
        "remark": "今晚 7 点方便面交吗？",
        "cancelReason": "临时有事，改天再约",
        "expireAt": "2026-11-11T11:00:00+08:00",
        "paidAt": "2026-11-11T10:35:00+08:00",
        "completedAt": "2026-11-11T20:10:00+08:00",
        "createdAt": "2026-11-11T10:30:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-3-3"></a>
### 3.3 订单详情

**请求路径**：`/orders/{orderId}`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 订单 ID；示例：`30001` |
| `orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |
| `commodity` | `CommodityVO` | 商品信息 |
| `commodity.id` | `string` | 商品 ID；示例：`20001` |
| `commodity.title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `commodity.description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `commodity.price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `commodity.originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `commodity.cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `commodity.images` | `array<string>` | 图片 URL 列表 |
| `commodity.categoryId` | `string` | 分类 ID；示例：`103` |
| `commodity.categoryName` | `string` | 分类名称；示例：`平板` |
| `commodity.condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `commodity.tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `commodity.campus` | `string` | 校区；示例：`主校区` |
| `commodity.tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `commodity.status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `commodity.favoriteCount` | `integer` | 收藏数；示例：`8` |
| `commodity.viewCount` | `integer` | 浏览数；示例：`126` |
| `commodity.sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `commodity.sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `commodity.sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `commodity.favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `commodity.createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `commodity.updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |
| `buyer` | `UserVO` | 买家信息（脱敏） |
| `buyer.id` | `string` | 用户 ID；示例：`10001` |
| `buyer.username` | `string` | 学号/用户名；示例：`2023010101` |
| `buyer.nickname` | `string` | 昵称；示例：`小明` |
| `buyer.avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `buyer.phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `buyer.campus` | `string` | 校区；示例：`主校区` |
| `buyer.bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `buyer.creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `buyer.createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |
| `seller` | `UserProfileVO` | 卖家公开信息 |
| `seller.id` | `string` | 用户 ID；示例：`10001` |
| `seller.nickname` | `string` | 昵称；示例：`小明` |
| `seller.avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `seller.campus` | `string` | 校区；示例：`主校区` |
| `seller.bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `seller.creditScore` | `integer` | 信用分；示例：`100` |
| `seller.onSaleCount` | `integer` | 在售商品数；示例：`6` |
| `seller.soldCount` | `integer` | 累计卖出数；示例：`12` |
| `seller.registeredAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "30001",
    "orderNo": "CS202611110001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "price": 2899.0,
    "status": "PENDING_PAYMENT",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "tradePlace": "图书馆一楼大厅",
    "remark": "今晚 7 点方便面交吗？",
    "cancelReason": "临时有事，改天再约",
    "expireAt": "2026-11-11T11:00:00+08:00",
    "paidAt": "2026-11-11T10:35:00+08:00",
    "completedAt": "2026-11-11T20:10:00+08:00",
    "createdAt": "2026-11-11T10:30:00+08:00",
    "commodity": {
      "id": "20001",
      "title": "九成新 iPad Air 5",
      "description": "2024 年购入，日常看网课用，无磕碰。",
      "price": 2899.0,
      "originalPrice": 4399.0,
      "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
      "images": [
        "https://cdn.example.com/imgs/ipad-1.jpg"
      ],
      "categoryId": "103",
      "categoryName": "平板",
      "condition": "LIKE_NEW",
      "tradeType": "MEETUP",
      "campus": "主校区",
      "tradePlace": "图书馆一楼大厅",
      "status": "ON_SALE",
      "favoriteCount": 8,
      "viewCount": 126,
      "sellerId": "10001",
      "sellerNickname": "小明",
      "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
      "favorited": false,
      "createdAt": "2026-11-10T16:20:00+08:00",
      "updatedAt": "2026-11-10T16:20:00+08:00"
    },
    "buyer": {
      "id": "10001",
      "username": "2023010101",
      "nickname": "小明",
      "avatar": "https://cdn.example.com/avatar/10001.png",
      "phone": "138****8000",
      "campus": "主校区",
      "bio": "数码爱好者，交易爽快",
      "creditScore": 100,
      "createdAt": "2026-09-01T09:00:00+08:00"
    },
    "seller": {
      "id": "10001",
      "nickname": "小明",
      "avatar": "https://cdn.example.com/avatar/10001.png",
      "campus": "主校区",
      "bio": "数码爱好者，交易爽快",
      "creditScore": 100,
      "onSaleCount": 6,
      "soldCount": 12,
      "registeredAt": "2026-09-01T09:00:00+08:00"
    }
  }
}
```

---

<a id="api-3-4"></a>
### 3.4 支付订单（模拟支付）

**请求路径**：`/orders/{orderId}/pay`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 订单 ID；示例：`30001` |
| `orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "30001",
    "orderNo": "CS202611110001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "price": 2899.0,
    "status": "PENDING_PAYMENT",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "tradePlace": "图书馆一楼大厅",
    "remark": "今晚 7 点方便面交吗？",
    "cancelReason": "临时有事，改天再约",
    "expireAt": "2026-11-11T11:00:00+08:00",
    "paidAt": "2026-11-11T10:35:00+08:00",
    "completedAt": "2026-11-11T20:10:00+08:00",
    "createdAt": "2026-11-11T10:30:00+08:00"
  }
}
```

---

<a id="api-3-5"></a>
### 3.5 取消订单

**请求路径**：`/orders/{orderId}/cancel`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `reason` | `string` | 否 | 取消原因；示例：`临时有事，改天再约` |

请求示例：

```json
{
  "reason": "临时有事，改天再约"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 订单 ID；示例：`30001` |
| `orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "30001",
    "orderNo": "CS202611110001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "price": 2899.0,
    "status": "PENDING_PAYMENT",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "tradePlace": "图书馆一楼大厅",
    "remark": "今晚 7 点方便面交吗？",
    "cancelReason": "临时有事，改天再约",
    "expireAt": "2026-11-11T11:00:00+08:00",
    "paidAt": "2026-11-11T10:35:00+08:00",
    "completedAt": "2026-11-11T20:10:00+08:00",
    "createdAt": "2026-11-11T10:30:00+08:00"
  }
}
```

---

<a id="api-3-6"></a>
### 3.6 确认收货

**请求路径**：`/orders/{orderId}/confirm`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 订单 ID；示例：`30001` |
| `orderNo` | `string` | 业务订单号；示例：`CS202611110001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题快照；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面快照；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `price` | `number(double)` | 成交价快照（元）；示例：`2899.0` |
| `status` | `string` | 订单状态；可选值：`PENDING_PAYMENT` / `PAID` / `COMPLETED` / `CANCELLED`；示例：`PENDING_PAYMENT` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `tradePlace` | `string` | 交易地点；示例：`图书馆一楼大厅` |
| `remark` | `string` | 买家留言；示例：`今晚 7 点方便面交吗？` |
| `cancelReason` | `string` | 取消原因；示例：`临时有事，改天再约` |
| `expireAt` | `string(date-time)` | 待支付订单的自动取消时间（创建后 30 分钟）；示例：`2026-11-11T11:00:00+08:00` |
| `paidAt` | `string(date-time)` | 支付时间；示例：`2026-11-11T10:35:00+08:00` |
| `completedAt` | `string(date-time)` | 完成时间；示例：`2026-11-11T20:10:00+08:00` |
| `createdAt` | `string(date-time)` | 下单时间；示例：`2026-11-11T10:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "30001",
    "orderNo": "CS202611110001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "price": 2899.0,
    "status": "PENDING_PAYMENT",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "tradePlace": "图书馆一楼大厅",
    "remark": "今晚 7 点方便面交吗？",
    "cancelReason": "临时有事，改天再约",
    "expireAt": "2026-11-11T11:00:00+08:00",
    "paidAt": "2026-11-11T10:35:00+08:00",
    "completedAt": "2026-11-11T20:10:00+08:00",
    "createdAt": "2026-11-11T10:30:00+08:00"
  }
}
```

---

<a id="module-4"></a>
## 四、消息模块（6 个）

<a id="api-4-1"></a>
### 4.1 创建会话

**请求路径**：`/conversations`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `commodityId` | `string` | 是 | 商品 ID；示例：`20001` |
| `content` | `string` | 否 | 首条消息内容，可选，发送后立即出现在消息列表；示例：`你好，这个还在吗？` |

请求示例：

```json
{
  "commodityId": "20001",
  "content": "你好，这个还在吗？"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 会话 ID；示例：`40001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `buyerAvatar` | `string` | 买家头像；示例：`https://cdn.example.com/avatar/10002.png` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像；示例：`https://cdn.example.com/avatar/10001.png` |
| `lastMessageAt` | `string(date-time)` | 最后消息时间；示例：`2026-11-11T10:25:00+08:00` |
| `lastMessagePreview` | `string` | 最后一条消息摘要；示例：`你好，这个还在吗？` |
| `unreadCount` | `integer` | 当前登录用户在该会话中的未读数；示例：`2` |
| `status` | `string` | 会话状态；可选值：`ACTIVE` / `CLOSED`；示例：`ACTIVE` |
| `createdAt` | `string(date-time)` | 创建时间；示例：`2026-11-11T10:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "40001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "buyerAvatar": "https://cdn.example.com/avatar/10002.png",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "lastMessageAt": "2026-11-11T10:25:00+08:00",
    "lastMessagePreview": "你好，这个还在吗？",
    "unreadCount": 2,
    "status": "ACTIVE",
    "createdAt": "2026-11-11T10:00:00+08:00"
  }
}
```

---

<a id="api-4-2"></a>
### 4.2 我的会话列表

**请求路径**：`/conversations`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`5` |
| `pages` | `integer` | 总页数；示例：`1` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<ConversationVO>` | 当前页会话列表 |
| `records[].id` | `string` | 会话 ID；示例：`40001` |
| `records[].commodityId` | `string` | 商品 ID；示例：`20001` |
| `records[].commodityTitle` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `records[].commodityCover` | `string` | 商品封面；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `records[].buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `records[].buyerAvatar` | `string` | 买家头像；示例：`https://cdn.example.com/avatar/10002.png` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].sellerAvatar` | `string` | 卖家头像；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].lastMessageAt` | `string(date-time)` | 最后消息时间；示例：`2026-11-11T10:25:00+08:00` |
| `records[].lastMessagePreview` | `string` | 最后一条消息摘要；示例：`你好，这个还在吗？` |
| `records[].unreadCount` | `integer` | 当前登录用户在该会话中的未读数；示例：`2` |
| `records[].status` | `string` | 会话状态；可选值：`ACTIVE` / `CLOSED`；示例：`ACTIVE` |
| `records[].createdAt` | `string(date-time)` | 创建时间；示例：`2026-11-11T10:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 5,
    "pages": 1,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "40001",
        "commodityId": "20001",
        "commodityTitle": "九成新 iPad Air 5",
        "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "buyerId": "10002",
        "buyerNickname": "小红",
        "buyerAvatar": "https://cdn.example.com/avatar/10002.png",
        "sellerId": "10001",
        "sellerNickname": "小明",
        "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
        "lastMessageAt": "2026-11-11T10:25:00+08:00",
        "lastMessagePreview": "你好，这个还在吗？",
        "unreadCount": 2,
        "status": "ACTIVE",
        "createdAt": "2026-11-11T10:00:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-4-3"></a>
### 4.3 会话详情

**请求路径**：`/conversations/{conversationId}`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | `string` | 是 | 会话 ID；示例：`40001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 会话 ID；示例：`40001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `commodityTitle` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `commodityCover` | `string` | 商品封面；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `buyerId` | `string` | 买家用户 ID；示例：`10002` |
| `buyerNickname` | `string` | 买家昵称；示例：`小红` |
| `buyerAvatar` | `string` | 买家头像；示例：`https://cdn.example.com/avatar/10002.png` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像；示例：`https://cdn.example.com/avatar/10001.png` |
| `lastMessageAt` | `string(date-time)` | 最后消息时间；示例：`2026-11-11T10:25:00+08:00` |
| `lastMessagePreview` | `string` | 最后一条消息摘要；示例：`你好，这个还在吗？` |
| `unreadCount` | `integer` | 当前登录用户在该会话中的未读数；示例：`2` |
| `status` | `string` | 会话状态；可选值：`ACTIVE` / `CLOSED`；示例：`ACTIVE` |
| `createdAt` | `string(date-time)` | 创建时间；示例：`2026-11-11T10:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "40001",
    "commodityId": "20001",
    "commodityTitle": "九成新 iPad Air 5",
    "commodityCover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "buyerId": "10002",
    "buyerNickname": "小红",
    "buyerAvatar": "https://cdn.example.com/avatar/10002.png",
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "lastMessageAt": "2026-11-11T10:25:00+08:00",
    "lastMessagePreview": "你好，这个还在吗？",
    "unreadCount": 2,
    "status": "ACTIVE",
    "createdAt": "2026-11-11T10:00:00+08:00"
  }
}
```

---

<a id="api-4-4"></a>
### 4.4 拉取消息列表

**请求路径**：`/conversations/{conversationId}/messages`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | `string` | 是 | 会话 ID；示例：`40001` |

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `beforeId` | `string` | 否 | 加载该消息 ID 之前的历史消息，可选；示例：`50001` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`56` |
| `pages` | `integer` | 总页数；示例：`3` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<MessageVO>` | 当前页消息列表 |
| `records[].id` | `string` | 消息 ID；示例：`50001` |
| `records[].conversationId` | `string` | 会话 ID；示例：`40001` |
| `records[].senderId` | `string` | 发送者用户 ID；示例：`10002` |
| `records[].senderNickname` | `string` | 发送者昵称；示例：`小红` |
| `records[].type` | `string` | 消息类型；可选值：`TEXT` / `IMAGE` / `SYSTEM`；示例：`TEXT` |
| `records[].content` | `string` | 文本内容或图片 URL；示例：`你好，这个还在吗？` |
| `records[].status` | `string` | 消息状态；可选值：`NORMAL` / `BLOCKED`；示例：`NORMAL` |
| `records[].createdAt` | `string(date-time)` | 发送时间；示例：`2026-11-11T10:25:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 56,
    "pages": 3,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "50001",
        "conversationId": "40001",
        "senderId": "10002",
        "senderNickname": "小红",
        "type": "TEXT",
        "content": "你好，这个还在吗？",
        "status": "NORMAL",
        "createdAt": "2026-11-11T10:25:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-4-5"></a>
### 4.5 发送消息

**请求路径**：`/conversations/{conversationId}/messages`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | `string` | 是 | 会话 ID；示例：`40001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `type` | `string` | 是 | 消息类型；可选值：`TEXT` / `IMAGE` / `SYSTEM`；示例：`TEXT` |
| `content` | `string` | 是 | 消息内容；文本 ≤500 字，图片消息填图片 URL；示例：`你好，这个还在吗？` |

请求示例：

```json
{
  "type": "TEXT",
  "content": "你好，这个还在吗？"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 消息 ID；示例：`50001` |
| `conversationId` | `string` | 会话 ID；示例：`40001` |
| `senderId` | `string` | 发送者用户 ID；示例：`10002` |
| `senderNickname` | `string` | 发送者昵称；示例：`小红` |
| `type` | `string` | 消息类型；可选值：`TEXT` / `IMAGE` / `SYSTEM`；示例：`TEXT` |
| `content` | `string` | 文本内容或图片 URL；示例：`你好，这个还在吗？` |
| `status` | `string` | 消息状态；可选值：`NORMAL` / `BLOCKED`；示例：`NORMAL` |
| `createdAt` | `string(date-time)` | 发送时间；示例：`2026-11-11T10:25:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "50001",
    "conversationId": "40001",
    "senderId": "10002",
    "senderNickname": "小红",
    "type": "TEXT",
    "content": "你好，这个还在吗？",
    "status": "NORMAL",
    "createdAt": "2026-11-11T10:25:00+08:00"
  }
}
```

---

<a id="api-4-6"></a>
### 4.6 标记会话已读

**请求路径**：`/conversations/{conversationId}/read`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `conversationId` | `string` | 是 | 会话 ID；示例：`40001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="module-5"></a>
## 五、评价模块（4 个）

<a id="api-5-1"></a>
### 5.1 提交评价

**请求路径**：`/orders/{orderId}/reviews`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `rating` | `integer` | 是 | 星级评分，1~5；示例：`5` |
| `tags` | `array<string>` | 否 | 评价标签，最多 5 个 |
| `content` | `string` | 否 | 文字评价，≤200 字；示例：`成色和描述一致，面交很准时。` |
| `anonymous` | `boolean` | 否 | 是否匿名展示；示例：`false` |

请求示例：

```json
{
  "rating": 5,
  "tags": [
    "描述相符",
    "沟通顺畅"
  ],
  "content": "成色和描述一致，面交很准时。",
  "anonymous": false
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 评价 ID；示例：`60001` |
| `orderId` | `string` | 订单 ID；示例：`30001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `reviewerId` | `string` | 评价人用户 ID；示例：`10002` |
| `reviewerNickname` | `string` | 评价人昵称；匿名时为「匿名用户」；示例：`小红` |
| `reviewerAvatar` | `string` | 评价人头像；匿名时为空；示例：`https://cdn.example.com/avatar/10002.png` |
| `revieweeId` | `string` | 被评价人用户 ID；示例：`10001` |
| `role` | `string` | 评价方向；可选值：`BUYER_TO_SELLER` / `SELLER_TO_BUYER`；示例：`BUYER_TO_SELLER` |
| `rating` | `integer` | 星级评分，1~5；示例：`5` |
| `tags` | `array<string>` | 评价标签 |
| `content` | `string` | 文字评价；示例：`成色和描述一致，面交很准时。` |
| `anonymous` | `boolean` | 是否匿名展示；示例：`false` |
| `status` | `string` | 评价状态；可选值：`VISIBLE` / `HIDDEN`；示例：`VISIBLE` |
| `createdAt` | `string(date-time)` | 评价时间；示例：`2026-11-11T21:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "60001",
    "orderId": "30001",
    "commodityId": "20001",
    "reviewerId": "10002",
    "reviewerNickname": "小红",
    "reviewerAvatar": "https://cdn.example.com/avatar/10002.png",
    "revieweeId": "10001",
    "role": "BUYER_TO_SELLER",
    "rating": 5,
    "tags": [
      "描述相符",
      "沟通顺畅"
    ],
    "content": "成色和描述一致，面交很准时。",
    "anonymous": false,
    "status": "VISIBLE",
    "createdAt": "2026-11-11T21:00:00+08:00"
  }
}
```

---

<a id="api-5-2"></a>
### 5.2 查看订单评价

**请求路径**：`/orders/{orderId}/reviews`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `orderId` | `string` | 是 | 订单 ID；示例：`30001` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `array<ReviewVO>` | 业务数据，结构见下表 |

`data` 数组元素字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 评价 ID；示例：`60001` |
| `orderId` | `string` | 订单 ID；示例：`30001` |
| `commodityId` | `string` | 商品 ID；示例：`20001` |
| `reviewerId` | `string` | 评价人用户 ID；示例：`10002` |
| `reviewerNickname` | `string` | 评价人昵称；匿名时为「匿名用户」；示例：`小红` |
| `reviewerAvatar` | `string` | 评价人头像；匿名时为空；示例：`https://cdn.example.com/avatar/10002.png` |
| `revieweeId` | `string` | 被评价人用户 ID；示例：`10001` |
| `role` | `string` | 评价方向；可选值：`BUYER_TO_SELLER` / `SELLER_TO_BUYER`；示例：`BUYER_TO_SELLER` |
| `rating` | `integer` | 星级评分，1~5；示例：`5` |
| `tags` | `array<string>` | 评价标签 |
| `content` | `string` | 文字评价；示例：`成色和描述一致，面交很准时。` |
| `anonymous` | `boolean` | 是否匿名展示；示例：`false` |
| `status` | `string` | 评价状态；可选值：`VISIBLE` / `HIDDEN`；示例：`VISIBLE` |
| `createdAt` | `string(date-time)` | 评价时间；示例：`2026-11-11T21:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": [
    {
      "id": "60001",
      "orderId": "30001",
      "commodityId": "20001",
      "reviewerId": "10002",
      "reviewerNickname": "小红",
      "reviewerAvatar": "https://cdn.example.com/avatar/10002.png",
      "revieweeId": "10001",
      "role": "BUYER_TO_SELLER",
      "rating": 5,
      "tags": [
        "描述相符",
        "沟通顺畅"
      ],
      "content": "成色和描述一致，面交很准时。",
      "anonymous": false,
      "status": "VISIBLE",
      "createdAt": "2026-11-11T21:00:00+08:00"
    }
  ]
}
```

---

<a id="api-5-3"></a>
### 5.3 商品评价列表

**请求路径**：`/commodities/{id}/reviews`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`18` |
| `pages` | `integer` | 总页数；示例：`1` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<ReviewVO>` | 当前页评价列表 |
| `records[].id` | `string` | 评价 ID；示例：`60001` |
| `records[].orderId` | `string` | 订单 ID；示例：`30001` |
| `records[].commodityId` | `string` | 商品 ID；示例：`20001` |
| `records[].reviewerId` | `string` | 评价人用户 ID；示例：`10002` |
| `records[].reviewerNickname` | `string` | 评价人昵称；匿名时为「匿名用户」；示例：`小红` |
| `records[].reviewerAvatar` | `string` | 评价人头像；匿名时为空；示例：`https://cdn.example.com/avatar/10002.png` |
| `records[].revieweeId` | `string` | 被评价人用户 ID；示例：`10001` |
| `records[].role` | `string` | 评价方向；可选值：`BUYER_TO_SELLER` / `SELLER_TO_BUYER`；示例：`BUYER_TO_SELLER` |
| `records[].rating` | `integer` | 星级评分，1~5；示例：`5` |
| `records[].tags` | `array<string>` | 评价标签 |
| `records[].content` | `string` | 文字评价；示例：`成色和描述一致，面交很准时。` |
| `records[].anonymous` | `boolean` | 是否匿名展示；示例：`false` |
| `records[].status` | `string` | 评价状态；可选值：`VISIBLE` / `HIDDEN`；示例：`VISIBLE` |
| `records[].createdAt` | `string(date-time)` | 评价时间；示例：`2026-11-11T21:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 18,
    "pages": 1,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "60001",
        "orderId": "30001",
        "commodityId": "20001",
        "reviewerId": "10002",
        "reviewerNickname": "小红",
        "reviewerAvatar": "https://cdn.example.com/avatar/10002.png",
        "revieweeId": "10001",
        "role": "BUYER_TO_SELLER",
        "rating": 5,
        "tags": [
          "描述相符",
          "沟通顺畅"
        ],
        "content": "成色和描述一致，面交很准时。",
        "anonymous": false,
        "status": "VISIBLE",
        "createdAt": "2026-11-11T21:00:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-5-4"></a>
### 5.4 用户收到的评价

**请求路径**：`/users/{userId}/reviews`

**请求方式**：`GET`

**是否需要登录**：否（游客可访问）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `userId` | `string` | 是 | 用户 ID；示例：`10001` |

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`18` |
| `pages` | `integer` | 总页数；示例：`1` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<ReviewVO>` | 当前页评价列表 |
| `records[].id` | `string` | 评价 ID；示例：`60001` |
| `records[].orderId` | `string` | 订单 ID；示例：`30001` |
| `records[].commodityId` | `string` | 商品 ID；示例：`20001` |
| `records[].reviewerId` | `string` | 评价人用户 ID；示例：`10002` |
| `records[].reviewerNickname` | `string` | 评价人昵称；匿名时为「匿名用户」；示例：`小红` |
| `records[].reviewerAvatar` | `string` | 评价人头像；匿名时为空；示例：`https://cdn.example.com/avatar/10002.png` |
| `records[].revieweeId` | `string` | 被评价人用户 ID；示例：`10001` |
| `records[].role` | `string` | 评价方向；可选值：`BUYER_TO_SELLER` / `SELLER_TO_BUYER`；示例：`BUYER_TO_SELLER` |
| `records[].rating` | `integer` | 星级评分，1~5；示例：`5` |
| `records[].tags` | `array<string>` | 评价标签 |
| `records[].content` | `string` | 文字评价；示例：`成色和描述一致，面交很准时。` |
| `records[].anonymous` | `boolean` | 是否匿名展示；示例：`false` |
| `records[].status` | `string` | 评价状态；可选值：`VISIBLE` / `HIDDEN`；示例：`VISIBLE` |
| `records[].createdAt` | `string(date-time)` | 评价时间；示例：`2026-11-11T21:00:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 18,
    "pages": 1,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "60001",
        "orderId": "30001",
        "commodityId": "20001",
        "reviewerId": "10002",
        "reviewerNickname": "小红",
        "reviewerAvatar": "https://cdn.example.com/avatar/10002.png",
        "revieweeId": "10001",
        "role": "BUYER_TO_SELLER",
        "rating": 5,
        "tags": [
          "描述相符",
          "沟通顺畅"
        ],
        "content": "成色和描述一致，面交很准时。",
        "anonymous": false,
        "status": "VISIBLE",
        "createdAt": "2026-11-11T21:00:00+08:00"
      }
    ]
  }
}
```

---

<a id="module-6"></a>
## 六、举报模块（2 个）

<a id="api-6-1"></a>
### 6.1 提交举报

**请求路径**：`/reports`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `targetType` | `string` | 是 | 举报目标类型；可选值：`ITEM` / `USER` / `MESSAGE`；示例：`ITEM` |
| `targetId` | `string` | 是 | 举报目标 ID；消息举报传消息 ID；示例：`20001` |
| `reasonType` | `string` | 是 | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `description` | `string` | 否 | 补充说明，≤500 字；示例：`商品描述与实物严重不符，联系卖家不回复。` |
| `evidenceUrls` | `array<string>` | 否 | 证据图片 URL，最多 9 张 |

请求示例：

```json
{
  "targetType": "ITEM",
  "targetId": "20001",
  "reasonType": "FAKE_DESCRIPTION",
  "description": "商品描述与实物严重不符，联系卖家不回复。",
  "evidenceUrls": [
    "https://cdn.example.com/imgs/evidence-1.jpg"
  ]
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 举报 ID；示例：`70001` |
| `reporterId` | `string` | 举报人用户 ID；示例：`10002` |
| `reporterNickname` | `string` | 举报人昵称；示例：`小红` |
| `targetType` | `string` | 举报目标类型；可选值：`ITEM` / `USER` / `MESSAGE`；示例：`ITEM` |
| `targetId` | `string` | 举报目标 ID；示例：`20001` |
| `targetSummary` | `string` | 目标摘要，便于管理端列表直接展示；示例：`九成新 iPad Air 5` |
| `reasonType` | `string` | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `description` | `string` | 补充说明；示例：`商品描述与实物严重不符。` |
| `evidenceUrls` | `array<string>` | 证据图片 URL |
| `status` | `string` | 处理状态；可选值：`PENDING` / `ACCEPTED` / `REJECTED`；示例：`PENDING` |
| `handlerId` | `string` | 处理人用户 ID，未处理为 null |
| `handleAction` | `string` | 处置动作，未处理为 null；可选值：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN`；示例：`TAKE_DOWN` |
| `handleNote` | `string` | 处理说明；示例：`已核实，商品强制下架。` |
| `handledAt` | `string(date-time)` | 处理时间，未处理为 null；示例：`2026-11-11T12:00:00+08:00` |
| `createdAt` | `string(date-time)` | 举报时间；示例：`2026-11-11T11:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "70001",
    "reporterId": "10002",
    "reporterNickname": "小红",
    "targetType": "ITEM",
    "targetId": "20001",
    "targetSummary": "九成新 iPad Air 5",
    "reasonType": "FAKE_DESCRIPTION",
    "description": "商品描述与实物严重不符。",
    "evidenceUrls": [
      "https://cdn.example.com/imgs/evidence-1.jpg"
    ],
    "status": "PENDING",
    "handlerId": "",
    "handleAction": "TAKE_DOWN",
    "handleNote": "已核实，商品强制下架。",
    "handledAt": "2026-11-11T12:00:00+08:00",
    "createdAt": "2026-11-11T11:30:00+08:00"
  }
}
```

---

<a id="api-6-2"></a>
### 6.2 我的举报记录

**请求路径**：`/users/me/reports`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`9` |
| `pages` | `integer` | 总页数；示例：`1` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<ReportVO>` | 当前页举报列表 |
| `records[].id` | `string` | 举报 ID；示例：`70001` |
| `records[].reporterId` | `string` | 举报人用户 ID；示例：`10002` |
| `records[].reporterNickname` | `string` | 举报人昵称；示例：`小红` |
| `records[].targetType` | `string` | 举报目标类型；可选值：`ITEM` / `USER` / `MESSAGE`；示例：`ITEM` |
| `records[].targetId` | `string` | 举报目标 ID；示例：`20001` |
| `records[].targetSummary` | `string` | 目标摘要，便于管理端列表直接展示；示例：`九成新 iPad Air 5` |
| `records[].reasonType` | `string` | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `records[].description` | `string` | 补充说明；示例：`商品描述与实物严重不符。` |
| `records[].evidenceUrls` | `array<string>` | 证据图片 URL |
| `records[].status` | `string` | 处理状态；可选值：`PENDING` / `ACCEPTED` / `REJECTED`；示例：`PENDING` |
| `records[].handlerId` | `string` | 处理人用户 ID，未处理为 null |
| `records[].handleAction` | `string` | 处置动作，未处理为 null；可选值：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN`；示例：`TAKE_DOWN` |
| `records[].handleNote` | `string` | 处理说明；示例：`已核实，商品强制下架。` |
| `records[].handledAt` | `string(date-time)` | 处理时间，未处理为 null；示例：`2026-11-11T12:00:00+08:00` |
| `records[].createdAt` | `string(date-time)` | 举报时间；示例：`2026-11-11T11:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 9,
    "pages": 1,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "70001",
        "reporterId": "10002",
        "reporterNickname": "小红",
        "targetType": "ITEM",
        "targetId": "20001",
        "targetSummary": "九成新 iPad Air 5",
        "reasonType": "FAKE_DESCRIPTION",
        "description": "商品描述与实物严重不符。",
        "evidenceUrls": [
          "https://cdn.example.com/imgs/evidence-1.jpg"
        ],
        "status": "PENDING",
        "handlerId": "",
        "handleAction": "TAKE_DOWN",
        "handleNote": "已核实，商品强制下架。",
        "handledAt": "2026-11-11T12:00:00+08:00",
        "createdAt": "2026-11-11T11:30:00+08:00"
      }
    ]
  }
}
```

---

<a id="module-7"></a>
## 七、管理模块（13 个）

<a id="api-7-1"></a>
### 7.1 待审核商品队列

**请求路径**：`/admin/commodities/pending`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `keyword` | `string` | 否 | 关键词，匹配标题；示例：`iPad` |
| `categoryId` | `string` | 否 | 分类 ID；示例：`103` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`128` |
| `pages` | `integer` | 总页数；示例：`7` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<CommodityVO>` | 当前页商品列表 |
| `records[].id` | `string` | 商品 ID；示例：`20001` |
| `records[].title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `records[].description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `records[].price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `records[].originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `records[].cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `records[].images` | `array<string>` | 图片 URL 列表 |
| `records[].categoryId` | `string` | 分类 ID；示例：`103` |
| `records[].categoryName` | `string` | 分类名称；示例：`平板` |
| `records[].condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `records[].tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `records[].campus` | `string` | 校区；示例：`主校区` |
| `records[].tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `records[].status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `records[].favoriteCount` | `integer` | 收藏数；示例：`8` |
| `records[].viewCount` | `integer` | 浏览数；示例：`126` |
| `records[].sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `records[].sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `records[].sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `records[].createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `records[].updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 128,
    "pages": 7,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "20001",
        "title": "九成新 iPad Air 5",
        "description": "2024 年购入，日常看网课用，无磕碰。",
        "price": 2899.0,
        "originalPrice": 4399.0,
        "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
        "images": [
          "https://cdn.example.com/imgs/ipad-1.jpg"
        ],
        "categoryId": "103",
        "categoryName": "平板",
        "condition": "LIKE_NEW",
        "tradeType": "MEETUP",
        "campus": "主校区",
        "tradePlace": "图书馆一楼大厅",
        "status": "ON_SALE",
        "favoriteCount": 8,
        "viewCount": 126,
        "sellerId": "10001",
        "sellerNickname": "小明",
        "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
        "favorited": false,
        "createdAt": "2026-11-10T16:20:00+08:00",
        "updatedAt": "2026-11-10T16:20:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-7-2"></a>
### 7.2 审核商品

**请求路径**：`/admin/commodities/{id}/audit`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `approved` | `boolean` | 是 | 是否通过审核；false 时 reason 必填；示例：`true` |
| `reason` | `string` | 否 | 驳回原因，≤255 字；示例：`商品描述含联系方式，请修改后重新提交` |

请求示例：

```json
{
  "approved": true,
  "reason": "商品描述含联系方式，请修改后重新提交"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00"
  }
}
```

---

<a id="api-7-3"></a>
### 7.3 强制下架商品

**请求路径**：`/admin/commodities/{id}/take-down`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `id` | `string` | 是 | 商品 ID；示例：`20001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `reasonType` | `string` | 是 | 违规类型；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `note` | `string` | 否 | 补充说明；示例：`涉嫌售卖违禁品，先下架待核查` |

请求示例：

```json
{
  "reasonType": "FAKE_DESCRIPTION",
  "note": "涉嫌售卖违禁品，先下架待核查"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 商品 ID；示例：`20001` |
| `title` | `string` | 商品标题；示例：`九成新 iPad Air 5` |
| `description` | `string` | 商品描述；示例：`2024 年购入，日常看网课用，无磕碰。` |
| `price` | `number(double)` | 售价（元）；示例：`2899.0` |
| `originalPrice` | `number(double)` | 原价（元）；示例：`4399.0` |
| `cover` | `string` | 封面图 URL；示例：`https://cdn.example.com/imgs/ipad-1.jpg` |
| `images` | `array<string>` | 图片 URL 列表 |
| `categoryId` | `string` | 分类 ID；示例：`103` |
| `categoryName` | `string` | 分类名称；示例：`平板` |
| `condition` | `string` | 成色；可选值：`BRAND_NEW` / `LIKE_NEW` / `GOOD` / `FAIR`；示例：`LIKE_NEW` |
| `tradeType` | `string` | 交易方式；可选值：`MEETUP` / `DELIVERY`；示例：`MEETUP` |
| `campus` | `string` | 校区；示例：`主校区` |
| `tradePlace` | `string` | 交付地点；示例：`图书馆一楼大厅` |
| `status` | `string` | 商品状态；可选值：`ON_SALE` / `OFF_SHELF` / `SOLD` / `PENDING_REVIEW` / `RESERVED` / `REJECTED` / `EXPIRED` / `BANNED` / `DELETED`；示例：`ON_SALE` |
| `favoriteCount` | `integer` | 收藏数；示例：`8` |
| `viewCount` | `integer` | 浏览数；示例：`126` |
| `sellerId` | `string` | 卖家用户 ID；示例：`10001` |
| `sellerNickname` | `string` | 卖家昵称；示例：`小明` |
| `sellerAvatar` | `string` | 卖家头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `favorited` | `boolean` | 当前登录用户是否已收藏；未登录为 false；示例：`false` |
| `createdAt` | `string(date-time)` | 发布时间；示例：`2026-11-10T16:20:00+08:00` |
| `updatedAt` | `string(date-time)` | 更新时间；示例：`2026-11-10T16:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "20001",
    "title": "九成新 iPad Air 5",
    "description": "2024 年购入，日常看网课用，无磕碰。",
    "price": 2899.0,
    "originalPrice": 4399.0,
    "cover": "https://cdn.example.com/imgs/ipad-1.jpg",
    "images": [
      "https://cdn.example.com/imgs/ipad-1.jpg"
    ],
    "categoryId": "103",
    "categoryName": "平板",
    "condition": "LIKE_NEW",
    "tradeType": "MEETUP",
    "campus": "主校区",
    "tradePlace": "图书馆一楼大厅",
    "status": "ON_SALE",
    "favoriteCount": 8,
    "viewCount": 126,
    "sellerId": "10001",
    "sellerNickname": "小明",
    "sellerAvatar": "https://cdn.example.com/avatar/10001.png",
    "favorited": false,
    "createdAt": "2026-11-10T16:20:00+08:00",
    "updatedAt": "2026-11-10T16:20:00+08:00"
  }
}
```

---

<a id="api-7-4"></a>
### 7.4 举报处理队列

**请求路径**：`/admin/reports`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `status` | `string` | 否 | 处理状态，不传表示全部；可选值：`PENDING` / `ACCEPTED` / `REJECTED`；示例：`PENDING` |
| `reasonType` | `string` | 否 | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`9` |
| `pages` | `integer` | 总页数；示例：`1` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<ReportVO>` | 当前页举报列表 |
| `records[].id` | `string` | 举报 ID；示例：`70001` |
| `records[].reporterId` | `string` | 举报人用户 ID；示例：`10002` |
| `records[].reporterNickname` | `string` | 举报人昵称；示例：`小红` |
| `records[].targetType` | `string` | 举报目标类型；可选值：`ITEM` / `USER` / `MESSAGE`；示例：`ITEM` |
| `records[].targetId` | `string` | 举报目标 ID；示例：`20001` |
| `records[].targetSummary` | `string` | 目标摘要，便于管理端列表直接展示；示例：`九成新 iPad Air 5` |
| `records[].reasonType` | `string` | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `records[].description` | `string` | 补充说明；示例：`商品描述与实物严重不符。` |
| `records[].evidenceUrls` | `array<string>` | 证据图片 URL |
| `records[].status` | `string` | 处理状态；可选值：`PENDING` / `ACCEPTED` / `REJECTED`；示例：`PENDING` |
| `records[].handlerId` | `string` | 处理人用户 ID，未处理为 null |
| `records[].handleAction` | `string` | 处置动作，未处理为 null；可选值：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN`；示例：`TAKE_DOWN` |
| `records[].handleNote` | `string` | 处理说明；示例：`已核实，商品强制下架。` |
| `records[].handledAt` | `string(date-time)` | 处理时间，未处理为 null；示例：`2026-11-11T12:00:00+08:00` |
| `records[].createdAt` | `string(date-time)` | 举报时间；示例：`2026-11-11T11:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 9,
    "pages": 1,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "70001",
        "reporterId": "10002",
        "reporterNickname": "小红",
        "targetType": "ITEM",
        "targetId": "20001",
        "targetSummary": "九成新 iPad Air 5",
        "reasonType": "FAKE_DESCRIPTION",
        "description": "商品描述与实物严重不符。",
        "evidenceUrls": [
          "https://cdn.example.com/imgs/evidence-1.jpg"
        ],
        "status": "PENDING",
        "handlerId": "",
        "handleAction": "TAKE_DOWN",
        "handleNote": "已核实，商品强制下架。",
        "handledAt": "2026-11-11T12:00:00+08:00",
        "createdAt": "2026-11-11T11:30:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-7-5"></a>
### 7.5 处理举报

**请求路径**：`/admin/reports/{reportId}/handle`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `reportId` | `string` | 是 | 举报 ID；示例：`70001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `accepted` | `boolean` | 是 | 举报是否成立；示例：`true` |
| `action` | `string` | 是 | 处置动作；可选值：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN`；示例：`TAKE_DOWN` |
| `note` | `string` | 否 | 处理说明，将回执给举报人；示例：`已核实，商品强制下架并警告卖家` |

请求示例：

```json
{
  "accepted": true,
  "action": "TAKE_DOWN",
  "note": "已核实，商品强制下架并警告卖家"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 举报 ID；示例：`70001` |
| `reporterId` | `string` | 举报人用户 ID；示例：`10002` |
| `reporterNickname` | `string` | 举报人昵称；示例：`小红` |
| `targetType` | `string` | 举报目标类型；可选值：`ITEM` / `USER` / `MESSAGE`；示例：`ITEM` |
| `targetId` | `string` | 举报目标 ID；示例：`20001` |
| `targetSummary` | `string` | 目标摘要，便于管理端列表直接展示；示例：`九成新 iPad Air 5` |
| `reasonType` | `string` | 举报原因；可选值：`PROHIBITED` / `FAKE_DESCRIPTION` / `PRICE_FRAUD` / `ABUSIVE` / `AD_SPAM` / `PRIVACY` / `OTHER`；示例：`FAKE_DESCRIPTION` |
| `description` | `string` | 补充说明；示例：`商品描述与实物严重不符。` |
| `evidenceUrls` | `array<string>` | 证据图片 URL |
| `status` | `string` | 处理状态；可选值：`PENDING` / `ACCEPTED` / `REJECTED`；示例：`PENDING` |
| `handlerId` | `string` | 处理人用户 ID，未处理为 null |
| `handleAction` | `string` | 处置动作，未处理为 null；可选值：`NONE` / `WARN` / `TAKE_DOWN` / `MUTE` / `BAN`；示例：`TAKE_DOWN` |
| `handleNote` | `string` | 处理说明；示例：`已核实，商品强制下架。` |
| `handledAt` | `string(date-time)` | 处理时间，未处理为 null；示例：`2026-11-11T12:00:00+08:00` |
| `createdAt` | `string(date-time)` | 举报时间；示例：`2026-11-11T11:30:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "70001",
    "reporterId": "10002",
    "reporterNickname": "小红",
    "targetType": "ITEM",
    "targetId": "20001",
    "targetSummary": "九成新 iPad Air 5",
    "reasonType": "FAKE_DESCRIPTION",
    "description": "商品描述与实物严重不符。",
    "evidenceUrls": [
      "https://cdn.example.com/imgs/evidence-1.jpg"
    ],
    "status": "PENDING",
    "handlerId": "",
    "handleAction": "TAKE_DOWN",
    "handleNote": "已核实，商品强制下架。",
    "handledAt": "2026-11-11T12:00:00+08:00",
    "createdAt": "2026-11-11T11:30:00+08:00"
  }
}
```

---

<a id="api-7-6"></a>
### 7.6 用户查询

**请求路径**：`/admin/users`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `keyword` | `string` | 否 | 关键词，匹配学号、昵称或手机号；示例：`2023010101` |
| `status` | `string` | 否 | 账号状态；可选值：`ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED`；示例：`ACTIVE` |
| `role` | `string` | 否 | 账号角色；可选值：`STUDENT` / `ADMIN` / `SUPER_ADMIN`；示例：`STUDENT` |
| `page` | `integer` | 否 | 页码，从 1 开始；示例：`1` |
| `size` | `integer` | 否 | 每页条数，默认 20，最大 50；示例：`20` |

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `total` | `integer(int64)` | 总记录数；示例：`1024` |
| `pages` | `integer` | 总页数；示例：`52` |
| `current` | `integer` | 当前页码；示例：`1` |
| `size` | `integer` | 每页条数；示例：`20` |
| `records` | `array<AdminUserVO>` | 当前页用户列表 |
| `records[].id` | `string` | 用户 ID；示例：`10001` |
| `records[].username` | `string` | 学号/用户名；示例：`2023010101` |
| `records[].nickname` | `string` | 昵称；示例：`小明` |
| `records[].avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `records[].phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `records[].campus` | `string` | 校区；示例：`主校区` |
| `records[].bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `records[].creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `records[].createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |
| `records[].status` | `string` | 账号状态；可选值：`ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED`；示例：`ACTIVE` |
| `records[].role` | `string` | 账号角色；可选值：`STUDENT` / `ADMIN` / `SUPER_ADMIN`；示例：`STUDENT` |
| `records[].identityVerified` | `boolean` | 是否通过学籍校验；示例：`true` |
| `records[].ratingAvg` | `number(double)` | 平均星级；示例：`4.8` |
| `records[].ratingCount` | `integer` | 评价数；示例：`25` |
| `records[].soldCount` | `integer` | 累计卖出数；示例：`12` |
| `records[].lastLoginAt` | `string(date-time)` | 最后登录时间；示例：`2026-11-11T09:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "total": 1024,
    "pages": 52,
    "current": 1,
    "size": 20,
    "records": [
      {
        "id": "10001",
        "username": "2023010101",
        "nickname": "小明",
        "avatar": "https://cdn.example.com/avatar/10001.png",
        "phone": "138****8000",
        "campus": "主校区",
        "bio": "数码爱好者，交易爽快",
        "creditScore": 100,
        "createdAt": "2026-09-01T09:00:00+08:00",
        "status": "ACTIVE",
        "role": "STUDENT",
        "identityVerified": true,
        "ratingAvg": 4.8,
        "ratingCount": 25,
        "soldCount": 12,
        "lastLoginAt": "2026-11-11T09:20:00+08:00"
      }
    ]
  }
}
```

---

<a id="api-7-7"></a>
### 7.7 封禁用户

**请求路径**：`/admin/users/{userId}/ban`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `userId` | `string` | 是 | 用户 ID；示例：`10001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `durationDays` | `integer` | 是 | 封禁天数；0 表示永久封禁；示例：`7` |
| `reason` | `string` | 是 | 封禁原因，将展示给用户；示例：`多次发布违禁物品` |

请求示例：

```json
{
  "durationDays": 7,
  "reason": "多次发布违禁物品"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 用户 ID；示例：`10001` |
| `username` | `string` | 学号/用户名；示例：`2023010101` |
| `nickname` | `string` | 昵称；示例：`小明` |
| `avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `campus` | `string` | 校区；示例：`主校区` |
| `bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |
| `status` | `string` | 账号状态；可选值：`ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED`；示例：`ACTIVE` |
| `role` | `string` | 账号角色；可选值：`STUDENT` / `ADMIN` / `SUPER_ADMIN`；示例：`STUDENT` |
| `identityVerified` | `boolean` | 是否通过学籍校验；示例：`true` |
| `ratingAvg` | `number(double)` | 平均星级；示例：`4.8` |
| `ratingCount` | `integer` | 评价数；示例：`25` |
| `soldCount` | `integer` | 累计卖出数；示例：`12` |
| `lastLoginAt` | `string(date-time)` | 最后登录时间；示例：`2026-11-11T09:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "10001",
    "username": "2023010101",
    "nickname": "小明",
    "avatar": "https://cdn.example.com/avatar/10001.png",
    "phone": "138****8000",
    "campus": "主校区",
    "bio": "数码爱好者，交易爽快",
    "creditScore": 100,
    "createdAt": "2026-09-01T09:00:00+08:00",
    "status": "ACTIVE",
    "role": "STUDENT",
    "identityVerified": true,
    "ratingAvg": 4.8,
    "ratingCount": 25,
    "soldCount": 12,
    "lastLoginAt": "2026-11-11T09:20:00+08:00"
  }
}
```

---

<a id="api-7-8"></a>
### 7.8 解封用户

**请求路径**：`/admin/users/{userId}/unban`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `userId` | `string` | 是 | 用户 ID；示例：`10001` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `reason` | `string` | 是 | 解封原因；示例：`申诉材料齐全，已核实` |

请求示例：

```json
{
  "reason": "申诉材料齐全，已核实"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 用户 ID；示例：`10001` |
| `username` | `string` | 学号/用户名；示例：`2023010101` |
| `nickname` | `string` | 昵称；示例：`小明` |
| `avatar` | `string` | 头像 URL；示例：`https://cdn.example.com/avatar/10001.png` |
| `phone` | `string` | 手机号，仅本人可见且脱敏；示例：`138****8000` |
| `campus` | `string` | 校区；示例：`主校区` |
| `bio` | `string` | 个人简介；示例：`数码爱好者，交易爽快` |
| `creditScore` | `integer` | 信用分，初始 100；示例：`100` |
| `createdAt` | `string(date-time)` | 注册时间；示例：`2026-09-01T09:00:00+08:00` |
| `status` | `string` | 账号状态；可选值：`ACTIVE` / `LIMITED` / `MUTED` / `BANNED` / `DELETED`；示例：`ACTIVE` |
| `role` | `string` | 账号角色；可选值：`STUDENT` / `ADMIN` / `SUPER_ADMIN`；示例：`STUDENT` |
| `identityVerified` | `boolean` | 是否通过学籍校验；示例：`true` |
| `ratingAvg` | `number(double)` | 平均星级；示例：`4.8` |
| `ratingCount` | `integer` | 评价数；示例：`25` |
| `soldCount` | `integer` | 累计卖出数；示例：`12` |
| `lastLoginAt` | `string(date-time)` | 最后登录时间；示例：`2026-11-11T09:20:00+08:00` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "10001",
    "username": "2023010101",
    "nickname": "小明",
    "avatar": "https://cdn.example.com/avatar/10001.png",
    "phone": "138****8000",
    "campus": "主校区",
    "bio": "数码爱好者，交易爽快",
    "creditScore": 100,
    "createdAt": "2026-09-01T09:00:00+08:00",
    "status": "ACTIVE",
    "role": "STUDENT",
    "identityVerified": true,
    "ratingAvg": 4.8,
    "ratingCount": 25,
    "soldCount": 12,
    "lastLoginAt": "2026-11-11T09:20:00+08:00"
  }
}
```

---

<a id="api-7-9"></a>
### 7.9 分类列表（含停用）

**请求路径**：`/admin/categories`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `array<Category>` | 业务数据，结构见下表 |

`data` 数组元素字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 分类 ID；示例：`101` |
| `name` | `string` | 分类名称；示例：`手机` |
| `parentId` | `string` | 父分类 ID，顶级为 0；示例：`1` |
| `level` | `integer` | 层级，1 或 2；示例：`2` |
| `icon` | `string` | 图标地址或 emoji；示例：`📱` |
| `sort` | `integer` | 排序值，升序展示；示例：`10` |
| `itemCount` | `integer` | 在售商品数；示例：`36` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": [
    {
      "id": "101",
      "name": "手机",
      "parentId": "1",
      "level": 2,
      "icon": "📱",
      "sort": 10,
      "itemCount": 36
    }
  ]
}
```

---

<a id="api-7-10"></a>
### 7.10 新增分类

**请求路径**：`/admin/categories`

**请求方式**：`POST`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `name` | `string` | 是 | 分类名称；示例：`相机` |
| `parentId` | `string` | 否 | 父分类 ID，顶级传 0；示例：`1` |
| `icon` | `string` | 否 | 图标地址或 emoji；示例：`📷` |
| `sort` | `integer` | 否 | 排序值，越小越靠前；示例：`10` |

请求示例：

```json
{
  "name": "相机",
  "parentId": "1",
  "icon": "📷",
  "sort": 10
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 分类 ID；示例：`101` |
| `name` | `string` | 分类名称；示例：`手机` |
| `parentId` | `string` | 父分类 ID，顶级为 0；示例：`1` |
| `level` | `integer` | 层级，1 或 2；示例：`2` |
| `icon` | `string` | 图标地址或 emoji；示例：`📱` |
| `sort` | `integer` | 排序值，升序展示；示例：`10` |
| `itemCount` | `integer` | 在售商品数；示例：`36` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "101",
    "name": "手机",
    "parentId": "1",
    "level": 2,
    "icon": "📱",
    "sort": 10,
    "itemCount": 36
  }
}
```

---

<a id="api-7-11"></a>
### 7.11 修改分类

**请求路径**：`/admin/categories/{categoryId}`

**请求方式**：`PUT`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `categoryId` | `string` | 是 | 分类 ID；示例：`101` |

Query 参数：

无

**JSON 请求体**：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `name` | `string` | 否 | 分类名称；示例：`相机/摄影` |
| `icon` | `string` | 否 | 图标地址或 emoji；示例：`📷` |
| `sort` | `integer` | 否 | 排序值；示例：`10` |
| `status` | `string` | 否 | 分类状态；可选值：`ENABLED` / `DISABLED`；示例：`ENABLED` |

请求示例：

```json
{
  "name": "相机/摄影",
  "icon": "📷",
  "sort": 10,
  "status": "ENABLED"
}
```

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `id` | `string` | 分类 ID；示例：`101` |
| `name` | `string` | 分类名称；示例：`手机` |
| `parentId` | `string` | 父分类 ID，顶级为 0；示例：`1` |
| `level` | `integer` | 层级，1 或 2；示例：`2` |
| `icon` | `string` | 图标地址或 emoji；示例：`📱` |
| `sort` | `integer` | 排序值，升序展示；示例：`10` |
| `itemCount` | `integer` | 在售商品数；示例：`36` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "id": "101",
    "name": "手机",
    "parentId": "1",
    "level": 2,
    "icon": "📱",
    "sort": 10,
    "itemCount": 36
  }
}
```

---

<a id="api-7-12"></a>
### 7.12 删除分类

**请求路径**：`/admin/categories/{categoryId}`

**请求方式**：`DELETE`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

| 参数名 | 类型 | 是否必须 | 说明 |
| --- | --- | --- | --- |
| `categoryId` | `string` | 是 | 分类 ID；示例：`101` |

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `null` | 无业务数据，固定为 `null` |

`data` 为 `null`，无业务字段。

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": null
}
```

---

<a id="api-7-13"></a>
### 7.13 数据概览

**请求路径**：`/admin/stats`

**请求方式**：`GET`

**是否需要登录**：是（需要 Bearer JWT）

**请求参数**

路径参数：

无

Query 参数：

无

**JSON 请求体**：无

**返回数据**

统一响应结构：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `code` | `integer` | 业务状态码，0 表示成功，其他见“常见错误码” |
| `message` | `string` | 提示信息 |
| `data` | `object` | 业务数据，结构见下表 |

`data` 字段：

| 名称 | 类型 | 说明 |
| --- | --- | --- |
| `userCount` | `integer` | 注册用户总数；示例：`1024` |
| `onSaleCommodityCount` | `integer` | 在售商品数；示例：`236` |
| `orderCount` | `integer` | 订单总数；示例：`580` |
| `pendingReportCount` | `integer` | 待处理举报数；示例：`3` |
| `pendingAuditCount` | `integer` | 待审核商品数；示例：`7` |

**响应示例**

```json
{
  "code": 0,
  "message": "OK",
  "data": {
    "userCount": 1024,
    "onSaleCommodityCount": 236,
    "orderCount": 580,
    "pendingReportCount": 3,
    "pendingAuditCount": 7
  }
}
```

---

## 附录：状态取值

### 商品状态（9 种）

| 状态值 | 含义 | 说明 |
| --- | --- | --- |
| `PENDING_REVIEW` | 待审核 | 发布后命中敏感词或需要人工审核 |
| `ON_SALE` | 在售 | 公开列表可见，买家可发起订单 |
| `RESERVED` | 已预订 | 存在进行中的订单，暂停对其他买家可售 |
| `SOLD` | 已售出 | 交易完成 |
| `OFF_SHELF` | 已下架 | 卖家主动下架 |
| `REJECTED` | 审核驳回 | 管理员驳回，卖家修改后可重新提交 |
| `EXPIRED` | 已过期 | 发布 60 天后自动下架 |
| `BANNED` | 违规下架 | 管理员强制下架 |
| `DELETED` | 已删除 | 逻辑删除 |

### 订单状态（8 种）

| 状态值 | 含义 | 说明 |
| --- | --- | --- |
| `PENDING_SELLER` | 待卖家确认 | 买家下单后，等待卖家在 24 小时内处理 |
| `AGREED` | 已同意待交付 | 卖家同意购买意向，约定交付时间地点 |
| `DELIVERED` | 已交付待确认 | 卖家标记已交付，等待买家确认 |
| `COMPLETED` | 已完成 | 买家确认收货，或交付 48 小时后自动完成 |
| `CANCELLED` | 已取消 | 买家、卖家、系统或管理员取消 |
| `REJECTED` | 卖家拒绝 | 卖家拒绝本次购买意向 |
| `EXPIRED` | 超时失效 | 卖家 24 小时未处理，系统自动拒绝 |
| `DISPUTED` | 争议中 | 交付后出现申诉或举报，等待管理员处理 |

> 说明：OpenAPI 为兼容既有前端，订单对外仍保留 4 个枚举值；数据库按上表 8 状态机存储，服务层负责映射。

### 订单状态 API 枚举映射

| API 枚举 | 数据库状态 | 说明 |
| --- | --- | --- |
| `PENDING_PAYMENT` | `PENDING_SELLER` | 已下单，待卖家确认 |
| `PAID` | `AGREED` / `DELIVERED` | 卖家已同意，待交付或已交付 |
| `COMPLETED` | `COMPLETED` | 交易完成 |
| `CANCELLED` | `CANCELLED` / `REJECTED` / `EXPIRED` | 取消、拒绝或超时 |
