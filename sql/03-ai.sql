-- ============================================================================
-- AI 模块一体化 SQL（表 + 菜单权限），纯增量安装，幂等可重复执行
--   内容：AI 十表（ai_vendor/ai_model/ai_api_key/ai_call_log/ai_conversation/ai_message/ai_tool_call_log/ai_skill/ai_skill_document/ai_skill_chunk）+ 菜单权限
--   前置依赖：01-cangshu_ai.sql（sys_* 系统表与种子数据）
--   行为约定：只建缺失表、只插缺失菜单；不更新、不删除任何既有菜单节点，
--             已有库手工调过的父子关系与排序一律保留（重复执行为安全空操作）
--   新装库目标结构（「AI管理」目录下）：
--     页面菜单 1 AI对话 | 2 AI厂商 | 3 AI模型 | 4 API密钥 | 5 调用日志 | 6 会话记录 | 7 AI技能
--     接口按钮 7 网关对话调用(ai:gateway:chat) | 8 网关流式调用(ai:gateway:stream)（F 型不进侧边栏，序号与页面菜单独立）
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 一、AI 业务表（厂商/模型/密钥/调用日志 自 01-cangshu_ai.sql 迁入，
--     会话两表承载多轮对话历史，Redis 窗口的落库权威）
-- ----------------------------------------------------------------------------
-- 1.1 AI厂商表
create table if not exists ai_vendor
(
    id            bigint        not null auto_increment comment '主键ID',
    vendor_name   varchar(64)   not null                comment '厂商名称',
    base_url      varchar(255)  not null                comment '接口基础地址',
    vendor_code   varchar(64)   not null                comment '厂商唯一编码',
    support_type  varchar(128)  default ''              comment '支持类型 chat/embedding/image',
    status        char(1)       not null default '1'    comment '状态',
    del_flag      char(1)       not null default '0'    comment '删除标志（0 存在 / 2 删除）',
    create_by     varchar(64)   default ''              comment '创建者',
    create_time   datetime                              comment '创建时间',
    update_by     varchar(64)   default ''              comment '更新者',
    update_time   datetime                              comment '更新时间',
    remark        varchar(512)  default null            comment '备注',
    primary key (id),
    unique key uk_vendor_code (vendor_code)
) engine = innodb comment = 'AI大模型厂商表';

-- 1.2 AI模型表
create table if not exists ai_model
(
    id                  bigint        not null auto_increment comment '主键ID',
    vendor_id           bigint        not null                comment '归属厂商id',
    model_name          varchar(128)  not null                comment '模型对外名称',
    model_code          varchar(128)  not null                comment '调用参数model值',
    model_type          varchar(32)   not null                comment '模型类型 chat/embedding/image',
    max_context_tokens  int           default 0               comment '最大上下文token',
    default_temperature decimal(2, 1) default 0.7             comment '默认温度',
    status              char(1)       not null default '1'    comment '状态',
    del_flag            char(1)       not null default '0'    comment '删除标志（0 存在 / 2 删除）',
    create_by           varchar(64)   default ''              comment '创建者',
    create_time         datetime                              comment '创建时间',
    update_by           varchar(64)   default ''              comment '更新者',
    update_time         datetime                              comment '更新时间',
    remark              varchar(512)  default null            comment '备注',
    primary key (id),
    unique key uk_vendor_model (vendor_id, model_code),
    key idx_vendor_id (vendor_id)
) engine = innodb comment = 'AI模型信息表';

-- 1.3 用户API密钥表
create table if not exists ai_api_key
(
    id             bigint        not null auto_increment comment '主键ID',
    user_id        bigint        not null                comment '归属用户ID',
    vendor_id      bigint        not null                comment '所属厂商id',
    bind_model_id  bigint        default null            comment '绑定指定模型id',
    key_alias      varchar(128)  not null                comment '密钥别名',
    key_value      varchar(1024) not null                comment 'AES加密后的APIKEY密文',
    weight         int           default 100             comment '负载权重',
    max_rate       int           default 0               comment '每秒最大请求速率',
    fail_threshold int           default 5               comment '失败多少次触发熔断',
    fail_timeout   int           default 60              comment '熔断冷却秒数',
    expire_time    datetime      default null            comment '密钥过期时间',
    status         char(1)       not null default '1'    comment '状态：0停用 1正常 2熔断禁用',
    del_flag       char(1)       not null default '0'    comment '删除标志（0 存在 / 2 删除）',
    create_by      varchar(64)   default ''              comment '创建者',
    create_time    datetime                              comment '创建时间',
    update_by      varchar(64)   default ''              comment '更新者',
    update_time    datetime                              comment '更新时间',
    remark         varchar(512)  default null            comment '备注',
    primary key (id),
    key idx_user_id (user_id),
    key idx_vendor_id (vendor_id),
    key idx_bind_model_id (bind_model_id)
) engine = innodb comment = '用户API Key密钥表';

