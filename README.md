# CampusSwap 校园二手交易平台

面向校园场景的二手交易平台后端，基于 Spring Boot 3 + MySQL + Redis 实现，前后端分离，已部署至阿里云 ECS（Nginx 反向代理 + systemd 托管）。

核心链路：**注册登录 → 发布商品（先审后发）→ 浏览检索 → 下单占位 → 卖家确认 → 模拟支付 → 发货 → 确认收货 → 互评**，并配套收藏、举报、站内消息（WebSocket 实时）、通知与管理后台。

---

## 功能特性

| 模块 | 说明 |
| --- | --- |
| 用户 | 注册（学号 + 昵称）、登录（JWT + Redis 白名单，连续失败锁定）、资料修改、密码修改、公开主页 |
| 商品 | 发布（进入待审核）、编辑（修改后重新审核）、上下架、详情、关键词/分类/价格/校区检索、我的商品 |
| 订单 | 下单占位、卖家同意/拒绝、模拟支付、发货、确认收货、买家取消、30 分钟未支付自动取消 |
| 评价 | 买卖双方互评、匿名展示、同一订单同一评价人去重、评分与评价数聚合到用户 |
| 互动 | 收藏（含列表缓存）、举报（管理员处理）、站内消息会话、站内通知 |
| 管理端 | 商品审核、用户封禁、举报处理、操作日志、分类管理 |
| 实时 | WebSocket + Redis Pub/Sub 跨实例推送，同账号多端在线 |

---

## 技术栈

| 分类 | 技术 |
| --- | --- |
| 语言 / 运行时 | Java 17 |
| 框架 | Spring Boot 3.3、Spring MVC、Spring WebSocket |
| 持久层 | MyBatis-Plus 3.5、PageHelper 分页、MySQL 8 |
| 缓存 / 中间件 | Redis（缓存、登录态白名单、分布式锁、Pub/Sub） |
| 鉴权 | JWT + BCrypt |
| 对象存储 | 阿里云 OSS |
| 文档 | springdoc OpenAPI（Swagger UI） |
| 工具 | Hutool、Maven、JMeter |

---

## 目录结构

```
CampusSwap
├─ src/main/java/com/campusswap
│  ├─ config/        全局配置（拦截器、异常处理、WebSocket、OpenAPI、Redis 订阅）
│  ├─ controller/    13 个 REST 控制器
│  ├─ service/       业务接口与实现（含 impl/）
│  ├─ mapper/        MyBatis-Plus Mapper 接口
│  ├─ entity/        数据库实体
│  ├─ dto/ vo/       入参 / 出参模型
│  ├─ ordertask/     定时任务（订单超时取消、商品过期下架）
│  ├─ websocket/     WebSocket 会话管理与消息投递
│  └─ utils/         JWT、OSS、Result 封装、用户上下文等
├─ src/main/resources
│  ├─ application.yml
│  ├─ mapper/        MyBatis XML
│  └─ *.lua          Redis 分布式锁脚本
├─ nginx-config/     前端静态资源与 Nginx 配置参考
├─ sql/schema.sql    数据库表结构（仅结构，无数据）
└─ 接口文档/api-doc.md
```

服务端口 `8080`，统一前缀 `context-path: /api/v1`，即接口地址形如 `http://localhost:8080/api/v1/items`。

---

## 核心设计

- **缓存三防**：商品详情采用 Cache-Aside；空值缓存防穿透、TTL 叠加 0~60s 随机值防雪崩、`setIfAbsent` 互斥重建 + Lua 脚本校验持有者后释放锁防击穿；分类、列表、收藏列表缓存各自独立失效。
- **并发下单**：`trade_order` 上 `UNIQUE(item_id, active_flag)` 约束「同一商品同时只有一个进行中订单」，捕获 `DuplicateKeyException` 兜底，`@Transactional` 保证商品占位与订单创建原子性。
- **状态机**：商品 `PENDING_REVIEW → ON_SALE ⇄ OFF_SHELF → RESERVED → SOLD`，另有 `REJECTED`/`EXPIRED`；服务层拒绝非法流转，编辑在售商品会重置为待审核。
- **乐观更新**：订单状态变更使用带原状态条件的 `UPDATE`，影响行数为 0 即抛异常回滚；卖家销量、信用分、用户评分使用 `setSql` 原子自增，避免读改写丢失更新。
- **定时任务**：订单 30 分钟未支付自动取消、商品上架 60 天到期自动下架；任务以 Redis 分布式锁防止多实例重复执行，批量恢复商品状态时附加原状态条件。
- **鉴权与安全**：JWT + Redis 白名单滑动续期，封禁用户时 `SCAN` 批量撤销其全部 Token 实现即时下线；`@Valid` 参数校验 + 全局异常处理；上传限制 5MB 并校验后缀与文件魔数，OSS 按 `uploads/{userId}/` 前缀隔离，删除仅限本人文件。
- **实时消息**：`SESSIONS` 以「用户 → 多连接」存储支持多端；跨实例投递通过 Redis Pub/Sub 广播，Redis 异常时降级为本机投递。

