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
 * 操作日志实体 sys_oper_log。不继承 BaseEntity（表无审计字段）。
 */
@Getter
@Setter
@Schema(description = "操作日志")
@Table(value = "sys_oper_log", mapperGenerateEnable = false)
public class SysOperLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "日志主键")
    private Long operId;

    /** 操作模块 */
    @Excel(name = "操作模块")
    @Schema(description = "操作模块")
    private String title;

    /** 业务类型（0 其它 / 1 新增 / 2 修改 / 3 删除 / 4 授权 / 5 导出 / 6 导入 / 7 强退 / 8 生成代码 / 9 清空数据） */
    @Excel(name = "业务类型", readConverterExp = "0=其它,1=新增,2=修改,3=删除,4=授权,5=导出,6=导入,7=强退,8=生成代码,9=清空数据")
    @Schema(description = "业务类型（0其它 1新增 2修改 3删除...）")
    private Integer businessType;

    /** 请求方法 */
    @Schema(description = "请求方法")
    private String method;

    /** 请求方式 */
    @Excel(name = "请求方式")
    @Schema(description = "请求方式")
    private String requestMethod;

    /** 操作类别（0 其它 / 1 后台用户 / 2 手机端用户） */
    @Excel(name = "操作类别", readConverterExp = "0=其它,1=后台用户,2=手机端用户")
    @Schema(description = "操作类别（0其它 1后台用户 2手机端用户）")
    private Integer operatorType;

    /** 操作人员 */
    @Excel(name = "操作人员")
    @Schema(description = "操作人员")
    private String operName;

    /** 部门名称 */
    @Excel(name = "部门名称")
    @Schema(description = "部门名称")
    private String deptName;

    /** 请求URL */
    @Excel(name = "请求地址", width = 30)
    @Schema(description = "请求URL")
    private String operUrl;

    /** 主机地址 */
    @Excel(name = "操作地址")
    @Schema(description = "主机地址")
    private String operIp;

    /** 操作地点 */
    @Excel(name = "操作地点")
    @Schema(description = "操作地点")
    private String operLocation;

    /** 请求参数 */
    @Schema(description = "请求参数")
    private String operParam;

    /** 返回参数 */
    @Schema(description = "返回参数")
    private String jsonResult;

    /** 操作状态（0 正常 / 1 异常） */
    @Excel(name = "操作状态", readConverterExp = "0=正常,1=异常")
    @Schema(description = "操作状态（0正常 1异常）")
    private Integer status;

    /** 错误消息 */
    @Schema(description = "错误消息")
    private String errorMsg;

    /** 操作时间 */
    @Excel(name = "操作时间", dateFormat = "yyyy-MM-dd HH:mm:ss", width = 22)
    @Schema(description = "操作时间")
    private LocalDateTime operTime;

    /** 消耗时间（毫秒） */
    @Excel(name = "消耗时间（毫秒）")
    @Schema(description = "消耗时间（毫秒）")
    private Long costTime;

    /** 查询参数（beginTime/endTime 等，非表字段） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private Map<String, Object> params;
}