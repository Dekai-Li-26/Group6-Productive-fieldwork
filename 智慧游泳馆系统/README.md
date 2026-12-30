# 智慧游泳馆运营管理系统

生产实习第六组最终项目。

当前已经完成全组共用的基础框架：后端基础工程、登录与角色校验、**用户自助注册**、数据库表和初始化数据、5 个实体及 Mapper；前端登录/注册页、主布局、路由守卫、管理员端与用户端角色视图，以及组长负责的泳池预约模块、平卫贺负责的教练/救生员登记模块、封越珩负责的 AI 助手模块、张雪松负责的后勤管理模块。注册只创建普通用户，管理员账号由初始化数据提供。管理员登录后进入管理首页，普通用户登录后进入泳池预约页；普通用户侧边栏只有“泳池预约、AI 助手”，管理员侧边栏还有“教练 / 救生员、后勤管理、管理首页”，顶部显示“管理端”。

## 目录结构

```text
智慧游泳馆系统/
├─ backend/        Spring Boot 后端
├─ frontend/       Vue 3 + Vite + Element Plus 前端
├─ database/       建表和初始化脚本
└─ README.md
```

## 环境与端口

- JDK 17
- Maven 3.9
- Node.js 22+（当前环境使用 Node 24）
- MySQL 8.4，端口 `3307`
- 后端端口：`8088`
- 前端端口：`5178`

## 启动步骤

### 1. 启动 MySQL 并初始化数据库

先确保本机 MySQL 8.4 正在 `3307` 端口运行，然后执行：

```powershell
cd "C:\Users\李德凯\Desktop\生产实习大作业\生产实习第六组\智慧游泳馆系统"
Get-Content -LiteralPath database\schema.sql -Raw -Encoding UTF8 | & "D:\MySQL-8.4.13\mysql-8.4.13-winx64\bin\mysql.exe" --default-character-set=utf8mb4 -h127.0.0.1 -P3307 -uroot -p123456
```

> 当前配置文件默认连接本机 `root / 123456`，可以用环境变量
> `DB_USER`、`DB_PASSWORD` 覆盖。生产或共享环境的密码不要提交到仓库。

数据库名：`smart_pool`。

演示账号：

```text
管理员：admin / admin123
普通用户：user / user123
```

登录页支持新用户自助注册；注册成功后回到登录状态，使用新账号登录。初始化的 `admin`、`user` 账号继续保留，注册入口不会创建管理员。

### 2. 启动后端

```powershell
# AI 助手（封越珩）需要：密钥和模型名只从环境变量读取，不写进配置文件和源码
$env:OPENAI_API_KEY = "你的尚云平台密钥"
$env:OPENAI_MODEL   = "你有权使用的模型标识"
cd backend
mvn spring-boot:run
```

> 未设置这两个变量时后端照常启动（登录、预约等不受影响），AI 助手页面会提示缺少配置。

或先打包再运行：

```powershell
mvn -DskipTests package
java -jar target\smart-pool-backend-0.0.1-SNAPSHOT.jar
```

后端地址：<http://127.0.0.1:8088>

### 3. 启动前端

```powershell
cd frontend
npm install
npm run dev
```

浏览器打开：<http://127.0.0.1:5178>

## 已完成的公共框架

### 后端

- 包名：`com.lidekai.smartpool`
- 统一返回：`common/Result`、`common/PageResult`
- 统一异常：`exception/BusinessException`、`exception/GlobalExceptionHandler`
- 登录与角色：`AuthService`、`AuthController`
- 注册与登录规则：用户名 3-20 位字母、数字或下划线且以字母开头；密码 6-32 位并同时包含字母和数字；姓名/昵称 2-20 个字符；用户名重复返回 409
- Session 用户信息：`common/LoginUser`、`common/SessionKeys`
- 登录拦截和管理员校验：`security/AuthInterceptor`、`security/AdminOnly`
- MyBatis-Plus 分页配置：`config/MybatisPlusConfig`
- 跨域配置：`config/WebConfig`
- 公共常量：`common/Constants`
- 密码工具：`common/PasswordUtil`（PBKDF2，不存明文）
- 5 个实体：`SysUser`、`Pool`、`Booking`、`Staff`、`CleaningTask`
- 5 个 Mapper：`SysUserMapper`、`PoolMapper`、`BookingMapper`、`StaffMapper`、`CleaningTaskMapper`

