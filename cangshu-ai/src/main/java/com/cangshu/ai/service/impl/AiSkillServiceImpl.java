package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiSkill;
import com.cangshu.ai.domain.table.AiSkillTableDef;
import com.cangshu.ai.enums.AiSkillType;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.gateway.rag.SkillRagService;
import com.cangshu.ai.gateway.skill.SkillPromptGuard;
import com.cangshu.ai.mapper.AiSkillMapper;
import com.cangshu.ai.service.AiSkillService;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * AI用户技能业务实现。
 *
 * 归属隔离是本模块的安全底座：所有查询/更新/删除的 WHERE 条件都强制携带当前登录人 user_id，
 * 客户端传入的 userId 一律忽略并覆盖，越权 id 在「查不到」这一层即被拦截，不依赖前端隐藏。
 */
@Service
public class AiSkillServiceImpl implements AiSkillService {

    /** 单人技能数量上限：防批量灌库撑表，也压低下拉与检索的无意义膨胀 */
    private static final int MAX_SKILLS_PER_USER = 50;

    @Autowired
    private AiSkillMapper aiSkillMapper;

    @Autowired
    private SkillRagService skillRagService;

    @Override
    public Page<AiSkill> selectAiSkillPage(AiSkill entity, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(entity);
        QueryUtils.applyOrderBy(query, pageQuery, AiSkillTableDef.AI_SKILL.ID, false);
        return aiSkillMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<AiSkill> selectAiSkillList(AiSkill entity) {
        return aiSkillMapper.selectListByQuery(
                buildQuery(entity).orderBy(AiSkillTableDef.AI_SKILL.ID, false));
    }

    @Override
    public AiSkill selectAiSkillById(Long id) {
        AiSkill skill = selectOwnById(id);
        // 下拉列表不含正文，详情接口按 id 单独取回供编辑回显
        skill.setContent(SkillPromptGuard.sanitize(skill.getContent()));
        return skill;
    }

    @Override
    public List<AiSkill> selectAiSkillOptions() {
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        List<AiSkill> list = aiSkillMapper.selectListByQuery(QueryWrapper.create()
                .select(table.ID, table.SKILL_NAME, table.DESCRIPTION, table.SKILL_TYPE, table.STATUS)
                .where(table.USER_ID.eq(SecurityUtils.getUserId()))
                .and(table.STATUS.eq(AiStatus.ENABLED.getCode()))
                .orderBy(table.ID, true));
        return list;
    }

    @Override
    public boolean insertAiSkill(AiSkill entity) {
        normalize(entity);
        Long userId = SecurityUtils.getUserId();
        entity.setId(null);
        entity.setUserId(userId);
        if (StringUtils.isBlank(entity.getStatus())) {
            entity.setStatus(AiStatus.ENABLED.getCode());
        }
        checkNameUnique(userId, entity.getSkillName(), null);
        checkQuota(userId);
        AuditUtils.fillCreate(entity);
        return aiSkillMapper.insertSelective(entity) > 0;
    }

    @Override
    public boolean updateAiSkill(AiSkill entity) {
        AiSkill exist = selectOwnById(entity.getId());
        normalize(entity);
        checkNameUnique(exist.getUserId(), entity.getSkillName(), exist.getId());
        // 归属不可迁移：一律锁定为原属主，杜绝把技能「改」到他人名下
        entity.setUserId(exist.getUserId());
        entity.setCreateBy(exist.getCreateBy());
        entity.setCreateTime(exist.getCreateTime());
        if (StringUtils.isBlank(entity.getStatus())) {
            entity.setStatus(exist.getStatus());
        }
        AuditUtils.fillUpdate(entity);
        return aiSkillMapper.update(entity, true) > 0;
    }

    @Override
    public boolean deleteAiSkillByIds(Long[] ids) {
        if (ids == null || ids.length == 0) {
            return false;
        }
        Long userId = SecurityUtils.getUserId();
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        aiSkillMapper.deleteByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(userId))
                .and(table.ID.in(Arrays.asList(ids))));
        // 连带清除知识库文档与分块（purge 内部同样按 user_id 过滤，非本人技能的数据不受影响）
        skillRagService.purgeSkills(Arrays.asList(ids), userId);
        return true;
    }

    @Override
    public AiSkill selectUsableSkill(Long skillId, Long userId) {
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        AiSkill skill = aiSkillMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(skillId))
                .and(table.USER_ID.eq(userId)));
        if (skill == null) {
            throw new ServiceException("技能不存在或无权使用该技能");
        }
        if (!AiStatus.ENABLED.matches(skill.getStatus())) {
            throw new ServiceException("技能【" + skill.getSkillName() + "】已停用，请换用其它技能");
        }
        skill.setContent(SkillPromptGuard.sanitize(skill.getContent()));
        return skill;
    }

    /** 归属校验的存在性查询：查不到即「不存在或非本人」，不区分两种情况以免探测他人技能 */
    private AiSkill selectOwnById(Long id) {
        if (id == null) {
            throw new ServiceException("技能不存在或无权操作");
        }
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        AiSkill skill = aiSkillMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(id))
                .and(table.USER_ID.eq(SecurityUtils.getUserId())));
        if (skill == null) {
            throw new ServiceException("技能不存在或无权操作");
        }
        return skill;
    }

    /** 落库前规范化：名称/描述/正文统一清洗控制字符与伪造标签，正文执行长度上限 */
    private void normalize(AiSkill entity) {
        entity.setSkillName(StringUtils.trim(SkillPromptGuard.sanitize(entity.getSkillName())));
        entity.setDescription(SkillPromptGuard.sanitize(entity.getDescription()));
        if (StringUtils.isBlank(entity.getSkillType())) {
            entity.setSkillType(AiSkillType.PROMPT.getCode());
        }
        if (!AiSkillType.isValid(entity.getSkillType())) {
            throw new ServiceException("不支持的技能类型【" + entity.getSkillType() + "】");
        }
        String content = SkillPromptGuard.sanitize(entity.getContent());
        if (StringUtils.isBlank(content)) {
            throw new ServiceException("技能内容不能为空");
        }
        if (content.length() > AiSkill.CONTENT_MAX_LENGTH) {
            throw new ServiceException("技能内容长度不能超过" + AiSkill.CONTENT_MAX_LENGTH + "个字符");
        }
        entity.setContent(content);
    }

    private void checkNameUnique(Long userId, String skillName, Long excludeId) {
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(userId))
                .and(table.SKILL_NAME.eq(skillName));
        if (excludeId != null) {
            query.and(table.ID.ne(excludeId));
        }
        if (aiSkillMapper.selectCountByQuery(query) > 0) {
            throw new ServiceException("技能名称【" + skillName + "】已存在");
        }
    }

    private void checkQuota(Long userId) {
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        long count = aiSkillMapper.selectCountByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(userId)));
        if (count >= MAX_SKILLS_PER_USER) {
            throw new ServiceException("技能数量已达上限（" + MAX_SKILLS_PER_USER + "个），请先删除不用的技能");
        }
    }

    private QueryWrapper buildQuery(AiSkill entity) {
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(SecurityUtils.getUserId()))
                .and(table.SKILL_NAME.like(entity.getSkillName()).when(StringUtils.isNotBlank(entity.getSkillName())))
                .and(table.STATUS.eq(entity.getStatus()).when(StringUtils.isNotBlank(entity.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, entity.getParams());
        return query;
    }
}
