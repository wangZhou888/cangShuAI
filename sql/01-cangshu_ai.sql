-- ----------------------------
-- 仓鼠 AI 管理系统 数据库初始化脚本
-- 适用版本：MySQL 8.4（建议 8.4.12+）
-- 说明：
--   1. 本脚本创建业务库 cangshu_ai（19 张系统业务表 + 种子数据）；AI 模块建表与菜单见 03-ai.sql
--   2. 定时任务依赖 QRTZ_ 系列表，请再执行同目录下 02-quartz.sql；AI 会话表与菜单权限请执行 03-ai.sql
--   3. 执行方式：mysql -uroot -p --default-character-set=utf8mb4 < 01-cangshu_ai.sql
-- ----------------------------

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `cangshu_ai` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `cangshu_ai`;

-- ----------------------------
-- 1. 部门表
-- ----------------------------
DROP TABLE IF EXISTS sys_dept;
CREATE TABLE sys_dept (
  dept_id       bigint        not null auto_increment    comment '部门id',
  parent_id     bigint        default 0                  comment '父部门id',
  ancestors     varchar(50)   default ''                 comment '祖级列表',
  dept_name     varchar(30)   default ''                 comment '部门名称',
  order_num     int           default 0                  comment '显示顺序',
  leader        varchar(20)   default null               comment '负责人',
  phone         varchar(11)   default null               comment '联系电话',
  email         varchar(50)   default null               comment '邮箱',
  status        char(1)       default '0'                comment '部门状态（0正常 1停用）',
  del_flag      char(1)       default '0'                comment '删除标志（0代表存在 2代表删除）',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (dept_id)
) engine=innodb auto_increment=200 comment = '部门表';

-- ----------------------------
-- 2. 用户表
-- ----------------------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  user_id       bigint        not null auto_increment    comment '用户ID',
  dept_id       bigint        default null               comment '部门ID',
  user_name     varchar(30)   not null                   comment '用户账号',
  nick_name     varchar(30)   not null                   comment '用户昵称',
  email         varchar(50)   default ''                 comment '用户邮箱',
  phonenumber   varchar(11)   default ''                 comment '手机号码',
  sex           char(1)       default '0'                comment '用户性别（0男 1女 2未知）',
  avatar        varchar(100)  default ''                 comment '头像地址',
  password      varchar(100)  default ''                 comment '密码（BCrypt）',
  status        char(1)       default '0'                comment '帐号状态（0正常 1停用）',
  del_flag      char(1)       default '0'                comment '删除标志（0代表存在 2代表删除）',
  login_ip      varchar(128)  default ''                 comment '最后登录IP',
  login_date    datetime                                 comment '最后登录时间',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (user_id)
) engine=innodb auto_increment=100 comment = '用户信息表';

-- ----------------------------
-- 3. 角色表
-- ----------------------------
DROP TABLE IF EXISTS sys_role;
CREATE TABLE sys_role (
  role_id              bigint        not null auto_increment    comment '角色ID',
  role_name            varchar(30)   not null                   comment '角色名称',
  role_key             varchar(100)  not null                   comment '角色权限字符串',
  role_sort            int           not null                   comment '显示顺序',
  data_scope           char(1)       default '1'                comment '数据范围（1全部数据 2自定义数据 3本部门数据 4本部门及以下数据 5仅本人数据）',
  menu_check_strictly  tinyint(1)    default 1                  comment '菜单树选择项是否关联显示',
  dept_check_strictly  tinyint(1)    default 1                  comment '部门树选择项是否关联显示',
  status               char(1)       not null                   comment '角色状态（0正常 1停用）',
  del_flag             char(1)       default '0'                comment '删除标志（0代表存在 2代表删除）',
  create_by            varchar(64)   default ''                 comment '创建者',
  create_time          datetime                                 comment '创建时间',
  update_by            varchar(64)   default ''                 comment '更新者',
  update_time          datetime                                 comment '更新时间',
  remark               varchar(500)  default null               comment '备注',
  primary key (role_id)
) engine=innodb auto_increment=100 comment = '角色信息表';

-- ----------------------------
-- 4. 菜单权限表
-- ----------------------------
DROP TABLE IF EXISTS sys_menu;
CREATE TABLE sys_menu (
  menu_id       bigint        not null auto_increment    comment '菜单ID',
  menu_name     varchar(50)   not null                   comment '菜单名称',
  parent_id     bigint        default 0                  comment '父菜单ID',
  order_num     int           default 0                  comment '显示顺序',
  path          varchar(200)  default ''                 comment '路由地址',
  component     varchar(255)  default null               comment '组件路径',
  query         varchar(255)  default null               comment '路由参数',
  route_name    varchar(50)   default ''                 comment '路由名称',
  is_frame      char(1)       default '1'                comment '是否外链（0是 1否）',
  is_cache      char(1)       default '0'                comment '是否缓存（0缓存 1不缓存）',
  menu_type     char(1)       default ''                 comment '菜单类型（M目录 C菜单 F按钮）',
  visible       char(1)       default '0'                comment '菜单状态（0显示 1隐藏）',
  status        char(1)       default '0'                comment '菜单状态（0正常 1停用）',
  perms         varchar(100)  default null               comment '权限标识',
  icon          varchar(100)  default '#'                comment '菜单图标',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default ''                 comment '备注',
  primary key (menu_id)
) engine=innodb auto_increment=2000 comment = '菜单权限表';

