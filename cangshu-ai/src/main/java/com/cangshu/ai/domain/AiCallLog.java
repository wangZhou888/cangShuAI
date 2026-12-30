package com.cangshu.ai.domain;

import com.cangshu.common.annotation.Excel;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * AI接口调用日志实体 ai_call_log。不继承 BaseEntity（日志表无 update 审计字段，不做逻辑删除）。
 */
@Getter
@Setter
@Schema(description = "AI调用日志")
@Table(value = "ai_call_log", mapperGenerateEnable = false)
public class AiCallLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 操作用户ID */
    @Excel(name = "操作用户")
    @Schema(description = "操作用户ID")
    private Long userId;

    /** 关联密钥ID */
    @Schema(description = "关联ai_api_key.id")
    private Long apiKeyId;

    /** 厂商ID */
    @Schema(description = "厂商ID")
    private Long vendorId;

    /** 模型ID */
    @Schema(description = "模型ID")
    private Long modelId;

    /** 厂商名称（关联展示用，非表字段） */
    @Schema(description = "厂商名称（展示用，非表字段）")
    @Column(ignore = true)
    private String vendorName;

    /** 链路traceId */
    @Excel(name = "链路ID")
    @Schema(description = "链路traceId")
    private String requestId;

    /** 输入token */
    @Excel(name = "输入token")
    @Schema(description = "输入token")
    private Integer promptTokens;

    /** 输出token */
    @Excel(name = "输出token")
    @Schema(description = "输出token")
    private Integer completionTokens;

    /** 总token */
    @Excel(name = "总token")
    @Schema(description = "总token")
    private Integer totalTokens;

    /** 请求体 */
    @Schema(description = "请求体")
    private String reqBody;

    /** 响应体 */
    @Schema(description = "响应体")
    private String respBody;

    /** 报错信息 */
    @Excel(name = "报错信息")
    @Schema(description = "报错信息")
    private String errorMsg;

    /** 耗时ms */
    @Excel(name = "耗时(ms)")
    @Schema(description = "耗时ms")
    private Integer costTime;

    /** 状态（1成功 0失败） */
    @Excel(name = "状态", readConverterExp = "1=成功,0=失败")
    @Schema(description = "状态（1成功 0失败）")
    private Integer status;

    /** 创建者 */
    @Schema(description = "创建者")
    private String createBy;

    /** 创建时间 */
    @Excel(name = "调用时间", dateFormat = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;

    /** 查询参数（beginTime/endTime 等，非表字段） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private Map<String, Object> params;

    public Map<String, Object> getParams() {
        if (params == null) {
            params = new HashMap<>();
        }
        return params;
    }
}