-- 1.4 AI调用日志表（日志不做逻辑删除，不加 del_flag）
create table if not exists ai_call_log
(
    id                bigint        not null auto_increment comment '主键ID',
    user_id           bigint        not null                comment '操作用户id',
    api_key_id        bigint        not null                comment '关联ai_api_key.id',
    vendor_id         bigint        not null                comment '厂商id',
    model_id          bigint        not null                comment '模型id',
    request_id        varchar(128)  not null                comment '链路traceId',
    prompt_tokens     int           default 0               comment '输入token',
    completion_tokens int           default 0               comment '输出token',
    total_tokens      int           default 0               comment '总token',
    req_body          text                                  comment '请求体',
    resp_body         text                                  comment '响应体',
    error_msg         varchar(1024) default ''              comment '报错信息',
    cost_time         int           default 0               comment '耗时ms',
    status            tinyint       not null                comment '1成功 0失败',
    create_by         varchar(64)   default ''              comment '创建者',
    create_time       datetime                              comment '创建时间',
    remark            varchar(512)  default null            comment '备注',
    primary key (id),
    key idx_api_key_id (api_key_id),
    key idx_user_id (user_id),
    key idx_create_time (create_time)
) engine = innodb comment = 'AI接口调用日志表';

-- 1.5 会话表（多轮对话历史）
create table if not exists ai_conversation
(
    id              bigint       not null auto_increment comment '主键ID',
    user_id         bigint       not null comment '归属用户ID',
    conversation_id varchar(64)  not null comment '会话ID（uuid，网关协议字段）',
    title           varchar(255) default null comment '会话标题（首条提问截断生成）',
    model_id        bigint       default null comment '最近使用模型ID',
    last_time       datetime     default null comment '最近活跃时间',
    del_flag        char(1)      default '0' comment '删除标志（0存在 2删除）',
    create_by       varchar(64)  default null comment '创建者',
    create_time     datetime     default null comment '创建时间',
    update_by       varchar(64)  default null comment '更新者',
    update_time     datetime     default null comment '更新时间',
    remark          varchar(500) default null comment '备注',
    primary key (id),
    unique key uk_conversation_id (conversation_id),
    key idx_user_last (user_id, last_time)
) engine = innodb comment = 'AI会话表';

-- 1.6 会话消息表
create table if not exists ai_message
(
    id                bigint       not null auto_increment comment '主键ID',
    user_id           bigint       not null comment '归属用户ID',
    conversation_id   varchar(64)  not null comment '会话ID',
    msg_role          varchar(16)  not null comment '消息角色（system/user/assistant/tool）',
    content           mediumtext comment '消息内容',
    reasoning         mediumtext comment '思考过程（仅assistant消息，只供回看不回灌模型）',
    images            varchar(2048) default null comment '图片地址列表（JSON数组，/profile/... 上传地址，仅user消息）',
    model_id          bigint       default null comment '产生该消息的模型ID（user消息为提交目标）',
    engine            varchar(32)  default null comment '产生该消息的引擎',
    request_id        varchar(64)  default null comment '链路traceId（对应 ai_call_log.request_id）',
    prompt_tokens     int          default null comment '输入token（assistant消息）',
    completion_tokens int          default null comment '输出token（assistant消息）',
    total_tokens      int          default null comment '总token（assistant消息）',
    del_flag          char(1)      default '0' comment '删除标志（0存在 2删除）',
    create_by         varchar(64)  default null comment '创建者',
    create_time       datetime     default null comment '创建时间',
    update_by         varchar(64)  default null comment '更新者',
    update_time       datetime     default null comment '更新时间',
    remark            varchar(500) default null comment '备注',
    primary key (id),
    key idx_conv_msg (user_id, conversation_id, id)
) engine = innodb comment = 'AI会话消息表';

