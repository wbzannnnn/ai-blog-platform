# Railway 全栈部署步骤

GitHub 仅保存源码；Railway 负责运行 MySQL、Spring Boot 后端和 Vue 前端。

## 一、推送到 GitHub

把本仓库推送到一个新的 GitHub 仓库，例如 `ai-blog-platform`。

## 二、创建 Railway 项目

1. 登录 Railway 并选择 **New Project**。
2. 添加 **MySQL** 服务。
3. 再添加两个 **Deploy from GitHub repo** 服务，均选择本仓库。

## 三、后端服务

- Root Directory：`/backend`
- Builder：自动识别 Dockerfile
- Variables：

```text
DB_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
DB_USERNAME=${{MySQL.MYSQLUSER}}
DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
DASHSCOPE_API_KEY=offline
JWT_SECRET=至少 32 字节的随机字符串
CORS_ALLOWED_ORIGINS=https://你的前端域名
```

如需测试 `deepseek-flash`，在本地终端使用 `DEEPSEEK_API_KEY` 运行 [DeepSeek 接口测试](README.md#deepseek-接口测试)。不要将 DeepSeek 密钥填入 `DASHSCOPE_API_KEY` 或前端构建变量。博客后端启用在线生成时，需将 `offline` 换为有效的 DashScope 密钥。

部署后在 **Settings → Networking** 生成后端公网域名。

新库由后端首次启动时创建表。旧库先备份并执行 `database/upgrade-post-review.sql`，保留历史数据。首次管理员需由数据库维护者将已注册账号设为 ADMIN，具体见 README。

## 四、前端服务

- Root Directory：`/frontend`
- Builder：自动识别 Dockerfile
- Variables：

```text
BACKEND_URL=https://你的后端域名
```

`BACKEND_URL` 必须包含协议且末尾不带斜杠或 /api。容器启动时 Nginx 会填充地址，代理 /api 和 /uploads。

部署后在 **Settings → Networking** 生成前端公网域名。

最后回到后端，把 `CORS_ALLOWED_ORIGINS` 设置为该前端域名并重新部署。

## 五、验证

1. 打开前端公网域名。
2. 注册一个新用户并登录。
3. 保存草稿，提交审核，管理员通过后验证评论和点赞。
4. 配置有效 DashScope Key 后验证 AI 生成和智能检索。

## 文件上传注意事项

Railway 容器文件系统不适合长期保存用户上传内容。演示可直接使用；长期运行建议为头像和附件接入对象存储（OSS、S3 或 R2）。
