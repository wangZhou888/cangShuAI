package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.domain.table.AiApiKeyTableDef;
import com.cangshu.ai.enums.AiApiKeyColumn;
import com.cangshu.ai.mapper.AiApiKeyMapper;
import com.cangshu.ai.mapper.AiVendorMapper;
import com.cangshu.ai.service.AiApiKeyService;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.CryptoUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.logicdelete.LogicDeleteManager;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户API Key密钥业务实现。
 * 数据隔离：普通用户的查询/变更均强制限定为本人密钥，只能操作自己的密钥；管理员可见并代管全部密钥，
 * 但归属始终保留原创建人，且解密路径 selectPlainKeyValue 不受管理员放开（网关只路由调用者本人密钥）。
 * 删除为物理删除（LogicDeleteManager 旁路逻辑删除，不受 del_flag 影响）；
 * 密钥安全：key_value 入库前用 CryptoUtils（公盐+私盐 AES-GCM）加密，
 * 列表/详情不回传密文，明文仅通过 selectPlainKeyValue 供调用时解密使用。
 */
@Service
public class AiApiKeyServiceImpl implements AiApiKeyService {

    @Autowired
    private AiApiKeyMapper aiApiKeyMapper;

    @Autowired
    private AiVendorMapper aiVendorMapper;

    /** 加解密私盐（pepper），仅存配置不入库 */
    @Value("${ai.crypto.private-salt:}")
    private String privateSalt;

    @Override
    public Page<AiApiKey> selectAiApiKeyPage(AiApiKey entity, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(entity);
        // 列枚举白名单排序：前端非法/未知列名回退 ID 降序，不再裸拼进 SQL
        QueryUtils.applyOrderBy(query, pageQuery, AiApiKeyColumn.class, AiApiKeyColumn.ID, false);
        Page<AiApiKey> page = aiApiKeyMapper.paginate(pageQuery.page(), query);
        fillVendorName(page.getRecords());
        page.getRecords().forEach(record -> record.setKeyValue(null));
        return page;
    }

    @Override
    public List<AiApiKey> selectAiApiKeyList(AiApiKey entity) {
        List<AiApiKey> list = aiApiKeyMapper.selectListByQuery(
                buildQuery(entity).orderBy(AiApiKeyTableDef.AI_API_KEY.ID, false));
        if (list != null) {
            fillVendorName(list);
            list.forEach(record -> record.setKeyValue(null));
        }
        return list;
    }

    @Override
    public AiApiKey selectAiApiKeyById(Long id) {
        AiApiKey apiKey = findVisible(id);
        // 密文对前端也无意义且增加泄露面，详情接口脱敏返回
        apiKey.setKeyValue(null);
        return apiKey;
    }

    @Override
    public boolean insertAiApiKey(AiApiKey entity) {
        if (StringUtils.isBlank(entity.getKeyValue())) {
            throw new ServiceException("密钥内容不能为空");
        }
        // 归属用户强制取当前登录人，忽略前端传值；明文密钥加密后入库
        entity.setUserId(currentUserId());
        entity.setKeyValue(CryptoUtils.encrypt(entity.getKeyValue(), privateSalt));
        AuditUtils.fillCreate(entity);
        return aiApiKeyMapper.insertSelective(entity) > 0;
    }

    @Override
    public boolean updateAiApiKey(AiApiKey entity) {
        // 先校验可见性，再回填原归属人：管理员可代管他人密钥，但归属不随操作人漂移
        AiApiKey owned = findVisible(entity.getId());
        entity.setUserId(owned.getUserId());
        if (StringUtils.isBlank(entity.getKeyValue())) {
            // 编辑时留空表示不变更原密钥（update 忽略 null 字段）
            entity.setKeyValue(null);
        } else {
            entity.setKeyValue(CryptoUtils.encrypt(entity.getKeyValue(), privateSalt));
        }
        AuditUtils.fillUpdate(entity);
        if (entity.getBindModelId() == null) {
            // UpdateWrapper 会显式记录 null 修改，避免清空绑定模型被 ignoreNulls 跳过
            UpdateWrapper<AiApiKey> updateWrapper = UpdateWrapper.of(entity);
            updateWrapper.set(AiApiKey::getBindModelId, null);
            return aiApiKeyMapper.update(updateWrapper.toEntity()) > 0;
        }
        return aiApiKeyMapper.update(entity, true) > 0;
    }

