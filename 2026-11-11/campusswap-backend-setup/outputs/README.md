# CampusSwap 后端工程初始化说明

本目录包含接口文档、数据库脚本与使用说明；后端源码、`pom.xml`、`application.yml` 已按要求落在工作区根目录 `d:\JAVA\JAVA-code\CampusSwap`。

## 1. 产物清单

| 文件 | 说明 |
| --- | --- |
| `openapi.json` | OpenAPI 3.0.3 单文件，可直接导入 Apifox / Swagger UI |
| `schema.sql` | MySQL 8 DDL：14 张表 + 分类种子数据 |
| `README.md` | 本说明 |

根目录新增：

```
d:\JAVA\JAVA-code\CampusSwap
├── pom.xml
├── src
│   └── main
│       ├── java\com\campusswap\CampusSwapApplication.java
│       └── resources\application.yml
└── .idea
    ├── misc.xml                 # Maven 项目识别 + JDK 17 + 输出目录
    ├── compiler.xml             # 注解处理（Lombok）+ 字节码 17
    ├── encodings.xml            # UTF-8
    ├── CampusSwap.iml           # 源码/资源/输出目录
    └── runConfigurations\CampusSwapApplication.xml
```

## 2. 导入 Apifox

1. 打开 Apifox，进入目标项目。
2. 选择「项目设置 → 导入数据 → OpenAPI / Swagger」。
3. 选择 `outputs/openapi.json`，导入方式选择「覆盖」或「新建」。
4. 导入后确认环境变量：`baseUrl = http://localhost:8080/api/v1`。
5. 鉴权方式已内置 `bearerAuth`（HTTP Bearer JWT）。登录/注册接口拿到 `accessToken` 后，在 Apifox 环境里配置 `Authorization: Bearer {{accessToken}}` 即可。

文档规模：38 个路径、49 个操作、58 个复用 schema、15 个中文分组。

- 原有 Apifox 操作 24 个（认证 3、用户 3、分类 1、商品 7、收藏 3、订单 6、文件 1）
- 本次补齐 25 个：会话消息 6、评价 4、举报 2、管理端 13

统一响应：

```json
{ "code": 0, "message": "OK", "data": {} }
```

错误码：`40001` 参数校验失败、`40101` 未登录/Token 失效、`40301` 无权限、`40401` 资源不存在、`40901` 状态冲突或重复操作。

## 3. 数据库

### 3.1 执行

```bash
mysql -u root -p < schema.sql
```

脚本会创建数据库 `campus_swap`（`utf8mb4` / `utf8mb4_0900_ai_ci` / InnoDB），建 14 张表并写入 32 条分类种子数据。脚本使用 `CREATE TABLE IF NOT EXISTS` 与 `INSERT IGNORE`，可重复执行。

### 3.2 表清单

| # | 表 | 说明 |
| --- | --- | --- |
| 1 | `user` | 用户（学号、邮箱、昵称唯一；角色、状态、信用分、登录锁定） |
| 2 | `category` | 分类（树形，`parent_id = 0` 为顶级） |
| 3 | `item` | 商品（9 状态状态机、成色、交付方式、统计与违规字段） |
| 4 | `item_image` | 商品图片（有序，`sort = 0` 为封面） |
| 5 | `trade_order` | 交易订单（8 状态状态机、商品快照、超时截止时间） |
| 6 | `conversation` | 会话（`item + buyer + seller` 唯一） |
| 7 | `message` | 消息（TEXT/IMAGE/SYSTEM） |
| 8 | `review` | 评价（`order + reviewer` 唯一，1~5 星） |
| 9 | `report` | 举报（多态目标 ITEM/USER/MESSAGE） |
| 10 | `favorite` | 收藏（`user + item` 唯一） |
| 11 | `admin_log` | 管理操作审计日志（只增不删） |
| 12 | `sensitive_word` | 敏感词库 |
| 13 | `notification` | 站内通知（P1） |
| 14 | `email_verification` | 邮箱验证码（注册/找回密码，对应 F-ACC-02） |

### 3.3 状态机

商品状态（`item.status`，对应需求 7.11）：

```
PENDING_REVIEW -> ON_SALE -> RESERVED -> SOLD
ON_SALE -> OFF_SHELF / BANNED / EXPIRED
PENDING_REVIEW -> REJECTED -> PENDING_REVIEW
OFF_SHELF / EXPIRED / BANNED -> ON_SALE
OFF_SHELF / REJECTED / EXPIRED / BANNED -> DELETED
```

订单状态（`trade_order.status`，对应需求 7.12）：

