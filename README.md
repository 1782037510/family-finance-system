# 家庭财务管理系统（SpringBoot 3 + Vue 3）

毕业设计项目：面向家庭的收支记账、票据留存、预算管控与报销审批系统。
后端 Spring Boot 3 + MyBatis-Plus + Sa-Token + MySQL 8 + Redis，前端 Vue 3 + TypeScript + Vite + Element Plus，容器化用 Docker Compose 编排。

---

## 一、目录结构

```
finance-project/
├── finance-server/          后端（Spring Boot 3）
│   ├── src/main/java/com/finance/
│   │   ├── controller/      9 个接口类
│   │   ├── service/impl/    业务实现
│   │   ├── mapper/          数据访问（注解 + XML）
│   │   ├── common/          统一返回、异常、AOP 审计、工具
│   │   └── config/          安全、跨域、对象存储、MyBatis
│   ├── src/main/resources/  application.yml / application-docker.yml
│   ├── Dockerfile           只 COPY 已编译的 jar，不烧编译过程
│   └── pom.xml
├── finance-web/             前端（Vue 3 + TS）
│   ├── src/api/             接口封装（含 blob 下载的统一判定）
│   ├── src/views/           11 个页面
│   ├── src/utils/           金额、月份等公共格式化
│   └── Dockerfile           多阶段构建，Nginx 托管
├── sql/
│   ├── 01_schema.sql        建库建表（11 张表，含索引/唯一键/生成列）
│   ├── 02_init_data.sql     初始化数据（角色、权限、管理员、账套、分类预算）
│   ├── 03_upgrade_review.sql 增量升级脚本（幂等，可重复执行）
│   ├── local-data.sql       演示数据快照（可选，仅本地演示用，不要挂进 initdb）
│   └── _check.sql           排查用的小查询
├── test/                    回归脚本（见第五节）
├── 验收截图/                验收与回归截图
├── docker-compose.yml       编排（MySQL / Redis / RustFS / 后端 / 前端）
├── .env.example             环境变量模板（不含真实口令）
└── README.md
```

---

## 二、快速启动

### 1. 准备环境变量

```bash
cp .env.example .env
# 修改 .env 里的 DB_PASSWORD / MINIO_ACCESS_KEY / MINIO_SECRET_KEY
```

> 配置文件里**不写弱默认口令**：`application-docker.yml` 用 `${DB_PASSWORD}` 直取环境变量，
> 变量缺失时后端会启动失败，避免"带着 123456 上线还以为是默认值"。
> `.env` 只用于本地演示，**不进交付包**。

### 2. 起容器

```bash
docker compose up -d --build
docker compose ps
```

| 服务 | 宿主端口 | 说明 |
| --- | --- | --- |
| 前端 Nginx | 8090 | 访问入口 http://127.0.0.1:8090 |
| 后端 | 8080 | /api 接口，Actuator 只暴露 health |
| MySQL | 3307 | 避开本机 3306 |
| Redis | 6380 | 避开本机 6379 |
| RustFS(S3) | 9000 / 9001 | 对象存储，接口与 MinIO 兼容 |

### 3. 数据库初始化（重点：到底用哪套脚本）

MySQL 容器**只挂载两个脚本**到 `/docker-entrypoint-initdb.d`：

```
./sql/01_schema.sql   -> 建库建表
./sql/02_init_data.sql -> 初始化角色/权限/管理员/账套/分类
```

即：**全新库 = 01 + 02**，首次启动容器时自动执行，表结构与当前代码一致。

`03_upgrade_review.sql` 是给**已有旧库**做增量升级用的（补 `pending_key` 生成列与唯一键、
补 `bill:edit` 权限、把数据范围 2 收敛为 3），已改成幂等脚本，重复执行不会报
`1060 Duplicate column`。执行方式：

```bash
docker cp sql/03_upgrade_review.sql finance-mysql:/tmp/03.sql
docker exec finance-mysql sh -c "mysql -uroot -p\$DB_PASSWORD --default-character-set=utf8mb4 finance_db < /tmp/03.sql"
```

`local-data.sql` 是**早期导出的演示数据快照**（结构较旧，且含 perf1..perf40 压测账号），
只用于本地恢复演示数据，**不要挂进 initdb、不要用于初始化新库**。恢复方式：

```bash
docker cp sql/local-data.sql finance-mysql:/tmp/local.sql
docker exec finance-mysql sh -c "mysql -uroot -p\$DB_PASSWORD finance_db < /tmp/local.sql"
```

### 4. 初始账号

| 账号 | 密码 | 角色 | 数据范围 |
| --- | --- | --- | --- |
| admin | 123456 | 系统管理员 | 全部账套 |
| qa_finance | 123456 | 财务管理员 | 全部账套（有审核、导出） |
| qa_member | 123456 | 普通成员 | 仅本人 |

`qa_*` 是回归脚本用的演示账号，正式部署请删除或改密。登录页不再预填账号密码，
仅当构建时设置 `VITE_DEMO_TIP=true` 才显示"演示环境"提示。

---

## 三、主要功能

1. **财务看板**：本月收入/支出/结余、近 6 月趋势、支出分类占比（含空态）。
2. **收支账单**：增删改查、多条件筛选、分页、本页合计、导出 Excel（>5000 条明确拒绝）。
3. **票据附件**：上传（魔数校验 + 10MB 限制）、缩略图、预签名看图、后端中转下载、删除。
4. **报销管理**：提交、撤销、审核（自审拦截、状态机条件更新、通过后自动生成账单并占预算）。
5. **统计报表**：月度趋势、分类排行（合计行）、请求序号防竞态。
6. **分类预算**：分类维护、预算额度、使用率（预算/已用/剩余）。
7. **系统管理**：用户、角色（两档数据范围）、权限树、审计日志（变更快照 + 技术详情折叠）。