-- 1.7 AI工具调用明细表（agent 工具每执行一次落一行，按 request_id 关联 ai_call_log；
--     日志表不做逻辑删除；idx_tool_time 支撑「某工具今天被调多少次、平均多慢」这类统计）
create table if not exists ai_tool_call_log
(
    id              bigint        not null auto_increment comment '主键ID',
    request_id      varchar(128)  default null            comment '链路traceId（对应 ai_call_log.request_id）',
    conversation_id varchar(64)   default null            comment '会话ID',
    user_id         bigint        default null            comment '触发用户id',
    tool_name       varchar(64)   not null                comment '工具名（AgentTool.name）',
    arguments       varchar(2048) default null            comment '工具入参JSON（超长截断）',
    result_excerpt  varchar(1024) default null            comment '工具返回摘要（超长截断）',
    result_chars    int           default 0               comment '工具返回原文字符数',
    cost_time       int           default 0               comment '工具执行耗时ms',
    status          tinyint       not null default 1      comment '1成功 0失败（取工具返回JSON的success）',
    error_msg       varchar(1024) default null            comment '失败信息（取工具返回JSON的message）',
    create_by       varchar(64)   default ''              comment '创建者',
    create_time     datetime                              comment '创建时间',
    remark          varchar(512)  default null            comment '备注',
    primary key (id),
    key idx_tool_time (tool_name, create_time),
    key idx_request_id (request_id),
    key idx_user_id (user_id)
) engine = innodb comment = 'AI工具调用明细表';

-- 1.8 存量库增量列（上面的 create table if not exists 只对新装库生效，已有库里缺的列在这里补。
--     MySQL 的 add column 没有 if not exists，先查 information_schema 再执行，重复执行是空操作。
--     图片输入与思考过程各多一列：能否带图看 ai_model.model_type 是否 multimodal（现成取值），
--     是否有思考则不必配置——模型不思考时 reasoning 就是空，支持与否由厂商返回决定）
set @has_msg_images := (select count(*)
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = 'ai_message'
                          and column_name = 'images');
set @ddl_msg_images := if(@has_msg_images = 0,
                          'alter table ai_message add column images varchar(2048) default null comment ''图片地址列表（JSON数组，/profile/... 上传地址，仅user消息）'' after content',
                          'do 0');
prepare stmt_msg_images from @ddl_msg_images;
execute stmt_msg_images;
deallocate prepare stmt_msg_images;

set @has_msg_reasoning := (select count(*)
                           from information_schema.columns
                           where table_schema = database()
                             and table_name = 'ai_message'
                             and column_name = 'reasoning');
set @ddl_msg_reasoning := if(@has_msg_reasoning = 0,
                             'alter table ai_message add column reasoning mediumtext comment ''思考过程（仅assistant消息，只供回看不回灌模型）'' after content',
                             'do 0');
prepare stmt_msg_reasoning from @ddl_msg_reasoning;
execute stmt_msg_reasoning;
deallocate prepare stmt_msg_reasoning;

-- 1.9 用户技能表（对话时选用的系统提示词模板，用户自维护、按归属隔离：
--     所有读写强制 user_id=当前登录人，网关生效前做注入隔离，见 SkillPromptGuard）
create table if not exists ai_skill
(
    id          bigint       not null auto_increment comment '主键ID',
    user_id     bigint       not null comment '归属用户ID（技能为用户私有）',
    skill_name  varchar(64)  not null comment '技能名称（同一用户内唯一）',
    description varchar(500) default null comment '技能描述（对话页下拉展示）',
    skill_type  varchar(16)  default 'prompt' comment '技能类型（prompt纯提示词 rag知识库检索增强）',
    content     mediumtext   not null comment '技能内容（系统提示词模板，长度应用层限8192）',
    status      char(1)      default '1' comment '状态（0停用 1正常）',
    del_flag    char(1)      default '0' comment '删除标志（0存在 2删除）',
    create_by   varchar(64)  default null comment '创建者',
    create_time datetime     default null comment '创建时间',
    update_by   varchar(64)  default null comment '更新者',
    update_time datetime     default null comment '更新时间',
    remark      varchar(500) default null comment '备注',
    primary key (id),
    key idx_user_skill (user_id, id)
) engine = innodb comment = 'AI用户技能表';

