# AI Blog Platform

一个前后端分离的 AI 内容创作与博客分析平台。

## 技术栈

- 前端：Vue 3、TypeScript、Vite、Element Plus、Pinia
- 后端：Java 17、Spring Boot、Spring Security、JWT、MyBatis-Plus
- AI：Spring AI Alibaba、DashScope
- 数据库：MySQL 8

## 功能

- 用户注册登录、JWT 鉴权和角色权限控制
- 文章发布、审核、评论、点赞和标签管理
- AI 文章生成、摘要、标签和内容审核
- 智能文章检索与多轮对话
- 标签热度、趋势、热门文章和互动率分析
- 用户端与管理端页面

## 本地运行

准备 JDK 17、Node.js 22 和 MySQL 8。下列命令适用于 Bash，Windows PowerShell 用户可参考 [本地启动指南](LOCAL-RUN.md)。

### 1. 数据库

新环境用 MySQL 8 创建空库，默认配置会在首次启动时执行 `backend/src/main/resources/schema-init.sql`。关闭自动初始化时可手工导入同内容的 `database/schema.sql`，不再删表或预置用户。

```sql
CREATE DATABASE IF NOT EXISTS db_ai_blog CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

**已有数据库** 先备份并查看 `SHOW COLUMNS FROM t_posts LIKE 'status'`。如果枚举中缺少 `PENDING_REVIEW`，先在目标库执行 [升级脚本](database/upgrade-post-review.sql)。旧草稿仍是草稿，由作者明确提交后才进入队列。升级后旧版令牌需要重新登录。

首次管理员由数据库维护者指定。先通过界面注册自己的账号，确认账号 ID 和用户名后，在对应数据库执行以下语句并重新登录。示例中的编号和用户名须换成实际值。

```sql
UPDATE t_users SET role = 'ADMIN' WHERE id = 123 AND username = 'your_admin_account';
```

### 2. 后端

在启动后端的终端设置环境变量。可用选项见 [配置示例](backend/.env.example)。示例在当前会话生成随机的 JWT 签名密钥，重置密钥后需重新登录。部署时请妥善保存至少 32 字节的随机密钥。

```bash
export DB_URL=jdbc:mysql://localhost:3306/db_ai_blog
export DB_USERNAME=root
read -rsp "MySQL password: " DB_PASSWORD && echo
export DB_PASSWORD
export DASHSCOPE_API_KEY=offline  # 启用在线生成时改用有效的 DashScope 密钥
export JWT_SECRET="$(node -e "process.stdout.write(require('node:crypto').randomBytes(48).toString('hex'))")"
```

启动：

```bash
cd backend
sh ./mvnw spring-boot:run
```

### 3. 前端

```bash
cd frontend
npm ci
npm run dev
```

打开 `http://localhost:5173`。开发环境默认通过 Vite 代理访问 `http://localhost:8080`。

## DeepSeek 接口测试

使用 `deepseek-flash` 直接调用 `https://api.deepseek.com/chat/completions`。以下示例开启高强度思考，等待完整回复后一次性返回。运行前请在当前终端设置环境变量 `DEEPSEEK_API_KEY`，不要把真实密钥写入仓库。

这条请求独立于博客后端，可单独运行。当前 Spring Boot 服务仍使用 DashScope，设置 `DEEPSEEK_API_KEY` 不会切换博客的模型服务。

### Bash / Git Bash

```bash
curl --silent --show-error --fail-with-body --max-time 60 \
  https://api.deepseek.com/chat/completions \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer ${DEEPSEEK_API_KEY:?请先设置 DEEPSEEK_API_KEY}" \
  -d '{
    "model": "deepseek-flash",
    "messages": [
      {"role": "system", "content": "You are a helpful assistant."},
      {"role": "user", "content": "Hello!"}
    ],
    "thinking": {"type": "enabled"},
    "reasoning_effort": "high",
    "stream": false
  }' \
  -w '\nHTTP %{http_code} · 总耗时 %{time_total} 秒\n'
```

### Windows PowerShell

```powershell
if ([string]::IsNullOrWhiteSpace($env:DEEPSEEK_API_KEY)) {
    throw '请先设置 DEEPSEEK_API_KEY'
}

$body = @{
    model = 'deepseek-flash'
    messages = @(
        @{ role = 'system'; content = 'You are a helpful assistant.' }
        @{ role = 'user'; content = 'Hello!' }
    )
    thinking = @{ type = 'enabled' }
    reasoning_effort = 'high'
    stream = $false
} | ConvertTo-Json -Depth 5

$timer = [Diagnostics.Stopwatch]::StartNew()
$reply = Invoke-RestMethod -Method Post -Uri 'https://api.deepseek.com/chat/completions' `
    -Headers @{ Authorization = "Bearer $env:DEEPSEEK_API_KEY" } `
    -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) `
    -TimeoutSec 60 -ErrorAction Stop
$timer.Stop()
$reply.choices[0].message.content
"总耗时 {0:N3} 秒" -f $timer.Elapsed.TotalSeconds
```

成功时可在 `choices[0].message.content` 看到回答。非流式请求的总耗时包含网络往返、推理和生成，不能用来衡量首字延迟。

## 文章流转与验收

- 作者通过「写文章」保存草稿，或提交有正文的稿件。可以从账户菜单的「我的文章」继续编辑、查看进度与退回原因。
- 管理员从「待审核」进入详情，查看预审意见，确认发布或填写退回原因。模型异常时仍可人工审核。原有 PUBLISHED 写入请求也会转为待审。
- 保存已发布文章会让它暂时下线，重新审核后公开。编辑需带 updatedAt，审核请求需携带同一版本的 version 参数。版本冲突返回 409，请保留修改并重新加载。
- 对话要求登录，服务端按用户与会话隔离。未提供模型密钥时站内检索使用本地摘要，生成与改写功能不可用。管理助手只读查询。
- 查询列表从第 0 页开始，每页 1 至 100 条。检索概览每次返回 10 篇。主题检索最多使用 32 个词项，返回前 8 篇依据，主题计数统计全部符合相关性条件的候选。
- 头像支持 PNG、JPEG，最大 2 MB，单边不超过 2048 像素。新头像重新编码为 PNG。

在 backend 中运行 `mvn test`，在 frontend 中运行 `npm ci` 和 `npm run build`。在仓库根目录运行 `python scripts/verify_workflow.py` 可做真实接口验收。需要 Python 3.10+、JDK 17、MySQL 8 的 mysqld/mysql/mysqladmin 在 PATH 中，并先执行 `mvn package`。脚本仅使用新建的临时数据库和随机本地端口，结束后清理。测试过程中禁止启用真实模型。

## Railway 部署

本仓库按 Monorepo 方式部署三个服务：

1. MySQL：在 Railway 项目中添加 MySQL 服务。
2. 后端：Root Directory 设为 `/backend`，配置数据库、AI 和 JWT 环境变量。
3. 前端：Root Directory 设为 `/frontend`，配置 `BACKEND_URL` 为后端 Railway 公网域名。

详细步骤见 [DEPLOY.md](DEPLOY.md)。

## 安全说明

- 数据库密码、DeepSeek 和 DashScope 密钥及 JWT Secret 均应保存在仓库外。
- 请只通过部署平台环境变量注入密钥。
- 如果密钥曾经写入或上传到公开位置，请立即轮换。