---

## 快速开始

### 1. 环境要求

- JDK 17、Maven 3.9+
- MySQL 8（库名 `campus_swap`，字符集 `utf8mb4`）
- Redis 6+
- 阿里云 OSS（可选，不配置则图片上传不可用）

### 2. 数据库

建库并导入表结构脚本 `sql/schema.sql`（仅表结构，不含任何业务数据）：

```bash
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS campus_swap DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -uroot -p campus_swap < sql/schema.sql
```

导入后即可注册账号使用。如需管理端权限，先注册一个账号，再将其提升为管理员：

```sql
UPDATE user SET role = 'ADMIN' WHERE student_no = '你的学号';
```

### 3. 环境变量

所有凭据通过环境变量注入，仓库内不含任何密钥：

| 变量 | 说明 | 示例 |
| --- | --- | --- |
| `DB_URL` | JDBC 连接串 | `jdbc:mysql://localhost:3306/campus_swap?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true` |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号 | `campus` / `******` |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_DATABASE` | Redis 地址与库号 | `127.0.0.1` / `6379` / `1` |
| `REDIS_PASSWORD` | Redis 密码 | `******` |
| `JWT_SECRET` | JWT 签名密钥（≥32 字节随机串） | `openssl rand -base64 48` 生成 |
| `OSS_ENDPOINT` | OSS 地域节点 | `https://oss-cn-beijing.aliyuncs.com` |
| `OSS_ACCESS_KEY_ID` / `OSS_ACCESS_KEY_SECRET` | OSS 凭据 | 建议使用 RAM 子账号，仅授权该 Bucket |
| `OSS_BUCKET` | Bucket 名称 | `your-bucket` |
| `WS_ALLOWED_ORIGINS` | WebSocket 允许来源白名单（逗号分隔，支持通配） | `http://localhost:*` |

### 4. 启动

```bash
mvn clean package -DskipTests
java -jar target/campusswap-1.0.0-SNAPSHOT.jar
```

或直接 `mvn spring-boot:run`。启动后验证：

```bash
curl http://localhost:8080/api/v1/categories
```

### 5. 前端

前端为纯静态资源，位于 `nginx-config/campusswap-frontend`，将 `index.html` 与 `assets` 放到 Nginx 站点根目录即可；`nginx-config/conf/nginx.conf` 提供了反向代理 `/api/` 与 `/ws` 的参考配置。

---

## 部署（Linux）

```ini
# /etc/systemd/system/campusswap.service
[Unit]
Description=CampusSwap backend
After=network.target mysql.service redis-server.service

[Service]
User=root
EnvironmentFile=/etc/campusswap/env
ExecStart=/usr/bin/java -Xms256m -Xmx512m -jar /opt/campusswap/app.jar
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
```

Nginx 需要为 `/api/` 配置反向代理、为 `/ws` 开启 WebSocket 升级头（`Upgrade` / `Connection: upgrade`），并把 `WS_ALLOWED_ORIGINS` 设置为实际访问来源，否则浏览器 WebSocket 握手会被拒绝。

---

## 接口文档

- Markdown 版：`接口文档/api-doc.md`（含各模块请求/响应示例、状态枚举与错误码）
- 在线版：启动后访问 `http://localhost:8080/api/v1/swagger-ui/index.html`，点击 Authorize 填入登录返回的 token 即可调试除公开接口外的所有接口

---

## 说明

- 本项目为个人学习与求职演示项目，未接入真实支付渠道，「支付」为模拟操作。
- 若用于公网部署，请自行完成域名备案、HTTPS、数据库与 Redis 的最小权限配置，并定期轮换 OSS AccessKey。