-- 1.10 存量库增量列：ai_skill.skill_type（新装库由上面建表语句直接带出）
set @has_skill_type := (select count(*)
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = 'ai_skill'
                          and column_name = 'skill_type');
set @ddl_skill_type := if(@has_skill_type = 0,
                          'alter table ai_skill add column skill_type varchar(16) default ''prompt'' comment ''技能类型（prompt纯提示词 rag知识库检索增强）'' after description',
                          'do 0');
prepare stmt_skill_type from @ddl_skill_type;
execute stmt_skill_type;
deallocate prepare stmt_skill_type;

-- 1.11 技能知识库文档表（rag 技能的文档管理单位：文档名称 + 原件落盘地址；
--      物理删除，分块与原件文件连带清除）
create table if not exists ai_skill_document
(
    id          bigint       not null auto_increment comment '主键ID',
    skill_id    bigint       not null comment '归属技能ID',
    user_id     bigint       not null comment '归属用户ID（冗余自技能，检索/删除按它隔离）',
    doc_name    varchar(128) not null comment '文档名称（同一技能内唯一）',
    file_path   varchar(500) default null comment '原件保存地址（/profile/... 静态映射可下载）',
    file_type   varchar(16)  default null comment '文件类型（小写扩展名：txt/md/markdown/pdf/docx）',
    file_size   bigint       default 0 comment '原件大小（字节）',
    chunk_count int          default 0 comment '分块数量',
    char_count  int          default 0 comment '原文字符数',
    create_by   varchar(64)  default null comment '创建者',
    create_time datetime     default null comment '创建时间',
    update_by   varchar(64)  default null comment '更新者',
    update_time datetime     default null comment '更新时间',
    remark      varchar(500) default null comment '备注',
    primary key (id),
    unique key uk_skill_doc (skill_id, doc_name),
    key idx_user_skill_doc (user_id, skill_id)
) engine = innodb comment = 'AI技能知识库文档表';

-- 1.12 技能知识库分块表（向量以JSON数组存MySQL，检索时加载进内存做余弦相似度；
--      单技能分块数应用层配额限制，物理删除）
create table if not exists ai_skill_chunk
(
    id          bigint     not null auto_increment comment '主键ID',
    doc_id      bigint     not null comment '归属文档ID',
    skill_id    bigint     not null comment '归属技能ID（冗余，按技能整体加载检索）',
    user_id     bigint     not null comment '归属用户ID（冗余自技能）',
    chunk_index int        not null default 0 comment '块序号（文档内从0起）',
    content     text       not null comment '分块原文',
    embedding   mediumtext not null comment '向量（JSON数组串，维度由embedding模型决定）',
    create_time datetime   default null comment '创建时间',
    primary key (id),
    key idx_skill_chunk (skill_id),
    key idx_doc_chunk (doc_id)
) engine = innodb comment = 'AI技能知识库分块表';

-- 1.13 存量库增量列：ai_skill_document 原件三列（新装库由上面建表语句直接带出）
set @has_doc_file_path := (select count(*)
                           from information_schema.columns
                           where table_schema = database()
                             and table_name = 'ai_skill_document'
                             and column_name = 'file_path');
set @ddl_doc_file_path := if(@has_doc_file_path = 0,
                             'alter table ai_skill_document add column file_path varchar(500) default null comment ''原件保存地址（/profile/... 静态映射可下载）'' after doc_name',
                             'do 0');
prepare stmt_doc_file_path from @ddl_doc_file_path;
execute stmt_doc_file_path;
deallocate prepare stmt_doc_file_path;

set @has_doc_file_type := (select count(*)
                           from information_schema.columns
                           where table_schema = database()
                             and table_name = 'ai_skill_document'
                             and column_name = 'file_type');
set @ddl_doc_file_type := if(@has_doc_file_type = 0,
                             'alter table ai_skill_document add column file_type varchar(16) default null comment ''文件类型（小写扩展名：txt/md/markdown/pdf/docx）'' after file_path',
                             'do 0');
prepare stmt_doc_file_type from @ddl_doc_file_type;
execute stmt_doc_file_type;
deallocate prepare stmt_doc_file_type;

set @has_doc_file_size := (select count(*)
                           from information_schema.columns
                           where table_schema = database()
                             and table_name = 'ai_skill_document'
                             and column_name = 'file_size');
