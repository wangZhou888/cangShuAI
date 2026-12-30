package com.cangshu.common.constant;

/**
 * 通用常量。
 */
public interface Constants {

    /** 系统管理员用户 ID */
    Long ADMIN_USER_ID = 1L;

    /** 通用（是/否） */
    String YES = "Y";
    String NO = "N";

    /** 删除标志：0 存在 / 2 删除 */
    String DEL_FLAG_NORMAL = "0";
    String DEL_FLAG_DELETED = "2";

    /** 状态：0 正常 / 1 停用 */
    String STATUS_NORMAL = "0";
    String STATUS_DISABLE = "1";

    /** 任务执行结果：0 成功 / 1 失败 */
    String SCHEDULE_SUCCESS = "0";
    String SCHEDULE_FAIL = "1";

    /** 登录状态：0 成功 / 1 失败 */
    String LOGIN_SUCCESS = "0";
    String LOGIN_FAIL = "1";

    /** 用户类型：00 系统用户 / 01 门户用户 */
    String USER_TYPE_SYS = "00";
    String USER_TYPE_APP = "01";

    /** 菜单类型：M 目录 / C 菜单 / F 按钮 */
    String MENU_TYPE_DIR = "M";
    String MENU_TYPE_MENU = "C";
    String MENU_TYPE_BUTTON = "F";

    /** 路由框架组件 */
    String LAYOUT = "Layout";
    String PARENT_VIEW = "ParentView";
    String INNER_LINK = "InnerLink";

    /** 是否缓存：0 缓存 / 1 不缓存 */
    String NO_CACHE = "1";

    /** 令牌相关 */
    String TOKEN_HEADER = "Authorization";
    String TOKEN_PREFIX = "Bearer ";
    String LOGIN_USER_KEY = "login_user_key";

    /** 顶部导航标识 */
    String TOP_NAV = "1";

    /** 上传资源前缀 */
    String RESOURCE_PREFIX = "/profile";

    /** 验证码有效期（秒） */
    long CAPTCHA_EXPIRATION = 120;

    /** 允许定时任务反射调用的目标包（白名单） */
    String[] JOB_WHITELIST_STR = {"com.cangshu.quartz.task"};

    /** 定时任务反射调用禁止的包/类（黑名单） */
    String[] JOB_ERROR_STR = {
            "java.net.URL",
            "javax.naming.InitialContext",
            "org.yaml.snakeyaml",
            "org.springframework",
            "org.apache",
            "com.cangshu.common.utils.file",
            "com.cangshu.common.config"
    };
}