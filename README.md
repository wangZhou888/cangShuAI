# 仓鼠 AI 管理系统（cangshu-ai）

前后端分离的企业级后台管理系统，参照 [RuoYi-Vue（springboot3 分支）](https://gitee.com/y_project/RuoYi-Vue/tree/springboot3/ruoyi-quartz) 的功能与交互设计，后端基于 **JDK 25 + Spring Boot 4.1.2 + MyBatis-Flex**，前端基于 **Vue 3 + Vite + Element Plus + Pinia**。

- 后端：7 个 Maven 模块（common / system / framework / quartz / generator / ai / admin）
- 前端：系统管理、系统监控、系统工具、AI 对话与管理页面，以及登录、个人中心和基础布局
- 数据库：19 张基础业务表 + 11 张 Quartz 调度表 + 7 张 AI 表
- AI 网关：LangChain4j 1.23.0，支持同步/SSE 对话、密钥路由与熔断、多轮记忆、工具调用和图片输入

## 功能清单

| 一级菜单 | 功能 | 说明 |
| --- | --- | --- |
| 系统管理 | 用户管理 | 部门树 + 用户列表、导入导出、重置密码、分配角色、状态启停 |
| | 角色管理 | 菜单权限树（父子联动/非联动）、数据权限（5 档）与部门授权、分配用户 |
| | 菜单管理 | 目录 / 菜单 / 按钮三级（M/C/F）、图标选择、路由与权限标识、显隐与排序 |
| | 部门管理 | 树表结构、上级部门、部门负责人、排序与状态 |
| | 岗位管理 | 岗位编码 / 名称 / 排序 / 状态，用户可多岗位关联 |
| | 字典管理 | 字典类型 + 字典数据、字典标签回显、缓存刷新 |
| | 参数设置 | 系统参数键值维护、缓存刷新 |
| | 通知公告 | 通知 / 公告两类，内容为富文本 |
| 系统监控 | 在线用户 | Redis 中在线会话列表，支持按 IP / 账号查询与强制下线 |
| | 定时任务 | Cron 任务增删改查、启停、立即执行一次、执行日志 |
| | 调度日志 | 按任务查看执行结果、耗时、异常信息，支持清空 |
| | 操作日志 | 记录 @Log 注解标注的操作，含请求参数与返回结果 |
| | 登录日志 | 登录成功/失败记录，支持账号解锁 |
| | 服务监控 | CPU / 内存 / 服务器 / JVM 信息与磁盘使用率 |
| 系统工具 | 代码生成 | 导入数据库表、编辑生成配置、在线预览、同步表结构、下载 zip |
| 个人中心 | 基本资料 / 修改密码 / 头像上传 | 用户自助维护个人信息 |
| AI 管理 | 对话 / 厂商 / 模型 / 密钥 / 日志 / 会话 | 同步与 SSE 对话、多轮记忆、工具调用、图片输入及调用审计 |

## 技术栈

| 分层 | 技术 | 版本 |
| --- | --- | --- |
| 运行时 | OpenJDK | 25 |
| 框架 | Spring Boot | 4.1.2 |
| 安全 | Spring Security + 自研 JWT（JDK `HmacSHA256`）+ Redis | Spring Boot 4 依赖管理 |
| ORM | MyBatis-Flex（替代 MyBatis-Plus） | 1.11.8 |
| 数据库 | MySQL | 8.4.x（详见下方版本说明） |
| 缓存 | Redis | 6.x / 7.x |
| 定时任务 | spring-boot-starter-quartz | Spring Boot 4 依赖管理 |
| 代码模板 | Apache Velocity | 2.4.1 |
| 接口文档 | springdoc-openapi | 3.2.0 |
| Excel | Apache POI | 6.0.0 |
| 前端 | Vue / Vue Router / Pinia | 3.5.13 / 4.5 / 2.3 |
| 前端构建 | Vite / Element Plus / sass-embedded | 6.0.7 / 2.9.3 / 1.83 |
| 前端工具库 | axios / js-cookie / nprogress / file-saver | 1.7.9 / 3.0 / 0.2 / 2.0 |

### MySQL 版本说明

原始需求中的 **MySQL 8.4.13 并不存在**（8.4 LTS 补丁版本目前为 8.4.x 系列），本项目在 **MySQL 8.4.12** 上开发验证，SQL 脚本同时兼容 MySQL 8.0.16+ 与 8.4 全系列。Docker Compose 中使用 `mysql:8.4` 镜像。

### JDK 25 特性使用

- **虚拟线程**：`spring.threads.virtual.enabled=true`，Web 请求运行在虚拟线程上
- **record**：统一响应体 `R<T>`、表格分页体 `TableData`、登录请求体 `LoginBody`、验证码结果
- **switch 表达式 + 模式匹配**：`GenUtils` 列类型推导、`ScheduleUtils` 任务策略分支、`Convert` 类型转换
- **`instanceof` 模式匹配**：`RedisJsonSerializer`、`Convert`
- **`var` 局部变量推断**、**`String.formatted()`**、**`List.of()/Map.of()` 集合工厂**

## 项目结构

### 后端模块

```
cangshu-ai
├── cangshu-common        通用基础（被所有模块依赖）
│   ├── annotation        @Log 操作日志、@Excel 导入导出、@DataScope 数据权限、@RepeatSubmit 防重复提交
│   ├── constant          CacheConstants / Constants / GenConstants / ScheduleConstants
│   ├── core
│   │   ├── controller    BaseController（pageQuery() / toTable() / applyOrderBy() / 登录用户信息）
│   │   ├── domain        R、TableData、PageQuery、BaseEntity
│   │   ├── entity        SysUser / SysRole / SysMenu / SysDept 轻量视图对象
│   │   ├── model         LoginBody、LoginUser（UserDetails 实现）
│   │   ├── redis         RedisCache、RedisJsonSerializer
│   │   └── text          Convert 类型转换
│   ├── enums             BusinessType（操作类型）、OperatorType（操作人类别）
│   ├── exception         ServiceException
│   └── utils             ExcelUtil / ExcelDictHandler、FileUploadUtils、IpUtils、UserAgentUtils、
│                         SecurityUtils、TreeUtils、DataScopeUtils、QueryUtils、AuditUtils、CaptchaUtils 等
│
├── cangshu-system        系统管理领域层（无 Web 依赖）
│   ├── domain            SysConfig / SysDictType / SysDictData / SysNotice / SysPost /
│   │                     SysOperLog / SysLogininfor / SysUserRole / SysUserPost / SysRoleMenu / SysRoleDept
│   ├── mapper            MyBatis-Flex Mapper（15 个）
│   └── service(+impl)    用户 / 角色 / 菜单 / 部门 / 岗位 / 字典 / 参数 / 公告 / 日志 / 在线用户
│
├── cangshu-framework     框架能力
│   ├── aspectj           LogAspect（操作日志入库、异步线程池）、DataScopeAspect（数据范围过滤）
│   ├── config            SecurityConfig、RedisConfig、JacksonConfig、ResourcesConfig、ExcelConfig
│   ├── interceptor       RepeatSubmitInterceptor
│   ├── manager           AsyncManager + AsyncFactory（异步记录登录/操作日志）
│   ├── security          JwtUtils（HS256）、TokenService（Redis 会话）、JwtAuthenticationTokenFilter、
│   │                     PermissionService（@ss）、SysLoginService（登录校验/锁定/验证码）
│   ├── util              Server（CPU/内存/JVM/磁盘采集）
│   └── web               GlobalExceptionHandler
│
├── cangshu-quartz        定时任务
│   ├── config            ScheduleConfig（SchedulerFactoryBean + Quartz 数据源）
│   ├── domain            SysJob、SysJobLog
│   ├── task              SampleTask（示例调用目标）
│   ├── util              CronUtils、JobInvokeUtil（反射调用目标）、ScheduleUtils、
│   │                     QuartzJobExecution / QuartzDisallowConcurrentExecution、AbstractQuartzJob
│   └── service(+impl)    任务与调度日志
│
├── cangshu-generator     代码生成
│   ├── domain            GenTable、GenTableColumn
│   ├── util              GenUtils（表/列元数据推导）、VelocityUtils（模板上下文与输出路径）
│   ├── config            GenConfig（作者、包名、表前缀）
│   ├── service(+impl)    导入/同步/预览/打包下载
│   └── resources/vm      java(domain/mapper/service/serviceImpl/controller) + vue(api.js/index.vue) + sql
│
├── cangshu-ai            AI 业务与统一调用网关
│   ├── domain / mapper   厂商、模型、用户密钥、调用日志、会话、消息、工具调用明细
│   ├── gateway           密钥路由与熔断、LangChain4j 适配、工具、记忆、图片输入
│   └── service(+impl)    AI 管理业务及同步/流式调用编排
│
└── cangshu-admin         启动模块 + 全部 REST 接口
    ├── controller/common    文件上传 /common/upload、下载 /common/download
    ├── controller/system    登录认证、用户、角色、菜单、部门、岗位、字典、参数、公告、个人中心
    ├── controller/monitor   定时任务、调度日志、操作日志、登录日志、在线用户、服务监控
    ├── controller/tool      代码生成
    └── resources            application.yml、logback-spring.xml
```

依赖方向：`admin → framework + quartz + generator + ai`；`framework → system → common`；`quartz / generator / ai → common`。

### 前端结构

```
cangshu-ui
├── src
│   ├── api            接口模块（login / menu / system/* / monitor/* / tool/gen / ai/*）
│   ├── assets         图标、图片、全局样式 index.scss
│   ├── components     Pagination、RightToolbar、DictTag、IconSelect、ParentView
│   ├── directives     v-hasPermi、v-hasRole
│   ├── layout         Layout（Sidebar / Navbar / TagsView / Breadcrumb / AppMain）
│   ├── plugins        $modal、$tab、$auth、$cache、download、parseTime、resetForm、handleTree 等全局挂载
│   ├── router         常量路由 + 动态路由（由 /getRouters 生成）
│   ├── store          app / user / permission / tagsView（Pinia，命名导出）
│   ├── utils          request（axios 封装）、auth（token）、ruoyi（通用方法）、errorCode、validate、scroll-to
│   ├── views          登录、首页、错误页、个人中心、系统管理、系统监控、代码生成
│   ├── main.js        应用入口（Element Plus、图标、全局组件与插件注册）
│   ├── permission.js  全局路由守卫（登录态校验、动态路由挂载、进度条）
│   └── settings.js    布局配置（系统标题、侧边栏主题、是否显示 Logo）
├── vite.config.js     /dev-api 与 /profile 代理到后端 8080
├── Dockerfile         Node 构建 + Nginx 运行
└── nginx.conf         静态资源 + /prod-api、/profile 反向代理
```

## 数据库设计

### 业务表（19 张，`sql/01-cangshu_ai.sql`）

| 分类 | 表 |
| --- | --- |
| 用户与组织 | `sys_user`、`sys_dept`、`sys_post`、`sys_user_post` |
| 权限 | `sys_role`、`sys_menu`、`sys_user_role`、`sys_role_menu`、`sys_role_dept` |
| 字典与配置 | `sys_dict_type`、`sys_dict_data`、`sys_config` |
| 公告与日志 | `sys_notice`、`sys_oper_log`、`sys_logininfor` |
| 定时任务 | `sys_job`、`sys_job_log` |
| 代码生成 | `gen_table`、`gen_table_column` |

约定：业务表主键为 `bigint auto_increment`，4 张关联表（`sys_user_role`、`sys_user_post`、`sys_role_menu`、`sys_role_dept`）使用联合主键且无审计字段；审计字段 `create_by / create_time / update_by / update_time / remark` 由 `BaseEntity` 统一承载；逻辑删除字段 `del_flag` 采用 **0 存在 / 2 删除**（与 MyBatis-Flex 全局配置一致）；`sys_job` 以 `job_id` 为主键并对 `(job_name, job_group)` 建唯一索引。

### 调度表（11 张，`sql/02-quartz.sql`）

`QRTZ_JOB_DETAILS`、`QRTZ_TRIGGERS`、`QRTZ_CRON_TRIGGERS`、`QRTZ_SIMPLE_TRIGGERS`、`QRTZ_SIMPROP_TRIGGERS`、`QRTZ_BLOB_TRIGGERS`、`QRTZ_FIRED_TRIGGERS`、`QRTZ_PAUSED_TRIGGER_GRPS`、`QRTZ_SCHEDULER_STATE`、`QRTZ_LOCKS`、`QRTZ_CALENDARS`。

### AI 模块表（7 张，`sql/03-ai.sql`）

`ai_vendor`、`ai_model`、`ai_api_key`、`ai_call_log`、`ai_conversation`、`ai_message`、`ai_tool_call_log`，另含 AI 菜单与接口权限初始化（纯增量，幂等可重跑）。

## 核心业务说明

### 认证与令牌

1. `GET /captchaImage` 生成验证码，答案写入 Redis（`captcha_codes:{uuid}`，2 分钟有效；开关由参数 `sys.account.captchaEnabled` 控制）
2. `POST /login` 校验验证码与密码，失败次数超过 `sys.account.maxRetryCount`（默认 5）锁定 `sys.account.lockTime`（默认 10 分钟）
3. 登录成功后签发 JWT（HS256），`LoginUser` 序列化存入 Redis；令牌有效期 `token.expire-time`（默认 120 分钟即 2 小时），此后每次请求都会把会话有效期重新拨回该时长（滑动续期），有效期由 Redis 会话 TTL 控制，令牌本身不含 `exp`
4. 后续请求由 `JwtAuthenticationTokenFilter` 解析令牌并从 Redis 恢复登录态；在线用户列表与强制下线均基于该会话数据
5. `POST /logout` 删除 Redis 会话

### 权限模型

- 菜单表通过 `menu_type` 区分 **M 目录 / C 菜单 / F 按钮**，`perms` 字段形如 `system:user:list`、`monitor:job:edit`、`tool:gen:code`
- 后端接口使用 `@PreAuthorize("@ss.hasPermi('...')")` 校验；前端按钮使用 `v-hasPermi` 指令控制显隐
- 角色拥有菜单与数据范围；数据范围 5 档：1 全部 / 2 自定义（关联 `sys_role_dept`）/ 3 本部门 / 4 本部门及以下 / 5 仅本人，由 `@DataScope` 切面拼接 SQL 条件

### 接口约定

- 统一响应：`R<T>` → `{ code, msg, data }`；分页接口返回 `R<TableData<T>>`，前端从 `data` 中读取 `total` 与 `rows`
- 业务状态码：`200` 成功、`401` 未认证/会话过期、`403` 无权限、`500` 服务端异常、`601` 业务告警
- 分页参数：`pageNum`、`pageSize`；日期区间：`params[beginTime]`、`params[endTime]`（前端 `addDateRange` + 后端 `QueryUtils` 解析）
- 导出接口统一为 `POST` + `form-urlencoded` 返回二进制流；代码生成下载为 `GET /tool/gen/download?tableName=xxx` 返回 zip

### 定时任务

- 任务定义保存于 `sys_job`，调度信息由 Quartz 管理；`invoke_target` 支持 `bean.method()`、`bean.method('str', true, 2000L, 5.0)` 形式（`JobInvokeUtil` 反射调用）
- 执行策略 `misfire_policy`：1 立即执行 / 2 执行一次 / 3 放弃执行；`concurrent`：0 允许并发 / 1 禁止并发
- 每次执行写入 `sys_job_log`（耗时、结果、异常信息），支持手动「执行一次」与清空日志
- 内置示例目标 `sampleTask`（`cangshu-quartz/.../task/SampleTask.java`），种子任务默认暂停

### 代码生成

1. `GET /tool/gen/db/list` 读取 `information_schema` 表清单 → `POST /tool/gen/importTable` 导入生成 `gen_table` / `gen_table_column`
2. 前端编辑页维护：表信息（类名、包路径、模块名、业务名、模板类型）、字段信息（Java 类型/属性、插入/编辑/列表/查询、查询方式、显示类型、字典）
3. `GET /tool/gen/preview/{tableId}` 在线预览；`GET /tool/gen/download?tableName=` 打包下载 zip；`GET /tool/gen/sync/{tableName}` 同步表结构
4. 模板输出：`domain.java`、`mapper.java`、`service.java`、`serviceImpl.java`、`controller.java`、`api.js`、`index.vue`、`sql`（菜单脚本）
5. 模板类型支持 `crud`（单表）与 `tree`（树表，按 `id / parentId` 命名约定构建树结构）；暂未提供主子表模板与自定义输出路径

## 环境要求

| 组件 | 版本要求 |
| --- | --- |
| JDK | 25（验证于 Temurin 25.0.2） |
| Maven | 3.9+ |
| MySQL | 8.0.16+ / 8.4.x（验证于 8.4.12） |
| Redis | 6.x / 7.x |
| Node.js | 20+（验证于 20.20.2） |

## 快速开始（本地运行）

### 1. 初始化数据库

按顺序执行 `sql` 目录脚本（先业务表与种子数据，再 Quartz 调度表）：

```bash
mysql -uroot -p < sql/01-cangshu_ai.sql
mysql -uroot -p < sql/02-quartz.sql
mysql -uroot -p < sql/03-ai.sql
```

`01-cangshu_ai.sql` 会自动创建数据库 `cangshu_ai`（utf8mb4）并写入全部内置数据；`03-ai.sql` 为 AI 模块一体化脚本（AI 七表+菜单权限，幂等可重复执行），文件名数字前缀即 docker 初始化执行顺序。

### 2. 启动 Redis

```bash
redis-server
```

### 3. 启动后端

连接配置位于 [cangshu-admin/src/main/resources/application.yml](cangshu-admin/src/main/resources/application.yml)，默认值：

| 配置项 | 默认值 |
| --- | --- |
| MySQL | `localhost:3306/cangshu_ai`，`root / 123456` |
| Redis | `localhost:6379`，库 `0`，无密码 |
| 令牌密钥 | `token.secret`（**生产环境务必修改**） |
| 上传目录 | `cangshu.profile=./uploadPath`（经 `/profile/**` 静态访问） |
| 代码生成 | `gen.author=cangshu`、`gen.packageName=com.cangshu.business`、`gen.tablePrefix=cangshu_` |

```bash
# 项目根目录：打包运行
mvn -DskipTests package
java -jar cangshu-admin/target/cangshu-admin.jar

# 或开发模式：先安装依赖模块到本地仓库，再启动 admin 模块
mvn -DskipTests install
cd cangshu-admin && mvn spring-boot:run
```

后端监听 **http://localhost:8080**，接口文档 **http://localhost:8080/swagger-ui.html**。

### 4. 启动前端

```bash
cd cangshu-ui
npm install
npm run dev
```

前端监听 **http://localhost:8090**，`/dev-api` 前缀请求由 Vite 代理到 `http://localhost:8080`。

### 5. 登录系统

浏览器访问 **http://localhost:8090**：

| 账号 | 密码 | 角色 | 权限与数据范围 |
| --- | --- | --- | --- |
| `admin` | `admin123` | 超级管理员 | 全部菜单与按钮，数据范围「全部数据」 |
| `test` | `admin123` | 普通角色 | 仅「系统管理 → 用户管理 / 角色管理」的查询权限，数据范围「仅本人数据」 |

> 两个账号可用于对比验证菜单权限、按钮权限与数据权限。验证码开关由参数 `sys.account.captchaEnabled` 控制，可在「参数设置」中调整。

## Docker Compose 一键启动

已提供 MySQL + Redis + 后端 + 前端 Nginx 的完整编排，首次启动自动执行 `sql/` 初始化脚本：

```bash
docker compose up -d --build
```

| 服务 | 地址 |
| --- | --- |
| 前端（Nginx） | http://localhost:8090 |
| 后端接口 | http://localhost:8080 |
| Swagger 文档 | http://localhost:8080/swagger-ui.html |
| MySQL | localhost:3306（root / 123456） |
| Redis | localhost:6379 |

容器内通过 `SPRING_DATASOURCE_*`、`SPRING_DATA_REDIS_*`、`CANGSHU_PROFILE`、`TOKEN_SECRET` 环境变量覆盖后端配置（见 [docker-compose.yml](docker-compose.yml)）。前端生产包使用 `/prod-api` 前缀，由 Nginx 反向代理到后端容器；`/profile` 同样转发以上传文件的访问。

日志落盘由 `SPRING_PROFILES_ACTIVE=prod` 控制（compose 已设置）：未激活 prod profile 时视为开发环境，日志只输出控制台，不生成 `./logs`；服务器上手动启动生产实例需加上 `java -Dspring.profiles.active=prod -jar ...`。

```bash
docker compose down       # 停止容器（保留数据卷）
docker compose down -v    # 停止并删除数据卷（数据库将重新初始化）
```

## 构建与测试

```bash
mvn clean compile     # 编译全部 7 个后端模块
mvn test              # AI 网关回归 + Velocity 模板渲染测试
mvn -pl cangshu-ai -am test       # 仅运行 AI 模块及其依赖的测试
mvn package           # 测试并打包，启动产物为 cangshu-admin/target/cangshu-admin.jar
cd cangshu-ui && npm run build    # 前端生产构建 → cangshu-ui/dist
```

AI 回归测试覆盖流式消息隔离、工具调用与取消、熔断成功复位、故障转移取消留痕，以及同步对话路径。SDK、数据库和缓存依赖使用模拟对象，不消耗模型额度；这些测试不能代替真实 SSE 断连、数据库及浏览器端到端验证。依赖完整缓存后可使用 `mvn -o test` 离线运行。

架构与已知风险见 [AI 网关源码导读](docs/AI网关源码导读.md)，工具使用及网络访问边界见 [AI 网关 agent 工具文档](docs/AI网关agent工具文档.md)。

## 内置数据

| 数据 | 数量 | 说明 |
| --- | --- | --- |
| 用户 | 2 | `admin`（超级管理员）、`test`（普通角色） |
| 角色 | 2 | 超级管理员（全部数据）、普通角色（仅本人数据） |
| 部门 | 10 | 仓鼠科技 → 深圳总公司 / 长沙分公司 → 研发、市场、测试、财务、运维等部门 |
| 岗位 | 4 | 董事长、项目经理、人力资源、普通员工 |
| 菜单 | 76 | 4 个目录 + 14 个菜单 + 58 个按钮 |
| 字典 | 11 类 / 35 项 | 用户性别、显示隐藏、正常停用、任务状态/分组、是否、通知类型/状态、操作类型、系统状态、数据范围 |
| 参数 | 4 | 验证码开关、密码错误次数、账号锁定时间、初始密码 |
| 公告 | 2 | 1 条通知 + 1 条公告 |
| 定时任务 | 3 | `sampleTask` 无参 / 字符串参数 / 多参数示例，默认暂停 |

## 与若依原版的差异

| 项 | 若依 RuoYi-Vue | 本项目 |
| --- | --- | --- |
| ORM | MyBatis / MyBatis-Plus | **MyBatis-Flex**（`QueryWrapper` + TableDef 类型安全查询） |
| JDK | 17 | **25**（虚拟线程、record、模式匹配） |
| 响应体 | `AjaxResult` / `TableDataInfo` | `R<T>` / `TableData<T>`（record 实现，保留 `code/msg/data`、`rows/total` 字段以兼容前端） |
| JWT | jjwt 依赖 | **JDK 原生 `HmacSHA256` 实现**，无第三方 JWT 库 |
| 逻辑删除 | 无 | MyBatis-Flex 逻辑删除，约定 `0 存在 / 2 删除` |
| 代码生成 | 支持单表/树表/主子表，含树表编码配置 | 单表 / 树表模板；树表按 `id / parentId` 约定，主子表模板未提供 |
| 前端 | Vue3 + Element Plus | 同栈，Store 统一命名导出、Vite 6、`v-slot:default` 写法 |

## 常见问题

1. **验证码不显示 / 登录提示验证码错误**
   后端或 Redis 未启动。验证码答案存于 Redis，请确认两者正常运行；也可在「参数设置」关闭 `sys.account.captchaEnabled`。

2. **前端请求 404 / 跨域**
   开发环境请通过 http://localhost:8090 访问（由 Vite 代理），不要直接打开 `index.html`；生产环境需保证 Nginx 的 `/prod-api`、`/profile` 反向代理配置正确。

3. **头像不显示**
   开发环境已配置 `/profile` 代理，上传目录默认为后端工作目录下的 `uploadPath`；修改 `cangshu.profile` 后需同步调整代理或 Nginx 配置。

4. **定时任务不执行**
   内置任务默认「暂停」，请在「系统监控 → 定时任务」中启动；Cron 表达式与调用目标示例见任务编辑页。

5. **生产部署安全项**
   必须修改 `token.secret`；修改 MySQL / Redis 默认口令；按需关闭 Swagger（`springdoc.api-docs.enabled=false`）。

## 许可证

[Apache-2.0](LICENSE)
