package com.cangshu.system.domain;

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
import java.util.Map;

/**
 * 系统访问记录实体 sys_logininfor。不继承 BaseEntity（表无审计字段）。
 */
@Getter
@Setter
@Schema(description = "登录日志")
@Table(value = "sys_logininfor", mapperGenerateEnable = false)
public class SysLogininfor implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "日志主键")
    private Long infoId;

    /** 用户账号 */
    @Excel(name = "用户账号")
    @Schema(description = "用户账号")
    private String userName;

    /** 登录IP地址 */
    @Excel(name = "登录地址")
    @Schema(description = "登录IP地址")
    private String ipaddr;

    /** 登录地点 */
    @Excel(name = "登录地点")
    @Schema(description = "登录地点")
    private String loginLocation;

    /** 浏览器类型 */
    @Excel(name = "浏览器")
    @Schema(description = "浏览器类型")
    private String browser;

    /** 操作系统 */
    @Excel(name = "操作系统")
    @Schema(description = "操作系统")
    private String os;

    /** 登录状态（0 成功 / 1 失败） */
    @Excel(name = "登录状态", readConverterExp = "0=成功,1=失败")
    @Schema(description = "登录状态（0成功 1失败）")
    private String status;

    /** 提示消息 */
    @Excel(name = "操作信息")
    @Schema(description = "提示消息")
    private String msg;

    /** 访问时间 */
    @Excel(name = "登录时间", dateFormat = "yyyy-MM-dd HH:mm:ss", width = 22)
    @Schema(description = "访问时间")
    private LocalDateTime loginTime;

    /** 查询参数（beginTime/endTime 等，非表字段） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private Map<String, Object> params;
}