set @ddl_doc_file_size := if(@has_doc_file_size = 0,
                             'alter table ai_skill_document add column file_size bigint default 0 comment ''原件大小（字节）'' after file_type',
                             'do 0');
prepare stmt_doc_file_size from @ddl_doc_file_size;
execute stmt_doc_file_size;
deallocate prepare stmt_doc_file_size;

-- ----------------------------------------------------------------------------
-- 二、菜单树装配（不存在才插入，纯增量：不修改/不删除任何既有菜单，
--     已有库手工调过的父子关系与排序一律保留）
-- ----------------------------------------------------------------------------
-- 2.0 一级目录：AI管理
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI管理', 0, 5, 'ai', null, 1, 0, 'M', '0', '0', '', 'MagicStick', 'admin', sysdate(), 'AI管理目录' from dual
where not exists (select 1 from sys_menu where menu_name = 'AI管理' and parent_id = 0);
select @aiDir := menu_id from sys_menu where menu_name = 'AI管理' and parent_id = 0 limit 1;

-- 2.1 页面菜单（C）×6
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI对话', @aiDir, 1, 'chat', 'ai/chat/index', 1, 0, 'C', '0', '0', '', 'ChatRound', 'admin', sysdate(), 'AI网关流式对话页面' from dual
where not exists (select 1 from sys_menu where menu_name = 'AI对话' and menu_type = 'C');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商', @aiDir, 2, 'vendor', 'ai/vendor/index', 1, 0, 'C', '0', '0', 'ai:vendor:list', 'OfficeBuilding', 'admin', sysdate(), 'AI厂商管理菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:list');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型', @aiDir, 3, 'model', 'ai/model/index', 1, 0, 'C', '0', '0', 'ai:model:list', 'Cpu', 'admin', sysdate(), 'AI模型管理菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:list');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥', @aiDir, 4, 'apikey', 'ai/apikey/index', 1, 0, 'C', '0', '0', 'ai:apikey:list', 'Key', 'admin', sysdate(), 'API密钥管理菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:list');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志', @aiDir, 5, 'calllog', 'ai/calllog/index', 1, 0, 'C', '0', '0', 'ai:calllog:list', 'Document', 'admin', sysdate(), 'AI调用日志菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:list');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '会话记录', @aiDir, 6, 'conversation', 'ai/conversation/index', 1, 0, 'C', '0', '0', 'ai:conversation:list', 'ChatDotRound', 'admin', sysdate(), 'AI会话历史管理菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:conversation:list');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI技能', @aiDir, 7, 'skill', 'ai/skill/index', 1, 0, 'C', '0', '0', 'ai:skill:list', 'Tools', 'admin', sysdate(), '用户自维护技能管理菜单' from dual
where not exists (select 1 from sys_menu where perms = 'ai:skill:list');

select @chatMenu := menu_id from sys_menu where menu_name = 'AI对话' and parent_id = @aiDir limit 1;
select @vendorMenu := menu_id from sys_menu where perms = 'ai:vendor:list' limit 1;
select @modelMenu := menu_id from sys_menu where perms = 'ai:model:list' limit 1;
select @apikeyMenu := menu_id from sys_menu where perms = 'ai:apikey:list' limit 1;
select @calllogMenu := menu_id from sys_menu where perms = 'ai:calllog:list' limit 1;
select @convMenu := menu_id from sys_menu where perms = 'ai:conversation:list' limit 1;
select @skillMenu := menu_id from sys_menu where perms = 'ai:skill:list' limit 1;

-- 2.2 AI厂商按钮（F）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商查询', @vendorMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:vendor:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商新增', @vendorMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:vendor:add', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:add');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商修改', @vendorMenu, 3, '', null, 1, 0, 'F', '0', '0', 'ai:vendor:edit', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:edit');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商删除', @vendorMenu, 4, '', null, 1, 0, 'F', '0', '0', 'ai:vendor:remove', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:remove');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI厂商导出', @vendorMenu, 5, '', null, 1, 0, 'F', '0', '0', 'ai:vendor:export', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:vendor:export');

-- 2.3 AI模型按钮（F）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型查询', @modelMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:model:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型新增', @modelMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:model:add', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:add');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型修改', @modelMenu, 3, '', null, 1, 0, 'F', '0', '0', 'ai:model:edit', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:edit');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型删除', @modelMenu, 4, '', null, 1, 0, 'F', '0', '0', 'ai:model:remove', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:remove');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI模型导出', @modelMenu, 5, '', null, 1, 0, 'F', '0', '0', 'ai:model:export', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:model:export');