---

## 四、关键设计说明

| 主题 | 做法 |
| --- | --- |
| 预算并发 | Redis 分布式锁（账套+分类+月份）串行化"查已用 → 插账单"；锁在**事务提交后**释放；预算统计用 `FOR UPDATE` 当前读，避免 REPEATABLE READ 旧快照穿透 |
| 报销幂等 | 生成列 `pending_key` + 唯一索引，同一人同账套同分类同金额只允许一张待审核单 |
| 重复审核 | `UPDATE ... WHERE status = 0` 条件更新，受影响行数为 0 即状态已变更 |
| 数据权限 | 角色 `data_scope`：1 仅本人 / 3 全部账套；查询层强制拼接 `user_id` |
| 审计日志 | AOP 记录操作人、业务、类型、入参；修改/作废由 service 通过 `OperateLogContext` 提供**真实旧值** |
| 文件校验 | 不信任扩展名与 Content-Type，按文件头魔数判定；xlsx 额外要求含 `[Content_Types].xml` |
| 前端错误提示 | 拦截器统一提示并打标记，页面 `toastError` 不重复弹；blob 响应先判内容再落盘 |

---

## 五、测试脚本（test/）

| 脚本 | 覆盖 | 运行 |
| --- | --- | --- |
| `regression-test.ps1` | 77 项接口回归：可用性、账套分类、账单、报销闭环、附件全链路、导出、越权、整改专项 | `& .\test\regression-test.ps1` |
| `ui_regression.py` | 20 项浏览器回归：登录、看板、票据上传下载、Excel 导出、账套/系统页截图与乱码检查 | `python test\ui_regression.py` |
| `concurrency_audit.py` | 并发审核抢预算：500 元预算 3 张 400 元报销单同时审核，应只过 1 张 | `python test\concurrency_audit.py` |
| `api-smoke-test.ps1` | 早期冒烟脚本，保留作参考 | `& .\test\api-smoke-test.ps1` |

可移植性：脚本用 `$PSScriptRoot` 定位自身目录，接口地址支持环境变量覆盖
（`FINANCE_BASE_URL`、`FINANCE_USER`、`FINANCE_PWD`、`FINANCE_SHOT_DIR`）。
导出超限用例需要直连数据库造数，默认跳过，显式开启：

```powershell
$env:FINANCE_STRESS_EXPORT = '1'
$env:FINANCE_DOCKER = 'C:\Program Files\Docker\...\docker.exe'   # 可选，默认 docker
& .\test\regression-test.ps1
```

---

## 六、已知限制与后续规划

以下问题在 3 稿中**如实列出**，不当作已完成项：

1. **审计日志的"技术详情"**：日志详情折叠面板里仍显示 traceId，供研发排障，默认收起；若要求"完全不展示"，需在日志页删除该折叠区。
2. **HTTP 状态码口径**：只有未登录(401)、权限点不足(403)、路径不存在(404)、参数校验失败(400) 使用 HTTP 状态码；业务异常（超预算 1101、状态已变更 1103 等）是 HTTP 200 + body.code。文档与答辩按此口径表述，避免"返回 403/400"的误解。
3. **数据范围只剩两档**：历史值 2（本账套）已随实现收敛为 3，`03_upgrade_review.sql` 里有对应 `UPDATE`；若旧库未执行该脚本，界面会显示 2 但行为等同 3。
4. **批量作废**：目前只能逐条作废，未提供批量接口。
5. **数据库层兜底**：预算只由应用层锁 + 校验保证，未加触发器/约束兜底；极端情况下（绕过应用直连改库）无法拦截。
6. **压测账号**：`perf1..perf40`、`qa_*` 仅存在于 `local-data.sql`（演示库），正式库不含；如需彻底清理可执行 `DELETE FROM t_user WHERE username LIKE 'perf%'`。
7. **`t_idempotent` 表**：早期幂等设计遗留，当前代码未引用，保留表结构未删。
8. **对象存储命名**：容器已换 RustFS，但后端仍用 minio-java SDK、配置前缀仍为 `minio.*`，属历史命名，不影响功能。
9. **无障碍**：仅布局层（logo、菜单、用户菜单）补了 `aria-label`，页面内图标按钮尚未全量补齐。
10. **回归脚本的生产级化**：已去掉硬编码路径与端口，但仍依赖演示账号；并发脚本目前是"一次性验证"性质，未纳入 CI。

---

## 七、版本记录

| 版本 | 内容 |
| --- | --- |
| 1 稿 | 完成主体功能与容器化部署，通过首轮同行检查 |
| 2 稿 | 按首轮意见整改 20 项（自审拦截、票据归属校验、密钥参数化、CORS 白名单、导出上限、金额千分位等） |
| 3 稿 | 按第二轮意见整改 19 项：交付包瘦身与去明文口令、SQL 幂等化与 initdb 收敛、预算锁时机 + 当前读、审计真实前后快照、撤销口径、重置密码清锁、附件下载错误判定、脚本可移植性、金额/月份/aria 等细节 |

详细整改说明见《修改介绍与解释2》。