-- ----------------------------
-- 5. 岗位信息表
-- ----------------------------
DROP TABLE IF EXISTS sys_post;
CREATE TABLE sys_post (
  post_id       bigint        not null auto_increment    comment '岗位ID',
  post_code     varchar(64)   not null                   comment '岗位编码',
  post_name     varchar(50)   not null                   comment '岗位名称',
  post_sort     int           not null                   comment '显示顺序',
  status        char(1)       not null                   comment '状态（0正常 1停用）',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (post_id)
) engine=innodb auto_increment=5 comment = '岗位信息表';

-- ----------------------------
-- 6. 用户和角色关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_role;
CREATE TABLE sys_user_role (
  user_id   bigint not null comment '用户ID',
  role_id   bigint not null comment '角色ID',
  primary key (user_id, role_id)
) engine=innodb comment = '用户和角色关联表';

-- ----------------------------
-- 7. 用户与岗位关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_post;
CREATE TABLE sys_user_post (
  user_id   bigint not null comment '用户ID',
  post_id   bigint not null comment '岗位ID',
  primary key (user_id, post_id)
) engine=innodb comment = '用户与岗位关联表';

-- ----------------------------
-- 8. 角色和菜单关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_role_menu;
CREATE TABLE sys_role_menu (
  role_id   bigint not null comment '角色ID',
  menu_id   bigint not null comment '菜单ID',
  primary key (role_id, menu_id)
) engine=innodb comment = '角色和菜单关联表';

-- ----------------------------
-- 9. 角色和部门关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_role_dept;
CREATE TABLE sys_role_dept (
  role_id   bigint not null comment '角色ID',
  dept_id   bigint not null comment '部门ID',
  primary key (role_id, dept_id)
) engine=innodb comment = '角色和部门关联表';

-- ----------------------------
-- 10. 字典类型表
-- ----------------------------
DROP TABLE IF EXISTS sys_dict_type;
CREATE TABLE sys_dict_type (
  dict_id       bigint        not null auto_increment    comment '字典主键',
  dict_name     varchar(100)  default ''                 comment '字典名称',
  dict_type     varchar(100)  default ''                 comment '字典类型',
  status        char(1)       default '0'                comment '状态（0正常 1停用）',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (dict_id),
  unique (dict_type)
) engine=innodb auto_increment=100 comment = '字典类型表';

-- ----------------------------
-- 11. 字典数据表
-- ----------------------------
DROP TABLE IF EXISTS sys_dict_data;
CREATE TABLE sys_dict_data (
  dict_code     bigint        not null auto_increment    comment '字典编码',
  dict_sort     int           default 0                  comment '字典排序',
  dict_label    varchar(100)  default ''                 comment '字典标签',
  dict_value    varchar(100)  default ''                 comment '字典键值',
  dict_type     varchar(100)  default ''                 comment '字典类型',
  css_class     varchar(100)  default null               comment '样式属性（其他样式扩展）',
  list_class    varchar(100)  default null               comment '表格回显样式',
  is_default    char(1)       default 'N'                comment '是否默认（Y是 N否）',
  status        char(1)       default '0'                comment '状态（0正常 1停用）',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (dict_code)
) engine=innodb auto_increment=100 comment = '字典数据表';

-- ----------------------------
-- 12. 参数配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_config;
CREATE TABLE sys_config (
  config_id     bigint        not null auto_increment    comment '参数主键',
  config_name   varchar(100)  default ''                 comment '参数名称',
  config_key    varchar(100)  default ''                 comment '参数键名',
  config_value  varchar(500)  default ''                 comment '参数键值',
  config_type   char(1)       default 'N'                comment '系统内置（Y是 N否）',
  create_by     varchar(64)   default ''                 comment '创建者',
  create_time   datetime                                 comment '创建时间',
  update_by     varchar(64)   default ''                 comment '更新者',
  update_time   datetime                                 comment '更新时间',
  remark        varchar(500)  default null               comment '备注',
  primary key (config_id)
) engine=innodb auto_increment=100 comment = '参数配置表';

-- ----------------------------
-- 13. 通知公告表
-- ----------------------------
DROP TABLE IF EXISTS sys_notice;
CREATE TABLE sys_notice (
  notice_id       bigint        not null auto_increment  comment '公告ID',
  notice_title    varchar(50)   not null                 comment '公告标题',
  notice_type     char(1)       not null                 comment '公告类型（1通知 2公告）',
  notice_content  longtext      default null             comment '公告内容',
  status          char(1)       default '0'              comment '公告状态（0正常 1关闭）',
  create_by       varchar(64)   default ''               comment '创建者',
  create_time     datetime                               comment '创建时间',
  update_by       varchar(64)   default ''               comment '更新者',
  update_time     datetime                               comment '更新时间',
  remark          varchar(500)  default null             comment '备注',
  primary key (notice_id)
) engine=innodb auto_increment=10 comment = '通知公告表';

