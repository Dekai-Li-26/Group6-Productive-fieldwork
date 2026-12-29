# 教练/救生员登记模块说明

负责人：平卫贺（学号 2316030109）

## 模块职责

对教练和救生员（安全员）进行登记管理，包括新增、修改、删除、查询、筛选、分页，
以及证书有效期的到期判断，并为 AI 助手提供“查询在岗人员”接口。

## 数据表

`staff` 表（表结构已由组长在 `database/schema.sql` 中建立）：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键，自增 |
| name | VARCHAR(50) | 姓名 |
| staff_type | VARCHAR(16) | 类型：COACH（教练）/ LIFEGUARD（救生员） |
| phone | VARCHAR(30) | 联系电话（可空） |
| cert_no | VARCHAR(80) | 证书编号（可空） |
| cert_expiry | DATE | 证书有效期（可空） |
| pool_id | BIGINT | 负责泳池（可空，关联 pool.id） |
| on_duty | TINYINT | 是否在岗：0 不在岗、1 在岗 |

演示数据见 `database/staff-data.sql`（虚构姓名、虚构证书）。

## 接口

| 方法 | 路径 | 权限 | 说明 |
|---|---|---|---|
| GET | /api/staff?keyword=&staffType=&onDuty=&poolId=&page=&size= | 管理员 | 分页查询，支持按姓名模糊、类型、在岗状态、负责泳池筛选 |
| GET | /api/staff/on-duty?poolId= | 登录用户 | 查询在岗人员（简要信息，供 AI 复用，不含电话/证书） |
| POST | /api/staff | 管理员 | 新增 |
| PUT | /api/staff/{id} | 管理员 | 修改 |
| DELETE | /api/staff/{id} | 管理员 | 删除 |

- 列表返回 `PageResult<StaffView>`，字段含 `poolNo`、`poolName` 和 `certStatus`。
- `certStatus` 取值：
  - `VALID`：有效
  - `EXPIRING_SOON`：30 天内到期（提前 30 天提示）
  - `EXPIRED`：已过期
  - `NONE`：未填证书有效期

## 证书到期判断规则

以当天为基准：

1. `cert_expiry` 为空 → `NONE`。
2. `cert_expiry` 早于今天 → `EXPIRED`。
3. `cert_expiry` 在 [今天, 今天 + 30 天] 内 → `EXPIRING_SOON`。
4. 其余 → `VALID`。

## 权限说明

- 新增、修改、删除、列表查询均使用 `@AdminOnly` 保护，普通用户访问返回 403。
- “查询在岗人员”接口对登录用户开放，但只返回姓名、类型和负责泳池，
  不返回电话、证书编号等敏感信息，满足“AI 不泄露个人信息”的要求。
- 用户身份由后端 `AuthInterceptor` 从 Session 校验，前端不传入可信身份。

## 前端页面

`frontend/src/views/StaffView.vue`，管理员登录后从侧边栏“教练 / 救生员”进入：

- 筛选：姓名关键字、类型、在岗状态、负责泳池。
- 分页：使用 `el-pagination`。
- 新增/编辑：弹窗表单（姓名、类型、电话、证书编号、证书有效期、负责泳池、是否在岗）。
- 证书状态高亮：有效（绿）、即将到期（橙）、已过期（红）、无证书（灰）。
- 删除：删除前二次确认。

## 给 AI 模块的接口

封越珩的 AI 模块可调用 `GET /api/staff/on-duty?poolId=` 实现
`list_on_duty_staff(poolId)` 工具，返回示例：

```json
[
  { "id": 1, "name": "张教练", "staffType": "COACH", "poolId": 1, "poolNo": 1, "poolName": "标准池" }
]
```
