# g-ai-agent · AI 应用中心

基于 Spring Boot 3.5.4 + Spring AI（阿里云百炼 DashScope）+ Redis 的 AI 应用集合，前端为 Vue 3 + Vite。

包含两个应用：

| 应用 | 页面 | 说明 |
| --- | --- | --- |
| AI 健康大师 | `/health-app` | 营养膳食领域的 RAG 知识库问答（SSE 流式返回，带多轮记忆） |
| AI 超级智能体 | `/manus-agent` | ReAct 智能体，可调用工具：联网搜索、图片搜索、网页抓取、文件读写、PDF 生成、终端命令 |

---

## 一、环境要求

| 组件 | 版本要求 | 说明 |
| --- | --- | --- |
| JDK | **21 及以上**（21 / 24 实测可用） | `pom.xml` 中 `java.version = 21` |
| Maven | 3.9.x | 也可用自带的 `mvnw` / `mvnw.cmd` |
| Node.js | **18 及以上**（建议 20 / 22） | 前端构建 + MCP 的 npx 命令 |
| Redis | 5.0 及以上 | 本地默认 `127.0.0.1:6379`，无密码 |
| 操作系统 | Windows / macOS / Linux | 见文末「跨平台注意」 |

---

## 二、API Key 说明（已内置，开箱可跑）

包内 `src/main/resources/application-local.yml` 已把 Key 写成 `${DASHSCOPE_API_KEY:sk-xxx}` 这种**带默认值**的形式：

**不配任何环境变量，直接启动就能用。** 下面这张表只是让你知道用的是哪些 Key、失效了该改哪里。

| Key | 用途 | 位置 | 状态 |
| --- | --- | --- | --- |
| `DASHSCOPE_API_KEY` | 通义千问对话 + Embedding（RAG 启动必调） | `application-local.yml` 第 6 行 | 已内置默认值 |
| `SEARCH_API_KEY` | 联网搜索（searchapi.io） | `application-local.yml` 第 14 行 | 已内置默认值 |
| Pexels Key | 图片搜索 | `application-local.yml` 第 23 行（明文） | 已内置 |
| `AMAP_MAPS_API_KEY` | 高德地图 MCP | `mcp-servers.json`（明文） | 已内置 |

> Key 失效、额度用完或想换成自己的：把配置文件里**冒号后面那段**替换掉即可，**不用**去配环境变量。
>
> 注意：如果本机恰好存在同名的旧环境变量，它的优先级高于文件里的默认值，会覆盖掉新 Key。排查时先 `echo $DASHSCOPE_API_KEY` 看一眼，有就用 `setx DASHSCOPE_API_KEY ""` 之类的命令清掉。

### 2. 其余可选变量

| 变量名 | 用途 | 默认/说明 |
| --- | --- | --- |
| `HTTPS_PROXY` / `https_proxy` | 联网工具（搜索、图片、网页抓取）走代理 | 形如 `http://127.0.0.1:7890`，访问境外接口超时时再配 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接 | **仅 `prod` 环境需要**；本地固定 127.0.0.1:6379 |

### 3. 用环境变量覆盖（可选，一般用不到）

想让某台机器用另一套 Key，又不改文件，就设同名环境变量（优先级高于文件默认值）：

**Windows（推荐用户变量，配完必须重开终端 / 重启 IDEA）**

```powershell
setx DASHSCOPE_API_KEY "sk-你的key"
setx SEARCH_API_KEY "你的searchapi key"
```

或：`Win + R` → `sysdm.cpl` → 高级 → 环境变量 → 用户变量 → 新建。

macOS / Linux：

```bash
echo 'export DASHSCOPE_API_KEY="sk-你的key"' >> ~/.zshrc
echo 'export SEARCH_API_KEY="你的searchapi key"' >> ~/.zshrc
source ~/.zshrc
```

验证是否生效（Windows 可用 `echo %DASHSCOPE_API_KEY%`）：

```bash
echo $DASHSCOPE_API_KEY
echo $SEARCH_API_KEY
```

> 常见坑：IDEA 里启动时读不到刚配的环境变量 —— 必须**完全退出并重启 IDEA**（环境变量是进程启动时继承的）。