-- 2.4 API密钥按钮（F）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥查询', @apikeyMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:apikey:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥新增', @apikeyMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:apikey:add', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:add');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥修改', @apikeyMenu, 3, '', null, 1, 0, 'F', '0', '0', 'ai:apikey:edit', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:edit');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥删除', @apikeyMenu, 4, '', null, 1, 0, 'F', '0', '0', 'ai:apikey:remove', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:remove');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'API密钥导出', @apikeyMenu, 5, '', null, 1, 0, 'F', '0', '0', 'ai:apikey:export', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:apikey:export');

-- 2.5 调用日志按钮（F）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志查询', @calllogMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:calllog:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志新增', @calllogMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:calllog:add', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:add');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志修改', @calllogMenu, 3, '', null, 1, 0, 'F', '0', '0', 'ai:calllog:edit', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:edit');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志删除', @calllogMenu, 4, '', null, 1, 0, 'F', '0', '0', 'ai:calllog:remove', '#', 'admin', sysdate(), '含清空操作' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:remove');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '调用日志导出', @calllogMenu, 5, '', null, 1, 0, 'F', '0', '0', 'ai:calllog:export', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:calllog:export');

-- 2.6 会话记录按钮（F）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '会话详情查询', @convMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:conversation:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:conversation:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '会话删除', @convMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:conversation:remove', '#', 'admin', sysdate(), '删除会话及其消息，同步清除Redis工作记忆' from dual
where not exists (select 1 from sys_menu where perms = 'ai:conversation:remove');

-- 2.7 AI网关接口按钮（F，直挂「AI管理」目录，固定排在页面菜单之后 7/8）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '网关对话调用', @aiDir, 7, '', null, 1, 0, 'F', '0', '0', 'ai:gateway:chat', '#', 'admin', sysdate(), 'AI网关同步对话接口权限' from dual
where not exists (select 1 from sys_menu where perms = 'ai:gateway:chat');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select '网关流式调用', @aiDir, 8, '', null, 1, 0, 'F', '0', '0', 'ai:gateway:stream', '#', 'admin', sysdate(), 'AI网关SSE流式对话接口权限' from dual
where not exists (select 1 from sys_menu where perms = 'ai:gateway:stream' and menu_type = 'F');

-- 2.8 AI技能按钮（F，用户自助维护个人技能，服务端按归属隔离，无需 admin 角色）
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI技能查询', @skillMenu, 1, '', null, 1, 0, 'F', '0', '0', 'ai:skill:query', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:skill:query');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI技能新增', @skillMenu, 2, '', null, 1, 0, 'F', '0', '0', 'ai:skill:add', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:skill:add');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI技能修改', @skillMenu, 3, '', null, 1, 0, 'F', '0', '0', 'ai:skill:edit', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:skill:edit');
insert into sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
select 'AI技能删除', @skillMenu, 4, '', null, 1, 0, 'F', '0', '0', 'ai:skill:remove', '#', 'admin', sysdate(), '' from dual
where not exists (select 1 from sys_menu where perms = 'ai:skill:remove');

-- ----------------------------------------------------------------------------
-- 三、验证：新装库应为 1对话/2厂商/3模型/4密钥/5日志/6会话记录(C) + 7/8 网关按钮(F)
--     （存量库输出含既有手工调整，仅供确认无重复节点）
-- ----------------------------------------------------------------------------
select menu_id, menu_name, menu_type, order_num, perms from sys_menu
where parent_id = @aiDir order by order_num, menu_id;

