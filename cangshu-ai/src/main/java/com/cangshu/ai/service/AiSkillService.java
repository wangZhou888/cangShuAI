package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiSkill;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * AI用户技能业务接口。全部方法按当前登录人隔离，不存在跨用户可见/可改的技能。
 */
public interface AiSkillService {

    /** 分页查询本人技能 */
    Page<AiSkill> selectAiSkillPage(AiSkill entity, PageQuery pageQuery);

    /** 查询本人技能列表（不分页） */
    List<AiSkill> selectAiSkillList(AiSkill entity);

    /** 查询本人技能详情，不存在或不属于本人抛业务异常 */
    AiSkill selectAiSkillById(Long id);

    /** 本人启用技能下拉（不含技能内容，供对话页选择） */
    List<AiSkill> selectAiSkillOptions();

    /** 新增技能（归属自动取当前登录人） */
    boolean insertAiSkill(AiSkill entity);

    /** 修改本人技能，归属校验失败抛业务异常 */
    boolean updateAiSkill(AiSkill entity);

    /** 批量删除本人技能（自动过滤非本人ID） */
    boolean deleteAiSkillByIds(Long[] ids);

    /**
     * 网关对话专用：按 skillId 取可生效技能。
     * 校验链：技能存在 → 归属当前用户 → 状态启用，任一不满足抛业务异常（透出为友好提示）。
     */
    AiSkill selectUsableSkill(Long skillId, Long userId);
}
