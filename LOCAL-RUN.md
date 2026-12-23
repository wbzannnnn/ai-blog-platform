# Windows PowerShell 本地启动

准备 JDK 17、Node.js 22 和 MySQL 8。先按 [数据库说明](README.md#1-数据库) 在 MySQL 中创建空库，或按说明升级旧库。以下命令从仓库根目录运行。

## 启动后端

根据实际数据库修改地址和用户名。密码在终端中输入，JWT 密钥由 Node.js 随机生成。切换密钥后请重新登录。

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/db_ai_blog'
$env:DB_USERNAME = 'root'
$password = Read-Host 'MySQL password' -AsSecureString
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', $password).Password
$env:JWT_SECRET = node -e "process.stdout.write(require('node:crypto').randomBytes(48).toString('hex'))"
$env:DASHSCOPE_API_KEY = 'offline'
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

初次使用 Maven Wrapper 会下载 Maven 和项目依赖。若已配置 Maven 3.9，也可在 `backend` 运行 `mvn.cmd spring-boot:run`。后端默认监听 8080 端口。

## 启动前端

另开一个 PowerShell 窗口，在仓库根目录执行以下命令。

```powershell
Set-Location .\frontend
npm.cmd ci
npm.cmd run dev
```

打开 [本地博客](http://localhost:5173)，注册后即可创建草稿。首次管理员的设置见 [README](README.md#1-数据库)。

## 可选配置

已有本地配置的用户可以从仓库根目录运行 `powershell -NoProfile -File .\start-local.ps1`。脚本会启用 Spring 的 `local` 配置，并尝试加载 `backend/src/main/resources/application-local.yml`。该文件不会随 Git 或 JAR 分发，环境变量会覆盖同名配置。部署时使用默认配置和环境变量。头像位于 `backend/uploads`，迁移数据库时请单独备份。

离线模式保留手动创作和审核。需要在线生成时，把 `DASHSCOPE_API_KEY` 设为有效的 DashScope 密钥，再启动后端。

如需单独测试 `deepseek-flash`，请在当前终端设置 `DEEPSEEK_API_KEY`，按 [README 中的 DeepSeek 接口测试](README.md#deepseek-接口测试) 运行 PowerShell 或 curl 示例。无需启动博客或 MySQL。
