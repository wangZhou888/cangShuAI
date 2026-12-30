package com.cangshu.common.constant;

/**
 * Redis 缓存 key 前缀常量。
 */
public interface CacheConstants {

    /** 登录令牌（login_tokens:{uuid} -> LoginUser） */
    String LOGIN_TOKEN_KEY = "login_tokens:";

    /** 验证码（captcha_codes:{uuid} -> 答案） */
    String CAPTCHA_CODE_KEY = "captcha_codes:";

    /** 参数配置（sys_config:{key} -> value） */
    String SYS_CONFIG_KEY = "sys_config:";

    /** 字典数据（sys_dict:{type} -> List<SysDictData>） */
    String SYS_DICT_KEY = "sys_dict:";

    /** 防重复提交（repeat_submit:{hash}） */
    String REPEAT_SUBMIT_KEY = "repeat_submit:";

    /** 密码错误次数（pwd_err_cnt:{username}） */
    String PWD_ERR_CNT_KEY = "pwd_err_cnt:";
}