import request from '@/utils/request'

// 分页查询本人技能列表
export function listSkill(query) {
  return request({
    url: '/ai/skill/list',
    method: 'get',
    params: query
  })
}

// 技能详情（含内容，编辑回显用）
export function getSkill(id) {
  return request({
    url: '/ai/skill/' + id,
    method: 'get'
  })
}

// 新增技能
export function addSkill(data) {
  return request({
    url: '/ai/skill',
    method: 'post',
    data: data
  })
}

// 修改技能
export function updateSkill(data) {
  return request({
    url: '/ai/skill',
    method: 'put',
    data: data
  })
}

// 删除技能（支持多个 id，逗号拼接）
export function delSkill(ids) {
  return request({
    url: '/ai/skill/' + ids,
    method: 'delete'
  })
}

// 本人启用技能下拉（对话页选择用，不含技能内容）
export function optionselectSkill() {
  return request({
    url: '/ai/skill/optionselect',
    method: 'get'
  })
}

// rag 技能的知识库文档列表
export function listSkillDocuments(skillId) {
  return request({
    url: '/ai/skill/' + skillId + '/documents',
    method: 'get'
  })
}

// 上传知识库文档（txt/md/pdf/docx，服务端提取文本按段落分块向量化，耗时随文档大小增长）
export function uploadSkillDocument(skillId, file) {
  const data = new FormData()
  data.append('file', file)
  return request({
    url: '/ai/skill/' + skillId + '/document',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000,
    data: data
  })
}

// 删除知识库文档（连带分块与向量）
export function delSkillDocument(skillId, docId) {
  return request({
    url: '/ai/skill/' + skillId + '/document/' + docId,
    method: 'delete'
  })
}