-- ----------------------------
-- 14. 操作日志记录
-- ----------------------------
DROP TABLE IF EXISTS sys_oper_log;
CREATE TABLE sys_oper_log (
  oper_id         bigint        not null auto_increment  comment '日志主键',
  title           varchar(50)   default ''               comment '模块标题',
  business_type   int           default 0                comment '业务类型（0其它 1新增 2修改 3删除 4授权 5导出 6导入 7强退 8生成代码 9清空数据）',
  method          varchar(200)  default ''               comment '方法名称',
  request_method  varchar(10)   default ''               comment '请求方式',
  operator_type   int           default 0                comment '操作类别（0其它 1后台用户 2手机端用户）',
  oper_name       varchar(50)   default ''               comment '操作人员',
  dept_name       varchar(50)   default ''               comment '部门名称',
  oper_url        varchar(255)  default ''               comment '请求URL',
  oper_ip         varchar(128)  default ''               comment '主机地址',
  oper_location   varchar(255)  default ''               comment '操作地点',
  oper_param      varchar(2000) default ''               comment '请求参数',
  json_result     varchar(2000) default ''               comment '返回参数',
  status          int           default 0                comment '操作状态（0正常 1异常）',
  error_msg       varchar(2000) default ''               comment '错误消息',
  oper_time       datetime                               comment '操作时间',
  cost_time       bigint        default 0                comment '消耗时间（毫秒）',
  primary key (oper_id),
  key idx_sys_oper_log_bt (business_type),
  key idx_sys_oper_log_s (status),
  key idx_sys_oper_log_ot (oper_time)
) engine=innodb comment = '操作日志记录';

-- ----------------------------
-- 15. 系统访问记录
-- ----------------------------
DROP TABLE IF EXISTS sys_logininfor;
CREATE TABLE sys_logininfor (
  info_id         bigint        not null auto_increment  comment '访问ID',
  user_name       varchar(50)   default ''               comment '用户账号',
  ipaddr          varchar(128)  default ''               comment '登录IP地址',
  login_location  varchar(255)  default ''               comment '登录地点',
  browser         varchar(50)   default ''               comment '浏览器类型',
  os              varchar(50)   default ''               comment '操作系统',
  status          char(1)       default '0'              comment '登录状态（0成功 1失败）',
  msg             varchar(255)  default ''               comment '提示消息',
  login_time      datetime                               comment '访问时间',
  primary key (info_id),
  key idx_sys_logininfor_s (status),
  key idx_sys_logininfor_lt (login_time)
) engine=innodb comment = '系统访问记录';

-- ----------------------------
-- 16. 定时任务调度表
-- ----------------------------
DROP TABLE IF EXISTS sys_job;
CREATE TABLE sys_job (
  job_id          bigint        not null auto_increment  comment '任务ID',
  job_name        varchar(64)   default ''               comment '任务名称',
  job_group       varchar(64)   default 'DEFAULT'        comment '任务组名',
  invoke_target   varchar(500)  not null                 comment '调用目标字符串',
  cron_expression varchar(255)  default ''               comment 'cron执行表达式',
  misfire_policy  varchar(20)   default '3'              comment '计划执行错误策略（1立即执行 2执行一次 3放弃执行）',
  concurrent      char(1)       default '1'              comment '是否并发执行（0允许 1禁止）',
  status          char(1)       default '1'              comment '状态（0正常 1暂停）',
  create_by       varchar(64)   default ''               comment '创建者',
  create_time     datetime                               comment '创建时间',
  update_by       varchar(64)   default ''               comment '更新者',
  update_time     datetime                               comment '更新时间',
  remark          varchar(500)  default ''               comment '备注信息',
  primary key (job_id),
  unique key uk_sys_job (job_name, job_group)
) engine=innodb auto_increment=100 comment = '定时任务调度表';

-- ----------------------------
-- 17. 定时任务调度日志表
-- ----------------------------
DROP TABLE IF EXISTS sys_job_log;
CREATE TABLE sys_job_log (
  job_log_id      bigint        not null auto_increment  comment '任务日志ID',
  job_name        varchar(64)   not null                 comment '任务名称',
  job_group       varchar(64)   not null                 comment '任务组名',
  invoke_target   varchar(500)  not null                 comment '调用目标字符串',
  job_message     varchar(500)  default null             comment '日志信息',
  status          char(1)       default '0'              comment '执行状态（0正常 1失败）',
  exception_info  varchar(2000) default ''               comment '异常信息',
  create_by       varchar(64)   default ''               comment '创建者',
  create_time     datetime                               comment '创建时间',
  update_by       varchar(64)   default ''               comment '更新者',
  update_time     datetime                               comment '更新时间',
  remark          varchar(500)  default null             comment '备注',
  primary key (job_log_id)
) engine=innodb comment = '定时任务调度日志表';

