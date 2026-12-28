# Group6-Productive-fieldwork

生产实习第六组 · 生产实习大作业

## 项目目录

| 目录 | 用途 |
| --- | --- |
| `frontend/` | 前端工程（Vue 3 + Vite + Element Plus） |
| `backend/` | 后端工程（Spring Boot + MyBatis-Plus） |
| `docs/` | 需求文档、技术文档、设计及接口文档 |
| `database/` | 数据库建表脚本和初始化数据 |
| `tests/` | 功能测试、接口测试（可放 Apifox 导出文件） |
| `scripts/` | 本地启动、环境初始化、部署等脚本 |
| `git-practice/` | Git 分支协作练习（校园技术分享会页面） |

目前各目录使用 `.gitkeep` 占位。开始开发后，可以直接删除对应的 `.gitkeep`，再放入真实文件。

## 协作约定

- `main` 为主分支，保持可运行状态。
- 功能开发先创建独立分支，例如 `feature/todo`。
- 完成功能后提交到自己的分支，并通过 Pull Request 合并到 `main`。
- 提交前先同步最新代码，避免覆盖他人的修改。
- 数据库账号、API 密钥等敏感信息不要写进源码。

## 不要提交的内容

`node_modules/`、`dist/`、`target/`、`.idea/`、`.vscode/`、`.env`、真实 API 密钥、日志和文档临时文件已在 `.gitignore` 中忽略。