    @Override
    public boolean deleteAiApiKeyByIds(Long[] ids) {
        AiApiKeyTableDef table = AiApiKeyTableDef.AI_API_KEY;
        // 物理删除：旁路逻辑删除；普通用户仅限本人密钥，管理员可删除任意密钥
        LogicDeleteManager.execWithoutLogicDelete(() ->
                aiApiKeyMapper.deleteByQuery(QueryWrapper.create()
                        .where(table.ID.in(Arrays.asList(ids)))
                        .and(table.USER_ID.eq(currentUserId()).when(selfOnly()))));
        return true;
    }

    @Override
    public String selectPlainKeyValue(Long id) {
        // 调用时解密：网关只会路由到调用者本人的密钥，此处始终按本人校验，
        // 不因管理员可见全部列表而放开解密面
        return CryptoUtils.decrypt(findOwned(id).getKeyValue(), privateSalt);
    }

    /** 按 id + 当前用户查归属，查不到即越权或不存在 */
    private AiApiKey findOwned(Long id) {
        AiApiKeyTableDef table = AiApiKeyTableDef.AI_API_KEY;
        AiApiKey apiKey = aiApiKeyMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(id))
                .and(table.USER_ID.eq(currentUserId())));
        if (apiKey == null) {
            throw new ServiceException("密钥不存在或无权操作");
        }
        return apiKey;
    }

    /** 按 id 查记录，管理员可见全部、普通用户仅本人 */
    private AiApiKey findVisible(Long id) {
        AiApiKeyTableDef table = AiApiKeyTableDef.AI_API_KEY;
        AiApiKey apiKey = aiApiKeyMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(id))
                .and(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        if (apiKey == null) {
            throw new ServiceException("密钥不存在或无权操作");
        }
        return apiKey;
    }

    /** 当前登录用户ID（来自登录线程上下文） */
    private Long currentUserId() {
        return SecurityUtils.getUserId();
    }

    /** 是否只允许访问本人数据：管理员可访问全部 */
    private boolean selfOnly() {
        return !SecurityUtils.isAdmin();
    }

    /** 批量回填厂商名称（列表展示用，不依赖前端下拉数据源是否含停用厂商） */
    private void fillVendorName(List<AiApiKey> keys) {
        if (keys == null || keys.isEmpty()) {
            return;
        }
        Set<Long> vendorIds = keys.stream()
                .map(AiApiKey::getVendorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (vendorIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = aiVendorMapper.selectListByIds(vendorIds).stream()
                .collect(Collectors.toMap(AiVendor::getId, AiVendor::getVendorName, (a, b) -> a));
        keys.forEach(key -> key.setVendorName(nameMap.get(key.getVendorId())));
    }

    private QueryWrapper buildQuery(AiApiKey entity) {
        AiApiKeyTableDef table = AiApiKeyTableDef.AI_API_KEY;
        // 普通用户强制限定本人并忽略 entity.userId；管理员可查全部
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(currentUserId()).when(selfOnly()))
                .and(table.VENDOR_ID.eq(entity.getVendorId()).when(entity.getVendorId() != null))
                .and(table.BIND_MODEL_ID.eq(entity.getBindModelId()).when(entity.getBindModelId() != null))
                .and(table.KEY_ALIAS.like(entity.getKeyAlias()).when(StringUtils.isNotBlank(entity.getKeyAlias())))
                .and(table.STATUS.eq(entity.getStatus()).when(StringUtils.isNotBlank(entity.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, entity.getParams());
        return query;
    }
}