-- ----------------------------
-- 18. 代码生成业务表
-- ----------------------------
DROP TABLE IF EXISTS gen_table;
CREATE TABLE gen_table (
  table_id          bigint        not null auto_increment  comment '编号',
  table_name        varchar(200)  default ''               comment '表名称',
  table_comment     varchar(500)  default ''               comment '表描述',
  sub_table_name    varchar(64)   default null             comment '关联子表的表名',
  sub_table_fk_name varchar(64)   default null             comment '子表关联的外键名',
  class_name        varchar(100)  default ''               comment '实体类名称',
  tpl_category      varchar(200)  default 'crud'           comment '使用的模板（crud单表操作 tree树表操作 sub主子表操作）',
  tpl_web_type      varchar(30)   default 'element-plus'   comment '前端模板类型',
  package_name      varchar(100)  default ''               comment '生成包路径',
  module_name       varchar(30)   default ''               comment '生成模块名',
  business_name     varchar(30)   default ''               comment '生成业务名',
  function_name     varchar(50)   default ''               comment '生成功能名',
  function_author   varchar(50)   default ''               comment '生成作者',
  gen_type          char(1)       default '0'              comment '生成代码方式（0zip压缩包 1自定义路径）',
  gen_path          varchar(200)  default '/'              comment '生成路径（不填默认项目路径）',
  create_by         varchar(64)   default ''               comment '创建者',
  create_time       datetime                               comment '创建时间',
  update_by         varchar(64)   default ''               comment '更新者',
  update_time       datetime                               comment '更新时间',
  remark            varchar(500)  default null             comment '备注',
  primary key (table_id)
) engine=innodb auto_increment=100 comment = '代码生成业务表';

-- ----------------------------
-- 19. 代码生成业务表字段
-- ----------------------------
DROP TABLE IF EXISTS gen_table_column;
CREATE TABLE gen_table_column (
  column_id       bigint        not null auto_increment  comment '编号',
  table_id        bigint        default null             comment '归属表编号',
  column_name     varchar(200)  default null             comment '列名称',
  column_comment  varchar(500)  default null             comment '列描述',
  column_type     varchar(100)  default null             comment '列类型',
  java_type       varchar(500)  default null             comment 'JAVA类型',
  java_field      varchar(200)  default null             comment 'JAVA字段名',
  is_pk           char(1)       default null             comment '是否主键（1是）',
  is_increment    char(1)       default null             comment '是否自增（1是）',
  is_required     char(1)       default null             comment '是否必填（1是）',
  is_insert       char(1)       default null             comment '是否为插入字段（1是）',
  is_edit         char(1)       default null             comment '是否编辑字段（1是）',
  is_list         char(1)       default null             comment '是否列表字段（1是）',
  is_query        char(1)       default null             comment '是否查询字段（1是）',
  query_type      varchar(200)  default 'EQ'             comment '查询方式（等于、不等于、大于、小于、范围）',
  html_type       varchar(200)  default null             comment '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）',
  dict_type       varchar(200)  default ''               comment '字典类型',
  sort            bigint        default null             comment '显示排序',
  create_by       varchar(64)   default ''               comment '创建者',
  create_time     datetime                               comment '创建时间',
  update_by       varchar(64)   default ''               comment '更新者',
  update_time     datetime                               comment '更新时间',
  remark          varchar(500)  default null             comment '备注',
  primary key (column_id)
) engine=innodb comment = '代码生成业务表字段';