-- ----------------------------------------------------------------------------
-- 权限标识与接口对照表
--   约定：AI厂商 / AI模型是全局目录，仅管理员维护（写接口在权限之外再叠加 hasRole('admin') 硬校验，
--         角色漏配也不会越权）；其它页面通过 optionselect 只读接口取启用项做下拉，
--         无需分配 ai:vendor:list / ai:model:list 菜单。
--         API密钥 / 调用日志 / 会话记录按归属隔离：普通用户仅本人数据，管理员可见全部。
-- ----------------------------------------------------------------------------
-- 以下任一 AI 使用权限即可访问两个 optionselect 下拉接口（管理员 *:*:* 天然通过）：
--   ai:vendor:list | ai:model:list | ai:apikey:list | ai:calllog:list
--   | ai:conversation:list | ai:gateway:chat | ai:gateway:stream
-- ai:vendor:optionselect GET /ai/vendor/optionselect   启用厂商下拉（hasAnyPermi，见上）
-- ai:model:optionselect  GET /ai/model/optionselect    启用模型下拉，可按 vendorId/modelType 收窄（hasAnyPermi，见上）
-- ai:vendor:list     GET    /ai/vendor/list            分页查询厂商
-- ai:vendor:query    GET    /ai/vendor/{id}            厂商详情
-- ai:vendor:add      POST   /ai/vendor                 新增厂商（仅管理员）
-- ai:vendor:edit     PUT    /ai/vendor                 修改厂商（仅管理员）
-- ai:vendor:remove   DELETE /ai/vendor/{ids}           删除厂商（仅管理员）
-- ai:vendor:export   POST   /ai/vendor/export          导出厂商
-- ai:model:list      GET    /ai/model/list             分页查询模型
-- ai:model:query     GET    /ai/model/{id}             模型详情
-- ai:model:add       POST   /ai/model                  新增模型（仅管理员）
-- ai:model:edit      PUT    /ai/model                  修改模型（仅管理员）
-- ai:model:remove    DELETE /ai/model/{ids}            删除模型（仅管理员）
-- ai:model:export    POST   /ai/model/export           导出模型
-- ai:apikey:list     GET    /ai/apikey/list            分页查询密钥
-- ai:apikey:query    GET    /ai/apikey/{id}            密钥详情
-- ai:apikey:add      POST   /ai/apikey                 新增密钥
-- ai:apikey:edit     PUT    /ai/apikey                 修改密钥
-- ai:apikey:remove   DELETE /ai/apikey/{ids}           删除密钥
-- ai:apikey:export   POST   /ai/apikey/export          导出密钥
-- ai:calllog:list    GET    /ai/calllog/list           分页查询调用日志
-- ai:calllog:query   GET    /ai/calllog/{id}           调用日志详情
-- ai:calllog:add     POST   /ai/calllog                新增调用日志
-- ai:calllog:edit    PUT    /ai/calllog                修改调用日志
-- ai:calllog:remove  DELETE /ai/calllog/{ids}          删除调用日志（/clean 清空同用此权限）
-- ai:calllog:export  POST   /ai/calllog/export         导出调用日志
-- ai:conversation:list    GET    /ai/conversation/list                     分页查询会话（普通用户仅本人，管理员全部）
-- ai:conversation:query   GET    /ai/conversation/{cid}/messages           查询会话消息（同上可见范围）
-- ai:conversation:remove  DELETE /ai/conversation/{ids}                    删除会话（含消息与Redis记忆）
-- ai:gateway:chat    POST   /ai/gateway/chat           AI网关同步对话（Spring AI / LangChain4j 双引擎；请求可带 skillId，网关校验归属与状态后装配系统提示词）
-- ai:gateway:stream  POST   /ai/gateway/chat/stream    AI网关流式对话（SSE）
-- ai:skill:list      GET    /ai/skill/list             分页查询本人技能（业务层强制 user_id 隔离）
-- ai:skill:query     GET    /ai/skill/{id}             本人技能详情（非本人返回「不存在或无权操作」）
-- ai:skill:add       POST   /ai/skill                  新增技能（归属自动当前登录人，单人上限50个）
-- ai:skill:edit      PUT    /ai/skill                  修改本人技能（归属不可迁移）
-- ai:skill:remove    DELETE /ai/skill/{ids}            删除本人技能（非本人ID自动忽略）
-- 以下任一 AI 使用权限即可访问技能下拉：ai:skill:list | ai:gateway:chat | ai:gateway:stream
-- ai:skill:optionselect GET /ai/skill/optionselect     本人启用技能下拉（不含内容）
-- 知识库文档接口复用技能权限（rag 技能专用，归属隔离同上）：
-- ai:skill:query   GET    /ai/skill/{id}/documents          文档列表
-- ai:skill:edit    POST   /ai/skill/{id}/document           上传 txt/md 文档（分块向量化入库）
-- ai:skill:edit    DELETE /ai/skill/{id}/document/{docId}   删除文档（连带分块与向量）
