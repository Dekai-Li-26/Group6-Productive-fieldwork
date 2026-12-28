# Git 协作练习：校园技术分享会

本目录用于完成小组 Git 协作练习。最终页面应同时显示：

- 主题：Vue 组件实践
- 地点：实验楼 301
- 分享人：生产实习第六组全体成员
- 主办：生产实习第六组

老师要求提交合并记录，并且至少有两个分支。因此每个人都要创建自己的分支，完成后通过 Pull Request 合并到 `main`，不要直接修改 `main`。

## 任务分工

| 成员 | 分支名 | 只修改这一行 | 提交说明 | 状态 |
| --- | --- | --- | --- | --- |
| 李德凯 | `feature/leader-host` | `主办　待定` → `主办　生产实习第六组` | 填写活动主办方 | 已合并 |
| WeihePing-09 | `feature/topic` | `主题　待定` → `主题　Vue 组件实践` | 填写活动主题 | 待完成 |
| luz-ern | `feature/room` | `地点　待定` → `地点　实验楼 301` | 填写活动地点 | 待完成 |
| XuesongZhang11 | `feature/speaker` | `分享人　待定` → `分享人　生产实习第六组全体成员` | 填写分享人 | 待完成 |

只修改 `git-practice/index.html` 中分配给你的那一行，其他内容不要动。

操作前先确保自己的分支是从最新 `main` 创建的。组长已经合并了 `feature/leader-host` 和 `docs/collaboration-guide` 两个分支，以最新 `main` 为准。

## 方式一：GitHub 网页（不需要本地安装 Git）

1. 用接受邀请的 GitHub 账号打开仓库。
2. 进入 `git-practice/index.html`，点击右上角的铅笔图标。
3. 只把分配给你的“待定”改成对应内容，其他内容不动。
4. 点击 `Commit changes...`。
5. 选择 `Create a new branch for this commit and start a pull request`。
6. 分支名填写表格中自己的分支名，例如 `feature/topic`。
7. 提交说明填写表格中的提交说明，点击 `Propose changes`。
8. 在新页面点击 `Create pull request`，然后告诉组长，等待组长合并。

## 方式二：GitHub Desktop

1. 打开 GitHub Desktop，选择 `File → Clone repository...`，选择本组仓库并克隆到本地；如果已经克隆过，直接打开本地仓库。
2. 切换到 `main`，点击 `Fetch origin` 和 `Pull origin`，确保是最新代码。
3. 点击 `Current branch → New branch`，输入表格中自己的分支名。
4. 用记事本或编辑器打开 `git-practice/index.html`，只修改自己那一行并保存。
5. 回到 GitHub Desktop，Summary 填写表格中的提交说明，点击 `Commit to 自己的分支名`。
6. 点击 `Publish branch`。
7. 点击 `Create Pull Request`，确认 base 是 `main`，创建 PR 后通知组长。

## 方式三：Git 命令行

先克隆仓库（已经克隆过就跳过这一步）：

```bash
git clone https://github.com/Dekai-Li-26/Group6-Productive-fieldwork.git
cd Group6-Productive-fieldwork
```

拉取最新代码并创建自己的分支：

```bash
git switch main
git pull origin main
git switch -c 自己的分支名
```

用编辑器打开 `git-practice/index.html`，只改自己的那一行并保存。然后提交并推送：

```bash
git diff
git add git-practice/index.html
git commit -m "表格中的提交说明"
git push -u origin 自己的分支名
```

推送后打开 GitHub 仓库页面，点击 `Compare & pull request` 或 `Pull requests → New pull request`，确认 base 是 `main`、compare 是自己的分支，然后创建 PR 并通知组长。

提交前请确认 Git 身份和自己的 GitHub 账号一致：

```bash
git config user.name "自己的 GitHub 名称"
git config user.email "绑定自己 GitHub 账号的邮箱"
```

## 注意事项

- 每人只在自己的分支上提交，不要直接修改或推送到 `main`。
- 只改自己负责的那一行，避免产生不必要的冲突。
- 创建 PR 后不要自己合并，由组长合并。
- 组长合并时选择 `Create a merge commit`，不要选择 `Squash and merge` 或 `Rebase and merge`。
- 合并后保留各个分支，不要点击 `Delete branch`。老师需要检查多个分支和合并记录。
- 如果遇到冲突，在群里说明，由组长处理，不要使用强制推送。