登录与注册接口：

```text
POST /api/auth/login     请求体 { "username": "...", "password": "..." }
POST /api/auth/register  请求体 { "username": "...", "password": "...", "realName": "..." }
POST /api/auth/logout
GET  /api/auth/me
```

注册接口只创建 `USER` 角色，忽略前端传入的 `role`；用户名统一转换为小写，密码用 PBKDF2 加盐哈希保存，不返回密码字段。用户名重复时返回 409，数据库唯一索引同时兜底并发注册。

除 `/api/auth/login`、`/api/auth/register` 外，所有 `/api/**` 接口都需要登录。
管理员接口或类加上 `@AdminOnly`，普通用户访问会返回 403。

业务代码中请从 Session 获取当前用户，不要相信前端传入的 `userId`、`role`。

泳池和预约接口：

```text
GET  /api/pools
GET  /api/pools/availability?date=yyyy-MM-dd&slot=AFTERNOON
GET  /api/pools/{id}/availability?date=yyyy-MM-dd&slot=AFTERNOON
GET  /api/bookings/my
GET  /api/bookings                      管理员查看全部预约
POST /api/bookings                      请求体 { poolId, date, slot }
PUT  /api/bookings/{id}/cancel
```

预约规则：一次预约占 1 个名额；同一用户在同一个泳池、同一天、同一时段只能有一条有效预约；不能预约过去日期或已经开始的本时段；名额已满时拒绝。预约写入在后端事务中完成，并锁定泳池行进行容量校验；取消后名额立即释放。普通用户只能查看和取消自己的预约，管理员可以查看全部预约。

教练/救生员接口（列表与增删改仅管理员；在岗查询供 AI 复用，只返回简要信息）：

```text
GET    /api/staff?keyword=&staffType=&onDuty=&poolId=&page=&size=
GET    /api/staff/on-duty?poolId=
POST   /api/staff
PUT    /api/staff/{id}
DELETE /api/staff/{id}
```

证书状态分为有效、30 天内到期、已过期和无证书。详细说明见 [教练/救生员模块说明](docs/staff-module.md)，演示数据见 `database/staff-data.sql`。

保洁任务与泳池灯源接口（全部仅管理员，统一返回 `Result`）：

```text
GET    /api/cleaning-tasks?poolId=&status=&page=&size=
GET    /api/cleaning-tasks/pending?poolId=
POST   /api/cleaning-tasks
PUT    /api/cleaning-tasks/{id}
PUT    /api/cleaning-tasks/{id}/complete
DELETE /api/cleaning-tasks/{id}
PUT    /api/pools/{id}/light            请求体 { "lightOn": true/false }
```

保洁状态只有 `PENDING`（待处理）和 `DONE`（已完成）；标记完成会记录完成时间，灯源状态保存在 `pool.light_on`，不连接真实设备。详细说明见 [后勤管理模块说明](docs/logistics-module.md)，演示数据见 `database/logistics-data.sql`。

AI 助手接口（都需要登录，用户身份从 Session 获取）：

```text
POST /api/chat/stream   {"text":"明天下午 2 号池还有位置吗？"}   SSE 流式回答
POST /api/chat/clear    清空本次会话上下文
POST /api/chat/confirm  {"confirmId":"..."}  用户确认后由后端重新校验并执行预约/取消（本模块新增）
GET  /api/chat/history  当前会话最近三轮问答（刷新页面恢复显示用）
```

SSE 事件：`delta`（文字片段）、`tool`（工具调用）、`confirm`（待确认操作卡片）、`done`（完成）、`fault`（失败原因）。
AI 助手可正常聊天，并通过工具查询余量、我的预约、在岗人员、待处理保洁任务；预约、取消必须先出现确认卡片，
用户点击确认后后端重新校验权限、容量、重复预约再调用 `BookingService` 执行。模型密钥只从后端环境变量
`OPENAI_API_KEY`、`OPENAI_MODEL` 读取，未配置时应用照常启动，AI 接口返回缺少配置的提示。
详细说明、系统提示词、测试用例和验证记录见 [AI 助手模块说明](docs/ai-module.md)。

### 前端