---

## 三、启动步骤

### 步骤 0：解压

解压后进入项目根目录（本 README 所在目录，以下称「项目根」）。

### 步骤 1：启动 Redis

任选一种：

```bash
# 本机已安装 Redis
redis-server

# 或者 Docker
docker run -d --name redis -p 6379:6379 redis:7
```

确认可用：

```bash
redis-cli ping     # 期望输出 PONG
```

> Redis 不是硬依赖：Redis 不可用时应用仍能启动、也能对话，但**多轮对话记忆会丢失**，日志里会出现 `Redis 不可用，对话记忆未保存`。

### 步骤 2：初始化权限（首次必做）

健康大师接口会校验 Redis 里的权限记录，默认前端 `userId = test01`，没有这条记录会提示「暂无权限使用此功能」。

```bash
redis-cli
HSET permission:user:test01 status normal quota -1
# quota = -1 表示不限次数；status 为 banned 表示封禁
```

清空记录即可关闭该用户权限：`DEL permission:user:test01`

### 步骤 3：启动后端

**必须在项目根目录执行**（`tmp` 目录基于 `user.dir` 生成，换目录会导致上传/下载路径异常）。

```bash
# 方式一：直接跑
mvn spring-boot:run

# 方式二：先打包再运行
mvn -DskipTests clean package
java -jar target/g-ai-agent-0.0.1-SNAPSHOT.jar
```

启动成功标志：

```
Tomcat started on port 8123 (http) with context path '/api'
Started GAiAgentApplication in 9.5 seconds
```

- 后端地址：`http://localhost:8123/api`
- 接口文档（Knife4j）：`http://localhost:8123/api/doc.html`
- 接口文档（Swagger）：`http://localhost:8123/api/swagger-ui.html`

> 启动时会做两件事，如果卡住或报错请先看第四节：
> 1. 调 DashScope Embedding 接口把 `src/main/resources/document/*.md` 灌进内存向量库（约 5~15 秒，需要 `DASHSCOPE_API_KEY` 有效）；
> 2. 通过 stdio 拉起两个 MCP 子进程（高德地图 + 图片搜索）。

### 步骤 4：启动前端

```bash
cd g-ai-agent-frontend
npm install          # 首次或依赖变更后执行
npm run dev          # 开发模式，自动打开 http://localhost:5173
```

生产预览：

```bash
npm run build
npm run preview
```

前端已配置代理：`/api` → `http://localhost:8123`，所以**后端必须一起启动**，否则页面请求全部 404。

### 步骤 5：访问

浏览器打开 `http://localhost:5173`：
- 首页 `/`：应用中心
- `/health-app`：AI 健康大师（需要步骤 2 的权限记录）
- `/manus-agent`：AI 超级智能体（不需要 userId）

---

## 四、MCP 子服务说明

`src/main/resources/application-local.yml` 中 `spring.ai.mcp.client` 默认开启，会启动两个 stdio MCP 服务（配置见 `src/main/resources/mcp-servers.json`）：

| 服务 | 依赖 | 注意事项 |
| --- | --- | --- |
| `amap-maps` | Node.js + `npx`，首次运行会联网下载 `@amap/amap-maps-mcp-server` | 配置里写的是 `npx.cmd`（Windows 专用），**macOS/Linux 需改成 `npx`** |
| `cg-image-search-mcp-server` | 本机 `java` 命令 + 已构建的 jar | 包内已附带 `cg-image-search-mcp-server/target/cg-image-search-mcp-server-0.0.1-SNAPSHOT.jar`，无需重新构建 |

如果你想自己重新构建图片搜索 MCP：

```bash
cd cg-image-search-mcp-server
mvn -DskipTests clean package
```

**不想要 MCP 怎么办**：把 `application-local.yml` 里的 `spring.ai.mcp.client` 整段注释掉即可，`HealthApp.java` 中相关注入已注释，不会因缺 Bean 启动失败（智能体里对应的高德地图/图片搜索工具会不可用）。

---

## 五、目录结构

