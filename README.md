# 生产实习第六组：课堂工作台

Day07 前后端联调与大模型应用课堂项目。

## 项目结构

```text
frontend/       Vue 3 + Vite + Element Plus 前端
backend/        Spring Boot + MyBatis-Plus 后端
sql/            数据库建表脚本
apifox/         Apifox 导出的接口测试文件
文档/           需求文档、技术文档
git-log.txt     Git 分支合并日志
```

## 功能

- 待办事项管理：增删改查、完成/取消完成、按完成状态筛选、完成数量统计。
- 图书管理：增删改查、按名称/作者/状态/出版日期范围/创建时间范围查询、分页、状态统计。
- 课程问答助手：尚云模型流式对话、多轮追问、最近三轮历史、停止生成、清空上下文、切换模型。

## 运行环境

- 后端：JDK 17、Maven 3.9、Spring Boot 4.2.1、MyBatis-Plus 3.5.19
- 前端：Node.js 22+、npm、Vue 3、Vite 6、Element Plus 2.11.5
- 数据库：MySQL 8.4，端口 3307，数据库 `book_lab`

## 启动步骤

1. 启动 MySQL 8.4，执行 `sql/schema.sql` 初始化数据库和 `book` 表。
2. 启动后端（端口 8087）：

```powershell
cd backend
mvn spring-boot:run
```

或在 IDEA 中运行 `com.lidekai.day07backend.Day07BackendApplication`。

3. 启动前端（端口 5177）：

```powershell
cd frontend
npm install
npm run dev
```

4. 浏览器访问 `http://127.0.0.1:5177`。

## 问答助手环境变量

密钥不要写入源码或提交到仓库。在后端运行配置的环境变量中设置：

```text
OPENAI_API_KEY=自己的尚云 API 密钥
OPENAI_MODEL=glm-5.3-flash
```

未配置时，问答页面会显示缺少配置的原因，不会编造回答。

## 注意

不要提交以下内容：

```text
frontend/node_modules/
frontend/dist/
backend/target/
.idea/
.env
真实 API 密钥
```
