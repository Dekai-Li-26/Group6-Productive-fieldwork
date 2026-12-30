# 后勤管理模块说明

负责人：张雪松（学号 2316030102）

## 模块职责

管理泳池保洁任务和五个泳池的灯源状态：

- 保洁任务新增、修改、删除、分页列表，以及按泳池、状态筛选。
- 将待处理任务标记为已完成，并记录完成时间。
- 展示 1—5 号泳池，并由管理员切换灯源状态。
- 灯源只修改 `pool.light_on` 状态，不连接任何真实硬件设备。
- 提供待处理保洁任务查询接口，供管理员页面或 AI 助手复用。

## 数据表

`cleaning_task` 表（表结构已由组长在 `database/schema.sql` 中建立）：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| pool_id | BIGINT | 所属泳池，关联 `pool.id` |
| area | VARCHAR(50) | 保洁区域，必填 |
| content | VARCHAR(255) | 保洁内容，必填 |
| status | VARCHAR(16) | `PENDING` 待处理 / `DONE` 已完成 |
| created_at | DATETIME | 创建时间 |
| completed_at | DATETIME | 完成时间，待处理时为空 |

泳池灯源状态保存在 `pool.light_on`：`0` 关闭、`1` 开启。

演示数据见 `database/logistics-data.sql`，包含 6 条不同泳池、不同状态的保洁任务，并把 1、2、4 号池设为开灯，3、5 号池设为关灯。

## 接口

以下接口全部使用 `@AdminOnly` 保护，普通用户访问返回 403；响应统一使用 `Result` 包装。

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | `/api/cleaning-tasks?poolId=&status=&page=&size=` | 管理员 | 分页查询，支持按泳池、状态筛选 |
| GET | `/api/cleaning-tasks/pending?poolId=` | 管理员 | 查询待处理任务，供 AI/概览复用 |
| POST | `/api/cleaning-tasks` | 管理员 | 新增任务 |
| PUT | `/api/cleaning-tasks/{id}` | 管理员 | 修改任务 |
| PUT | `/api/cleaning-tasks/{id}/complete` | 管理员 | 标记完成，写入 `completed_at` |
| DELETE | `/api/cleaning-tasks/{id}` | 管理员 | 删除任务 |
| PUT | `/api/pools/{id}/light` | 管理员 | 切换灯源，请求体 `{ "lightOn": true }` 或 `{ "lightOn": false }` |

新增/修改任务请求体：

```json
{
  "poolId": 1,
  "area": "更衣室",
  "content": "地面清洁与消毒",
  "status": "PENDING"
}
```

规则：

1. 泳池必须存在。
2. 保洁区域不能为空且不超过 50 个字符；保洁内容不能为空且不超过 255 个字符。
3. 状态只允许 `PENDING`、`DONE`。新增不传状态时默认 `PENDING`；修改不传状态时保留原状态。
4. 状态变为 `DONE` 时自动写入完成时间；改回 `PENDING` 时清空完成时间。
5. 重复调用“标记完成”保持幂等，不重复修改完成时间。
6. 列表默认每页 10 条，`size` 允许 1—100；待处理任务优先显示。

## 前端页面

文件：`frontend/src/views/LogisticsView.vue`，接口封装：`frontend/src/api/logistics.js`、`frontend/src/api/pool.js`。

管理员从管理首页或侧边栏“后勤管理”进入：

- 顶部展示 5 个泳池灯源卡片、当前开启数量和刷新按钮。
- 每个灯源开关直接调用后端保存状态，刷新页面后仍保持。
- 保洁任务支持泳池、状态筛选和分页。
- 支持新增、编辑、标记完成、删除；删除和完成前均有确认提示。

普通用户侧边栏不显示“后勤管理”，路由守卫也会阻止访问；后端同时通过 `@AdminOnly` 再次校验权限。

## 测试

- `CleaningTaskServiceTest`：默认状态、字段清理、非法状态/空内容校验、标记完成时间、幂等完成、404、待处理列表和分页参数。
- `PoolServiceTest`：灯源开启、状态未变化时不重复更新、空参数 400、泳池不存在 404。