-- ----------------------------
-- 初始化-部门数据
-- ----------------------------
insert into sys_dept values (100, 0, '0', '仓鼠科技', 0, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (101, 100, '0,100', '深圳总公司', 1, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (102, 100, '0,100', '长沙分公司', 2, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (103, 101, '0,100,101', '研发部门', 1, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (104, 101, '0,100,101', '市场部门', 2, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (105, 101, '0,100,101', '测试部门', 3, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (106, 101, '0,100,101', '财务部门', 4, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (107, 101, '0,100,101', '运维部门', 5, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (108, 102, '0,100,102', '市场部门', 1, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);
insert into sys_dept values (109, 102, '0,100,102', '财务部门', 2, '仓鼠', '15888888888', 'cangshu@qq.com', '0', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 初始化-用户数据（密码统一为 admin123 的 BCrypt 哈希）
-- ----------------------------
insert into sys_user values (1, 103, 'admin', '仓鼠', 'admin@cangshu.com', '15888888888', '1', '', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '127.0.0.1', sysdate(), 'admin', sysdate(), '', null, '系统管理员');
insert into sys_user values (2, 105, 'test', '仓鼠', 'test@cangshu.com', '15666666666', '1', '', '$2a$10$7JB720yubVSZvUI0rEqK/.VqGOZTH.ulu33dHOiBE8ByOhJIrdAu2', '0', '0', '127.0.0.1', sysdate(), 'admin', sysdate(), '', null, '测试员');

-- ----------------------------
-- 初始化-角色数据
-- ----------------------------
insert into sys_role values (1, '超级管理员', 'admin', 1, '1', 1, 1, '0', '0', 'admin', sysdate(), '', null, '超级管理员');
insert into sys_role values (2, '普通角色', 'common', 2, '5', 1, 1, '0', '0', 'admin', sysdate(), '', null, '普通角色');

-- ----------------------------
-- 初始化-菜单数据
-- 目录：1 系统管理 / 2 系统监控 / 3 系统工具 / 108 日志管理
-- ----------------------------
insert into sys_menu values (1, '系统管理', 0, 1, 'system', null, '', 'System', 1, 0, 'M', '0', '0', '', 'Setting', 'admin', sysdate(), '', null, '系统管理目录');
insert into sys_menu values (2, '系统监控', 0, 2, 'monitor', null, '', 'Monitor', 1, 0, 'M', '0', '0', '', 'Monitor', 'admin', sysdate(), '', null, '系统监控目录');
insert into sys_menu values (3, '系统工具', 0, 3, 'tool', null, '', 'Tools', 1, 0, 'M', '0', '0', '', 'Tools', 'admin', sysdate(), '', null, '系统工具目录');
insert into sys_menu values (100, '用户管理', 1, 1, 'user', 'system/user/index', '', 'User', 1, 0, 'C', '0', '0', 'system:user:list', 'User', 'admin', sysdate(), '', null, '用户管理菜单');
insert into sys_menu values (101, '角色管理', 1, 2, 'role', 'system/role/index', '', 'Role', 1, 0, 'C', '0', '0', 'system:role:list', 'UserFilled', 'admin', sysdate(), '', null, '角色管理菜单');
insert into sys_menu values (102, '菜单管理', 1, 3, 'menu', 'system/menu/index', '', 'Menu', 1, 0, 'C', '0', '0', 'system:menu:list', 'Menu', 'admin', sysdate(), '', null, '菜单管理菜单');
insert into sys_menu values (103, '部门管理', 1, 4, 'dept', 'system/dept/index', '', 'Dept', 1, 0, 'C', '0', '0', 'system:dept:list', 'OfficeBuilding', 'admin', sysdate(), '', null, '部门管理菜单');
insert into sys_menu values (104, '岗位管理', 1, 5, 'post', 'system/post/index', '', 'Post', 1, 0, 'C', '0', '0', 'system:post:list', 'Postcard', 'admin', sysdate(), '', null, '岗位管理菜单');
insert into sys_menu values (105, '字典管理', 1, 6, 'dict', 'system/dict/index', '', 'Dict', 1, 0, 'C', '0', '0', 'system:dict:list', 'Collection', 'admin', sysdate(), '', null, '字典管理菜单');
insert into sys_menu values (106, '参数设置', 1, 7, 'config', 'system/config/index', '', 'Config', 1, 0, 'C', '0', '0', 'system:config:list', 'Edit', 'admin', sysdate(), '', null, '参数设置菜单');
insert into sys_menu values (107, '通知公告', 1, 8, 'notice', 'system/notice/index', '', 'Notice', 1, 0, 'C', '0', '0', 'system:notice:list', 'Bell', 'admin', sysdate(), '', null, '通知公告菜单');
insert into sys_menu values (108, '日志管理', 2, 4, 'log', null, '', 'Log', 1, 0, 'M', '0', '0', '', 'Document', 'admin', sysdate(), '', null, '日志管理目录');
insert into sys_menu values (109, '在线用户', 2, 1, 'online', 'monitor/online/index', '', 'Online', 1, 0, 'C', '0', '0', 'monitor:online:list', 'Position', 'admin', sysdate(), '', null, '在线用户菜单');
insert into sys_menu values (110, '定时任务', 2, 2, 'job', 'monitor/job/index', '', 'Job', 1, 0, 'C', '0', '0', 'monitor:job:list', 'Clock', 'admin', sysdate(), '', null, '定时任务菜单');
insert into sys_menu values (111, '服务监控', 2, 3, 'server', 'monitor/server/index', '', 'Server', 1, 0, 'C', '0', '0', 'monitor:server:list', 'Cpu', 'admin', sysdate(), '', null, '服务监控菜单');
insert into sys_menu values (112, '代码生成', 3, 1, 'gen', 'tool/gen/index', '', 'Gen', 1, 0, 'C', '0', '0', 'tool:gen:list', 'DocumentCopy', 'admin', sysdate(), '', null, '代码生成菜单');
insert into sys_menu values (500, '操作日志', 108, 1, 'operlog', 'monitor/operlog/index', '', 'Operlog', 1, 0, 'C', '0', '0', 'monitor:operlog:list', 'Document', 'admin', sysdate(), '', null, '操作日志菜单');
insert into sys_menu values (501, '登录日志', 108, 2, 'logininfor', 'monitor/logininfor/index', '', 'Logininfor', 1, 0, 'C', '0', '0', 'monitor:logininfor:list', 'Key', 'admin', sysdate(), '', null, '登录日志菜单');

-- 用户管理按钮
insert into sys_menu values (1001, '用户查询', 100, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1002, '用户新增', 100, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1003, '用户修改', 100, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1004, '用户删除', 100, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1005, '用户导出', 100, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:export', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1006, '用户导入', 100, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:import', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1007, '重置密码', 100, 7, '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:resetPwd', '#', 'admin', sysdate(), '', null, '');
-- 角色管理按钮
insert into sys_menu values (1008, '角色查询', 101, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1009, '角色新增', 101, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1010, '角色修改', 101, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1011, '角色删除', 101, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1012, '角色导出', 101, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:export', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1013, '分配用户', 101, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:edit', '#', 'admin', sysdate(), '', null, '');
-- 菜单管理按钮
insert into sys_menu values (1014, '菜单查询', 102, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1015, '菜单新增', 102, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1016, '菜单修改', 102, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1017, '菜单删除', 102, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:remove', '#', 'admin', sysdate(), '', null, '');
-- 部门管理按钮
insert into sys_menu values (1018, '部门查询', 103, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1019, '部门新增', 103, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1020, '部门修改', 103, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1021, '部门删除', 103, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:remove', '#', 'admin', sysdate(), '', null, '');
-- 岗位管理按钮
insert into sys_menu values (1022, '岗位查询', 104, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1023, '岗位新增', 104, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1024, '岗位修改', 104, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1025, '岗位删除', 104, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1026, '岗位导出', 104, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:export', '#', 'admin', sysdate(), '', null, '');
-- 字典管理按钮
insert into sys_menu values (1027, '字典查询', 105, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1028, '字典新增', 105, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1029, '字典修改', 105, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1030, '字典删除', 105, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1031, '字典导出', 105, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:export', '#', 'admin', sysdate(), '', null, '');
-- 参数设置按钮
insert into sys_menu values (1032, '参数查询', 106, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:config:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1033, '参数新增', 106, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:config:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1034, '参数修改', 106, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:config:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1035, '参数删除', 106, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:config:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1036, '参数导出', 106, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'system:config:export', '#', 'admin', sysdate(), '', null, '');
-- 通知公告按钮
insert into sys_menu values (1037, '公告查询', 107, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1038, '公告新增', 107, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1039, '公告修改', 107, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1040, '公告删除', 107, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:remove', '#', 'admin', sysdate(), '', null, '');
-- 操作日志按钮
insert into sys_menu values (1041, '操作查询', 500, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1042, '操作删除', 500, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1043, '日志导出', 500, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:operlog:export', '#', 'admin', sysdate(), '', null, '');
-- 登录日志按钮
insert into sys_menu values (1044, '登录删除', 501, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1045, '日志导出', 501, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:export', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1046, '账户解锁', 501, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:logininfor:unlock', '#', 'admin', sysdate(), '', null, '');
-- 在线用户按钮
insert into sys_menu values (1047, '强退用户', 109, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:online:forceLogout', '#', 'admin', sysdate(), '', null, '');
-- 定时任务按钮
insert into sys_menu values (1048, '任务查询', 110, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1049, '任务新增', 110, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:add', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1050, '任务修改', 110, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1051, '任务删除', 110, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1052, '任务导出', 110, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:export', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1053, '状态修改', 110, 6, '', '', '', '', 1, 0, 'F', '0', '0', 'monitor:job:changeStatus', '#', 'admin', sysdate(), '', null, '');
-- 代码生成按钮
insert into sys_menu values (1054, '生成查询', 112, 1, '', '', '', '', 1, 0, 'F', '0', '0', 'tool:gen:query', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1055, '生成修改', 112, 2, '', '', '', '', 1, 0, 'F', '0', '0', 'tool:gen:edit', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1056, '生成删除', 112, 3, '', '', '', '', 1, 0, 'F', '0', '0', 'tool:gen:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1057, '导入代码', 112, 4, '', '', '', '', 1, 0, 'F', '0', '0', 'tool:gen:import', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values (1058, '生成代码', 112, 5, '', '', '', '', 1, 0, 'F', '0', '0', 'tool:gen:code', '#', 'admin', sysdate(), '', null, '');

-- ----------------------------
-- 初始化-角色与菜单关联（超级管理员不做关联，由后端直接放行）
-- ----------------------------
insert into sys_role_menu values (2, 1);
insert into sys_role_menu values (2, 100);
insert into sys_role_menu values (2, 101);
insert into sys_role_menu values (2, 1001);
insert into sys_role_menu values (2, 1008);

-- ----------------------------
-- 初始化-用户与角色关联
-- ----------------------------
insert into sys_user_role values (1, 1);
insert into sys_user_role values (2, 2);

-- ----------------------------
-- 初始化-岗位数据
-- ----------------------------
insert into sys_post values (1, 'ceo', '董事长', 1, '0', 'admin', sysdate(), '', null, '');
insert into sys_post values (2, 'se', '项目经理', 2, '0', 'admin', sysdate(), '', null, '');
insert into sys_post values (3, 'hr', '人力资源', 3, '0', 'admin', sysdate(), '', null, '');
insert into sys_post values (4, 'user', '普通员工', 4, '0', 'admin', sysdate(), '', null, '');

-- ----------------------------
-- 初始化-用户与岗位关联
-- ----------------------------
insert into sys_user_post values (1, 1);
insert into sys_user_post values (2, 4);

-- ----------------------------
-- 初始化-字典类型数据
-- ----------------------------
insert into sys_dict_type values (1, '用户性别', 'sys_user_sex', '0', 'admin', sysdate(), '', null, '用户性别列表');
insert into sys_dict_type values (2, '菜单状态', 'sys_show_hide', '0', 'admin', sysdate(), '', null, '菜单显示隐藏列表');
insert into sys_dict_type values (3, '系统开关', 'sys_normal_disable', '0', 'admin', sysdate(), '', null, '系统开关列表');
insert into sys_dict_type values (4, '任务状态', 'sys_job_status', '0', 'admin', sysdate(), '', null, '任务状态列表');
insert into sys_dict_type values (5, '任务分组', 'sys_job_group', '0', 'admin', sysdate(), '', null, '任务分组列表');
insert into sys_dict_type values (6, '系统是否', 'sys_yes_no', '0', 'admin', sysdate(), '', null, '系统是否列表');
insert into sys_dict_type values (7, '通知类型', 'sys_notice_type', '0', 'admin', sysdate(), '', null, '通知类型列表');
insert into sys_dict_type values (8, '通知状态', 'sys_notice_status', '0', 'admin', sysdate(), '', null, '通知状态列表');
insert into sys_dict_type values (9, '操作类型', 'sys_oper_type', '0', 'admin', sysdate(), '', null, '操作类型列表');
insert into sys_dict_type values (10, '系统状态', 'sys_common_status', '0', 'admin', sysdate(), '', null, '登录状态列表');
insert into sys_dict_type values (11, '数据范围', 'sys_data_scope', '0', 'admin', sysdate(), '', null, '数据范围列表');

-- ----------------------------
-- 初始化-字典数据
-- ----------------------------
insert into sys_dict_data values (1, 1, '男', '0', 'sys_user_sex', '', '', 'Y', '0', 'admin', sysdate(), '', null, '性别男');
insert into sys_dict_data values (2, 2, '女', '1', 'sys_user_sex', '', '', 'N', '0', 'admin', sysdate(), '', null, '性别女');
insert into sys_dict_data values (3, 3, '未知', '2', 'sys_user_sex', '', '', 'N', '0', 'admin', sysdate(), '', null, '性别未知');
insert into sys_dict_data values (4, 1, '显示', '0', 'sys_show_hide', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '显示菜单');
insert into sys_dict_data values (5, 2, '隐藏', '1', 'sys_show_hide', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '隐藏菜单');
insert into sys_dict_data values (6, 1, '正常', '0', 'sys_normal_disable', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '正常状态');
insert into sys_dict_data values (7, 2, '停用', '1', 'sys_normal_disable', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '停用状态');
insert into sys_dict_data values (8, 1, '正常', '0', 'sys_job_status', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '正常状态');
insert into sys_dict_data values (9, 2, '暂停', '1', 'sys_job_status', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '停用状态');
insert into sys_dict_data values (10, 1, '默认', 'DEFAULT', 'sys_job_group', '', '', 'Y', '0', 'admin', sysdate(), '', null, '默认分组');
insert into sys_dict_data values (11, 2, '系统', 'SYSTEM', 'sys_job_group', '', '', 'N', '0', 'admin', sysdate(), '', null, '系统分组');
insert into sys_dict_data values (12, 3, '其它', 'OTHER', 'sys_job_group', '', '', 'N', '0', 'admin', sysdate(), '', null, '其它分组');
insert into sys_dict_data values (13, 1, '是', 'Y', 'sys_yes_no', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '系统默认是');
insert into sys_dict_data values (14, 2, '否', 'N', 'sys_yes_no', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '系统默认否');
insert into sys_dict_data values (15, 1, '通知', '1', 'sys_notice_type', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '通知');
insert into sys_dict_data values (16, 2, '公告', '2', 'sys_notice_type', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '公告');
insert into sys_dict_data values (17, 1, '正常', '0', 'sys_notice_status', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '正常状态');
insert into sys_dict_data values (18, 2, '关闭', '1', 'sys_notice_status', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '关闭状态');
insert into sys_dict_data values (19, 1, '其它', '0', 'sys_oper_type', '', 'info', 'Y', '0', 'admin', sysdate(), '', null, '其它操作');
insert into sys_dict_data values (20, 2, '新增', '1', 'sys_oper_type', '', 'info', 'N', '0', 'admin', sysdate(), '', null, '新增操作');
insert into sys_dict_data values (21, 3, '修改', '2', 'sys_oper_type', '', 'info', 'N', '0', 'admin', sysdate(), '', null, '修改操作');
insert into sys_dict_data values (22, 4, '删除', '3', 'sys_oper_type', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '删除操作');
insert into sys_dict_data values (23, 5, '授权', '4', 'sys_oper_type', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '授权操作');
insert into sys_dict_data values (24, 6, '导出', '5', 'sys_oper_type', '', 'warning', 'N', '0', 'admin', sysdate(), '', null, '导出操作');
insert into sys_dict_data values (25, 7, '导入', '6', 'sys_oper_type', '', 'warning', 'N', '0', 'admin', sysdate(), '', null, '导入操作');
insert into sys_dict_data values (26, 8, '强退', '7', 'sys_oper_type', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '强退操作');
insert into sys_dict_data values (27, 9, '生成代码', '8', 'sys_oper_type', '', 'warning', 'N', '0', 'admin', sysdate(), '', null, '生成操作');
insert into sys_dict_data values (28, 10, '清空数据', '9', 'sys_oper_type', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '清空操作');
insert into sys_dict_data values (29, 1, '成功', '0', 'sys_common_status', '', 'primary', 'Y', '0', 'admin', sysdate(), '', null, '正常状态');
insert into sys_dict_data values (30, 2, '失败', '1', 'sys_common_status', '', 'danger', 'N', '0', 'admin', sysdate(), '', null, '停用状态');
insert into sys_dict_data values (31, 1, '全部数据权限', '1', 'sys_data_scope', '', '', 'Y', '0', 'admin', sysdate(), '', null, '全部数据权限');
insert into sys_dict_data values (32, 2, '自定义数据权限', '2', 'sys_data_scope', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '自定义数据权限');
insert into sys_dict_data values (33, 3, '本部门数据权限', '3', 'sys_data_scope', '', '', 'N', '0', 'admin', sysdate(), '', null, '本部门数据权限');
insert into sys_dict_data values (34, 4, '本部门及以下数据权限', '4', 'sys_data_scope', '', '', 'N', '0', 'admin', sysdate(), '', null, '本部门及以下数据权限');
insert into sys_dict_data values (35, 5, '仅本人数据权限', '5', 'sys_data_scope', '', 'info', 'N', '0', 'admin', sysdate(), '', null, '仅本人数据权限');

-- ----------------------------
-- 初始化-参数配置数据
-- ----------------------------
insert into sys_config values (1, '账号自助-验证码开关', 'sys.account.captchaEnabled', 'true', 'Y', 'admin', sysdate(), '', null, '是否开启验证码功能（true开启 false关闭）');
insert into sys_config values (2, '账号自助-密码错误次数限制', 'sys.account.maxRetryCount', '5', 'Y', 'admin', sysdate(), '', null, '密码连续错误超过该次数后账号将被锁定');
insert into sys_config values (3, '账号自助-账号锁定时间', 'sys.account.lockTime', '10', 'Y', 'admin', sysdate(), '', null, '账号锁定时间（单位：分钟）');
insert into sys_config values (4, '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 'admin', sysdate(), '', null, '新增用户时的默认密码');

-- ----------------------------
-- 初始化-通知公告数据
-- ----------------------------
insert into sys_notice values (1, '仓鼠 AI 管理系统正式上线', '2', '<p>仓鼠 AI 管理系统（cangshu-ai）正式上线，基于 JDK 25 + Spring Boot 4 + MyBatis-Flex + Vue 3 构建。</p>', '0', 'admin', sysdate(), '', null, '公告');
insert into sys_notice values (2, '本周版本更新说明', '1', '<p>1. 完成用户 / 角色 / 菜单 / 部门 / 岗位 / 字典 / 参数管理；<br>2. 支持下单定时任务、代码生成器；<br>3. 新增服务监控与在线用户管理。</p>', '0', 'admin', sysdate(), '', null, '通知');

-- ----------------------------
-- 初始化-定时任务调度数据（默认暂停状态）
-- ----------------------------
insert into sys_job values (100, '仓鼠默认（无参）', 'DEFAULT', 'sampleTask.run()', '0/10 * * * * ?', '3', '1', '1', 'admin', sysdate(), '', null, '');
insert into sys_job values (101, '仓鼠默认（字符串参数）', 'DEFAULT', 'sampleTask.run(''cangshu'')', '0/20 * * * * ?', '3', '1', '1', 'admin', sysdate(), '', null, '');
insert into sys_job values (102, '仓鼠默认（多参数）', 'DEFAULT', 'sampleTask.runMultiple(''cangshu'', true, 2000L, 5.0)', '0/30 * * * * ?', '3', '1', '1', 'admin', sysdate(), '', null, '');


-- ----------------------------
-- AI 模块表（ai_vendor / ai_model / ai_api_key / ai_call_log / ai_conversation / ai_message）
-- 已迁至同目录 03-ai.sql，按模块归位；执行顺序 01 -> 02 -> 03
-- ----------------------------

SET FOREIGN_KEY_CHECKS = 1;