```
g-ai-agent/
├── pom.xml                          # 后端 Maven 配置
├── Dockerfile                       # 云端部署用（prod profile）
├── README.md
├── src/main/java/com/cg/gaiagent/
│   ├── app/HealthApp.java           # 健康大师：对话、RAG、权限校验
│   ├── controller/                  # /ai/... 与 /files/... 接口
│   ├── agent/                       # ReAct 智能体（CgManus / ToolCallAgent）
│   ├── tools/                       # 搜索、图片、抓取、文件、PDF、终端等工具
│   ├── chatmemory/                  # Redis / 文件两种对话记忆实现
│   ├── rag/                         # 向量库配置与文档加载
│   └── config/                      # 跨域、静态资源映射
├── src/main/resources/
│   ├── application.yml              # 端口 8123、context-path /api、默认 profile=local
│   ├── application-local.yml        # 本地配置（两个 Key 为环境变量占位符）
│   ├── application-prod.yml         # 生产配置（全部 ${} 占位符，用于云托管）
│   ├── mcp-servers.json             # MCP 子服务配置
│   ├── document/*.md                # 健康知识库（RAG 数据源）
│   └── fonts/                       # PDF 中文字体
├── cg-image-search-mcp-server/      # 图片搜索 MCP 子工程（已附构建好的 jar）
└── g-ai-agent-frontend/             # Vue 3 + Vite 前端
    ├── src/                         # 页面、组件、SSE 封装
    ├── dist/                        # 已构建产物（可选，npm run preview 用）
    └── vite.config.js               # 端口 5173，/api 代理到 8123
```

运行时会在项目根目录生成 `tmp/`（上传文件、下载图片、生成的 PDF 都在这里，已加入 `.gitignore`）。

---

## 六、常见问题

| 现象 | 原因与处理 |
| --- | --- |
| 启动报 `Could not resolve placeholder 'DASHSCOPE_API_KEY'` | 配置文件被改成了不带默认值的 `${DASHSCOPE_API_KEY}` 写法。改回 `${DASHSCOPE_API_KEY:你的key}` 即可 |
| 启动报 `401` / `InvalidApiKey` / `InvalidParameter: api-key` | Key 填错、已过期或账户未开通百炼服务 |
| 启动卡在向量库初始化，随后报 Embedding 超时 | `DASHSCOPE_API_KEY` 无效，或网络访问不了 `dashscope.aliyuncs.com`（需要代理） |
| 再启动一次报 `Port 8123 was already in use` | 上一个进程没退，`taskkill /PID xxx /F`（Windows）或 `lsof -i:8123` 后 kill |
| 前端页面能开但请求全 404 | 后端没启动，或没在 8123 端口 |
| 页面提示「抱歉，您暂无权限使用此功能」 | Redis 里没有 `permission:user:test01`，执行步骤 2 的 `HSET` |
| 多轮对话记不住上文，日志有 `Redis 不可用` | Redis 没起或端口不对 |
| 联网搜索 / 图片搜索报超时、连接失败 | 需要配置 `HTTPS_PROXY`；searchapi.io、pexels.com 在国内访问不稳定 |
| 页面字体加载很慢或排版跳动 | `index.html` 引用了 Google Fonts，被墙时降级；不影响功能 |
| 智能体执行终端命令失败 | `TerminalOperationTool` 在本机执行命令，Windows 下需注意命令语法（如 `dir` vs `ls`） |

---

## 七、跨平台注意（macOS / Linux）

1. `mcp-servers.json` 里高德 MCP 的命令是 `npx.cmd`，请改为 `npx`。
2. 若使用 `mvnw`，首次运行需联网下载 Maven 发行版（`distributionType=only-script`）。
3. `application-local.yml` 与 `mcp-servers.json` 在 `.gitignore` 中，若用 Git 传输需要强制添加或手动拷贝。

---

## 八、生产部署（可选，微信云托管）

`application-prod.yml` 已适配云托管：`server.port=80`，所有密钥走 `${}` 环境变量，MCP 默认关闭。

启动方式：

```bash
java -jar g-ai-agent-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

或使用 `Dockerfile` 构建镜像。需要额外配置的环境变量：`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`DASHSCOPE_API_KEY`、`SEARCH_API_KEY`、`PEXELS_API_KEY`。
