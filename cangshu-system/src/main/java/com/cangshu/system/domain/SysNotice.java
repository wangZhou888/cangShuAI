package com.cangshu.system.domain;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 通知公告实体 sys_notice。
 */
@Getter
@Setter
@Schema(description = "通知公告")
@Table(value = "sys_notice", mapperGenerateEnable = false)
public class SysNotice extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "公告ID")
    private Long noticeId;

    @NotBlank(message = "公告标题不能为空")
    @Size(max = 50, message = "公告标题不能超过50个字符")
    @Schema(description = "公告标题")
    private String noticeTitle;

    /** 公告类型（1 通知 / 2 公告） */
    @Schema(description = "公告类型（1通知 2公告）")
    private String noticeType;

    @Schema(description = "公告内容")
    private String noticeContent;

    /** 公告状态（0 正常 / 1 关闭） */
    @Schema(description = "公告状态（0正常 1关闭）")
    private String status;
}