# 智慧游泳馆运营管理系统

生产实习第六组项目，组员：李德凯（组长）、封越珩、平卫贺、张雪松。

这个系统面向单个游泳馆的日常运营。普通用户可以注册、登录、查看余量、预约和取消，也可以用 AI 助手查询和办理；管理员可以查看全部预约，并管理教练/救生员、保洁任务和泳池灯源。现在先把单馆场景跑通，后面可以继续往多场馆、设备联动和运营数据看板的方向扩展。

## 目录

```text
智慧游泳馆系统/
├─ backend/       Spring Boot 后端
├─ frontend/      Vue 3 + Element Plus 前端
├─ database/      建表和演示数据脚本
├─ docs/          模块说明、测试报告和页面截图
└─ README.md
```

## 环境

- JDK 17，Maven 3.9
- Node.js 22+（现在用的是 Node 24）
- MySQL 8.4，端口 3307
- 后端端口 8088，前端端口 5178

## 启动

下面的命令都在 `智慧游泳馆系统` 目录下执行。

### 1. 启动数据库

先让本机的 MySQL 8.4 在 3307 端口跑起来。数据库已经存在时不用重新导入；换到新电脑或数据库被清掉时，再执行这三条命令：

```powershell
$mysql = "D:\MySQL-8.4.13\mysql-8.4.13-winx64\bin\mysql.exe"
Get-Content -LiteralPath database\schema.sql -Raw -Encoding UTF8 | & $mysql --default-character-set=utf8mb4 -h127.0.0.1 -P3307 -uroot -p123456
Get-Content -LiteralPath database\staff-data.sql -Raw -Encoding UTF8 | & $mysql --default-character-set=utf8mb4 -h127.0.0.1 -P3307 -uroot -p123456
Get-Content -LiteralPath database\logistics-data.sql -Raw -Encoding UTF8 | & $mysql --default-character-set=utf8mb4 -h127.0.0.1 -P3307 -uroot -p123456
```

数据库名是 `smart_pool`。连接默认用 `root / 123456`，也可以在启动后端时通过环境变量 `DB_USER` 和 `DB_PASSWORD` 改。你电脑上的 `mysql.exe` 不在这个路径的话，换成自己的。

### 2. 启动后端

AI 助手的密钥和模型名放在环境变量里，不写进代码：

```powershell
$env:OPENAI_API_KEY = "你的尚云平台密钥"
$env:OPENAI_MODEL = "你有权使用的模型标识"
cd backend
mvn spring-boot:run
```

没有设置这两个变量时，后端也能启动，只是 AI 助手会提示缺少配置。也可以先打包再运行：

```powershell
cd backend
mvn -DskipTests package
java -jar target\smart-pool-backend-0.0.1-SNAPSHOT.jar
```

### 3. 启动前端

```powershell
cd frontend
npm install
npm run dev
```

浏览器打开 <http://127.0.0.1:5178> 就能看到登录页。

## 演示账号

```text
管理员：admin / admin123
普通用户：user / user123
```

登录页可以切换“登录 / 立即注册”。注册后默认是普通用户，管理员账号来自 `database/schema.sql` 里的初始化数据。

## 主要功能

- **注册和登录**：普通用户可以自己注册，也可以用初始化账号登录。登录后顶部显示角色，菜单按管理员 / 普通用户显示。普通用户访问管理页面会被前端路由守卫跳回，后端管理接口还有 `@AdminOnly` 检查。
- **泳池预约**：5 个泳池，每天上午、下午、晚上三个时段。用户可以查余量、预约、取消自己的预约，管理员可以查看全部预约。同一用户在同一泳池、同一天、同一时段不能重复预约；创建预约时会在事务里锁定泳池行，再校验容量。
- **教练/救生员**：管理员可以筛选、分页、增删改人员；证书状态分为有效、30 天内到期、已过期和无证书。普通用户查在岗人员时只返回姓名、类型和负责泳池，不带电话和证书。
- **后勤**：保洁任务分为待处理和已完成，可以筛选、增删改、标记完成；完成时记录完成时间，改回待处理会清空。管理员还可以开关 5 个泳池的灯源。灯源状态只写数据库，不连接真实硬件。
- **AI 助手**：通过 Spring AI 的 ChatClient 调用工具，可以查余量、我的预约、在岗人员和待处理保洁任务，也可以发起预约或取消。预约和取消只先生成确认卡片，点击确认后才由后端重新校验并执行。
- **AI 页面的其他功能**：支持停止生成、清空上下文、刷新后恢复最近 3 轮对话，不同账号之间的会话互相隔离。

注册时用户名需要 3-20 位字母、数字或下划线且以字母开头，密码需要 6-32 位并包含字母和数字，用户名重复会返回 409。

## 主要接口

```text
POST /api/auth/login              { username, password }
POST /api/auth/register           { username, password, realName }
POST /api/auth/logout
GET  /api/auth/me

GET  /api/pools
GET  /api/pools/availability?date=yyyy-MM-dd&slot=AFTERNOON
GET  /api/bookings/my
GET  /api/bookings                仅管理员，查看全部
POST /api/bookings                { poolId, date, slot }
PUT  /api/bookings/{id}/cancel

GET    /api/staff?keyword=&staffType=&onDuty=&poolId=&page=&size=
GET    /api/staff/on-duty?poolId=
POST   /api/staff                 仅管理员
PUT    /api/staff/{id}            仅管理员
DELETE /api/staff/{id}            仅管理员

GET    /api/cleaning-tasks?poolId=&status=&page=&size=    仅管理员
GET    /api/cleaning-tasks/pending?poolId=                仅管理员
POST   /api/cleaning-tasks                                仅管理员
PUT    /api/cleaning-tasks/{id}                           仅管理员
PUT    /api/cleaning-tasks/{id}/complete                  仅管理员
DELETE /api/cleaning-tasks/{id}                           仅管理员
PUT    /api/pools/{id}/light      { lightOn: true/false } 仅管理员

POST /api/chat/stream             { text }，SSE 事件流
POST /api/chat/confirm            { confirmId }
POST /api/chat/clear
GET  /api/chat/history
```

除登录和注册外，`/api/**` 都需要登录，用户身份从 Session 读取。

## 数据库

用了 5 张表：`sys_user`、`pool`、`booking`、`staff`、`cleaning_task`。

- 预约时段：`MORNING`、`AFTERNOON`、`EVENING`
- 预约状态：`BOOKED`、`CANCELLED`
- 人员类型：`COACH`、`LIFEGUARD`
- 保洁状态：`PENDING`、`DONE`

## 测试

后端最后一次回归是 44 个自动化测试全部通过，前端生产构建也通过了：

```powershell
cd backend
mvn test
```

AI 测试里会模拟模型失败、模型不支持工具等情况，日志里出现一些异常堆栈是正常的，最后显示 `BUILD SUCCESS` 就行。前端构建用的是：

```powershell
cd frontend
npm run build
```

更完整的测试记录、截图和已知问题在 [测试与验收报告](docs/test-report.md)。

## 其他文档

- [AI 助手说明](docs/ai-module.md)
- [教练/救生员说明](docs/staff-module.md)
- [后勤管理说明](docs/logistics-module.md)
- [开发过程、问题与 AI 提示词记录](docs/dev-record-ai-prompts.md)

## 目前已知的问题

普通聊天虽然已经走了 SSE，但在工具模式下 Spring AI 会先把响应聚合再输出，所以网页上看起来还是整段出现，不是逐字显示。修复还在单独的分支里，没有合并到当前版本。这个不影响普通查询、工具调用和预约确认这些业务功能。