- 登录/注册页：`src/views/LoginView.vue`（同一入口切换“登录 / 立即注册”，注册成功后回到登录并预填用户名）
- 主布局：`src/layouts/MainLayout.vue`
- 路由守卫：`src/router/index.js`
- 用户状态：`src/stores/user.js`
- Axios 封装：`src/api/http.js`、`src/api/auth.js`
- 已实现页面：
  - `AdminHomeView.vue` 管理首页
  - `BookingView.vue` 泳池预约、余量查询、我的预约和管理员全部预约
  - `StaffView.vue` 教练/救生员登记、筛选、分页、证书状态和增删改
  - `LogisticsView.vue` 后勤管理：保洁任务筛选分页、增删改、标记完成，5 个泳池灯源开关
  - `LoginView.vue` 登录与注册
  - `AssistantView.vue` AI 助手（封越珩）：流式对话、工具调用记录、确认卡片、停止生成、清空上下文、历史恢复
- 路由：
  - `/login` 登录 / 注册
  - `/admin` 管理首页（管理员）
  - `/booking` 泳池预约
  - `/staff` 教练/救生员（管理员）
  - `/logistics` 后勤管理（管理员）
  - `/assistant` AI 助手

管理员登录后默认进入 `/admin`，侧边栏显示“管理首页、泳池预约、教练/救生员、后勤管理、AI 助手”，顶部显示“管理端”；普通用户登录后默认进入 `/booking`，侧边栏只显示“泳池预约、AI 助手”，顶部显示“用户端”。普通用户不能进入 `/admin`、`/staff`、`/logistics`，路由守卫会自动跳回用户首页；后端也必须加 `@AdminOnly`，不能只靠前端隐藏菜单。

## 数据库表

- `sys_user`：登录账号、密码哈希、姓名、角色
- `pool`：5 个泳池、容量、灯源状态
- `booking`：预约记录
- `staff`：教练/救生员登记
- `cleaning_task`：保洁任务

固定时段：`MORNING`、`AFTERNOON`、`EVENING`。
预约状态：`BOOKED`、`CANCELLED`。
人员类型：`COACH`、`LIFEGUARD`。
保洁状态：`PENDING`、`DONE`。

## 各模块完成情况

| 负责人 | 模块 | 当前状态 |
|---|---|---|
| 李德凯 | 登录与注册 | 已完成：统一登录、自助注册、密码校验与 PBKDF2 哈希、角色守卫、Session 轮换与退出销毁 |
| 李德凯 | 泳池预约 | 已完成：泳池列表、余量、预约、我的预约、取消、管理员全部预约 |
| 封越珩 | AI 助手 | 已完成：普通聊天（SSE 事件流）、多轮对话、停止生成、清空上下文、工具调用（余量/我的预约/预约确认/取消确认/在岗/保洁）、确认卡片；见 [AI 助手模块说明](docs/ai-module.md) |
| 平卫贺 | 教练/救生员 | 已完成：Staff CRUD、证书到期判断、在岗查询、筛选分页；已合并 PR #4 |
| 张雪松 | 后勤 | 已完成：保洁任务 CRUD、筛选分页、标记完成、待处理查询、灯源切换和 `LogisticsView` |

各业务模块均已实现，后续以联调测试、演示数据和缺陷修复为主。业务写操作继续使用 `@AdminOnly` 保护，并沿用 `Result`、`BusinessException` 和统一异常处理。

## 测试与验收

2026-12-30 对当前主分支完成回归：后端 44 个自动化测试全部通过，前端构建通过；注册/登录与权限、泳池预约、教练/救生员、后勤管理、真实模型 AI 助手和页面操作均完成验证。注册测试覆盖非法输入、弱密码、重复用户名、并发唯一键兜底、小写用户名归一和仅创建普通用户。

详细测试记录、页面截图、已知问题和后续建议见 [测试与验收报告](docs/test-report.md)。

## 开发记录与 AI 提示词

开发过程中遇到的问题、解决过程，以及系统内 AI 助手提示词和开发期与编程 AI 对话的提示词示例，见 [开发过程、问题解决与 AI 提示词记录](docs/dev-record-ai-prompts.md)。

## 开发注意

- 代码继续放在仓库 `智慧游泳馆系统/` 目录中，不要混入 `archive/`。
- 不要提交真实 API 密钥、数据库生产密码、`.env`、`.idea/`、`node_modules/`、`target/`、`dist/`。
- 新功能从最新 `main` 创建分支，通过 Pull Request 合并。
- AI 模块的 `OPENAI_API_KEY` 只能从后端环境变量读取，不得写入源码或前端。
