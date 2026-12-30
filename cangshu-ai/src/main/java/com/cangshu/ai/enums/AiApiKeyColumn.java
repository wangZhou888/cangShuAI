package com.cangshu.ai.enums;

import com.cangshu.ai.domain.table.AiApiKeyTableDef;
import com.cangshu.common.core.domain.TableColumn;
import com.mybatisflex.core.query.QueryColumn;

import java.util.Optional;

/**
 * ai_api_key 表列枚举：列名的唯一可信来源。
 * 常量直接持有 APT 生成的 TableDef QueryColumn 引用，编译期即可发现列名/表结构不一致；
 * 动态排序、日志、Excel 等只拿到字符串的场景经 {@link #of(String)} 解析，天然形成白名单。
 */
public enum AiApiKeyColumn implements TableColumn {

    /** 主键 */
    ID(AiApiKeyTableDef.AI_API_KEY.ID),
    /** 所属用户 */
    USER_ID(AiApiKeyTableDef.AI_API_KEY.USER_ID),
    /** 所属厂商 */
    VENDOR_ID(AiApiKeyTableDef.AI_API_KEY.VENDOR_ID),
    /** 绑定模型 */
    BIND_MODEL_ID(AiApiKeyTableDef.AI_API_KEY.BIND_MODEL_ID),
    /** 密钥别名 */
    KEY_ALIAS(AiApiKeyTableDef.AI_API_KEY.KEY_ALIAS),
    /** 密钥值 */
    KEY_VALUE(AiApiKeyTableDef.AI_API_KEY.KEY_VALUE),
    /** 轮询权重 */
    WEIGHT(AiApiKeyTableDef.AI_API_KEY.WEIGHT),
    /** 每分钟请求上限 */
    MAX_RATE(AiApiKeyTableDef.AI_API_KEY.MAX_RATE),
    /** 连续失败阈值 */
    FAIL_THRESHOLD(AiApiKeyTableDef.AI_API_KEY.FAIL_THRESHOLD),
    /** 失败超时阈值 */
    FAIL_TIMEOUT(AiApiKeyTableDef.AI_API_KEY.FAIL_TIMEOUT),
    /** 过期时间 */
    EXPIRE_TIME(AiApiKeyTableDef.AI_API_KEY.EXPIRE_TIME),
    /** 状态 */
    STATUS(AiApiKeyTableDef.AI_API_KEY.STATUS),
    /** 删除标记 */
    DEL_FLAG(AiApiKeyTableDef.AI_API_KEY.DEL_FLAG),
    /** 创建者 */
    CREATE_BY(AiApiKeyTableDef.AI_API_KEY.CREATE_BY),
    /** 创建时间 */
    CREATE_TIME(AiApiKeyTableDef.AI_API_KEY.CREATE_TIME),
    /** 更新者 */
    UPDATE_BY(AiApiKeyTableDef.AI_API_KEY.UPDATE_BY),
    /** 更新时间 */
    UPDATE_TIME(AiApiKeyTableDef.AI_API_KEY.UPDATE_TIME),
    /** 备注 */
    REMARK(AiApiKeyTableDef.AI_API_KEY.REMARK);

    private final QueryColumn ref;

    AiApiKeyColumn(QueryColumn ref) {
        this.ref = ref;
    }

    @Override
    public QueryColumn ref() {
        return ref;
    }

    /**
     * 按字符串解析列（兼容 STATUS / status / bind_model_id / bindModelId，大小写不敏感），
     * 不在白名单内返回空——调用方据此拒绝或回退，绝不将未识别的列名拼入 SQL。
     */
    public static Optional<AiApiKeyColumn> of(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        for (AiApiKeyColumn column : values()) {
            if (column.name().equalsIgnoreCase(name)
                    || column.column().equalsIgnoreCase(name)
                    || column.field().equalsIgnoreCase(name)) {
                return Optional.of(column);
            }
        }
        return Optional.empty();
    }
}