```
PENDING_SELLER -> AGREED -> DELIVERED -> COMPLETED
PENDING_SELLER -> REJECTED / CANCELLED / EXPIRED
AGREED -> CANCELLED
DELIVERED -> DISPUTED -> COMPLETED / CANCELLED
```

一致性保障：

- `item.status`、`trade_order.status`、`user.status`、`report.status` 等均有 `CHECK` 约束。
- `trade_order` 使用生成列 `active_flag` 与唯一索引 `uk_order_item_active(item_id, active_flag)`，保证一件商品同一时刻最多一个进行中订单。

### 3.4 与 API 状态枚举的对应关系

接口文档为兼容既有前端，保留了 Apifox 的对外枚举；数据库按需求文档的完整状态机存储，服务层需做映射：

| API（OpenAPI） | 数据库（DDL） |
| --- | --- |
| 商品 `ON_SALE / OFF_SHELF / SOLD` | 同名状态；其余 `PENDING_REVIEW / RESERVED / REJECTED / EXPIRED / BANNED / DELETED` 由管理端与「我的商品」返回 |
| 订单 `PENDING_PAYMENT` | `PENDING_SELLER`（已下单，待卖家确认） |
| 订单 `PAID` | `AGREED`（已同意待交付）或 `DELIVERED`（已交付待确认） |
| 订单 `COMPLETED` / `CANCELLED` | 同名状态；另外库内还有 `REJECTED / EXPIRED / DISPUTED` |

## 4. 后端工程与启动

### 4.1 需要修改的配置

打开 `src/main/resources/application.yml`，修改以下占位值：

| 配置项 | 说明 |
| --- | --- |
| `spring.datasource.username` | MySQL 用户名，默认占位 `root` |
| `spring.datasource.password` | MySQL 密码，默认占位 `change_me` |
| `spring.datasource.url` | 数据库地址/库名，默认 `localhost:3306/campus_swap` |
| `campusswap.jwt.secret` | 至少 32 字节的随机密钥 |
| `campusswap.campus.name` / `email-domain` | 学校名称与校园邮箱后缀 |

Redis 默认连接 `localhost:6379`，用于登出黑名单与浏览量计数；本机没有 Redis 时不影响启动，首次使用相关功能才会建立连接。

### 4.2 启动方式

IDEA：

1. 用 IDEA 打开工作区根目录 `d:\JAVA\JAVA-code\CampusSwap`。
2. 等待 Maven 自动导入（`pom.xml` 已被识别为 Maven 项目，JDK 为 17）。
3. 右上角运行配置选择 `CampusSwapApplication`，点击运行。

命令行（已验证）：

```bash
mvn -DskipTests compile
mvn spring-boot:run
```

启动成功后：

```
Tomcat started on port 8080 (http) with context path '/api/v1'
Started CampusSwapApplication
```

健康检查入口（当前无业务代码，返回 404 属于正常）：

```
http://localhost:8080/api/v1/
```

## 5. 与前端 / nginx 对接

- 前端 `api.js` 的 `baseURL` 为 `/api/v1`，后端 `server.servlet.context-path` 也是 `/api/v1`，两端一致。
- nginx 只需把 `/api/v1/...` 原样转发到 `http://127.0.0.1:8080`，**不要做路径重写**：

```nginx
location /api/ {
    proxy_pass http://127.0.0.1:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Real-IP $remote_addr;
}
```

本次未修改任何 nginx 文件（`nginx.exe`、`conf/`、`logs/`、`temp/`）和前端产物目录；上面的片段仅用于对接说明。

## 6. 已完成的校验

| 项目 | 结果 |
| --- | --- |
| OpenAPI JSON 解析 | 通过 |
| OpenAPI `$ref` 解析 | 297 处全部可解析，无重复 `operationId` |
| 操作覆盖 | 49 个操作（原 24 + 新增 25） |
| DDL 解析（MySQL 方言） | 18 条语句全部可解析 |
| 表数量 | 14 张，命名全部命中预期清单 |
| 种子数据 | 8 个顶级 + 24 个二级分类，共 32 条 |
| Maven 编译 | `BUILD SUCCESS` |
| Spring Boot 启动 | 成功监听 8080，context path `/api/v1` |

## 7. 本次未包含

- 未编写 Controller / Service / Mapper / Entity 等业务代码。
- 未编写存储过程、触发器。
- 未在本地 MySQL 执行 DDL（本机 MySQL 服务需要密码，未擅自使用或修改账号）。
- 未改动 `nginx.exe`、`conf/`、`logs/`、`temp/` 与 `2026-11-11/campusswap-frontend/outputs/`。
