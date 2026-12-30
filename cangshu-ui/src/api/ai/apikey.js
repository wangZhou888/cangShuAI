import request from '@/utils/request'

// 查询API密钥列表
export function listApiKey(query) {
  return request({
    url: '/ai/apikey/list',
    method: 'get',
    params: query
  })
}

// 查询API密钥详细
export function getApiKey(id) {
  return request({
    url: '/ai/apikey/' + id,
    method: 'get'
  })
}

// 新增API密钥
export function addApiKey(data) {
  return request({
    url: '/ai/apikey',
    method: 'post',
    data: data
  })
}

// 修改API密钥
export function updateApiKey(data) {
  return request({
    url: '/ai/apikey',
    method: 'put',
    data: data
  })
}

// 删除API密钥
export function delApiKey(id) {
  return request({
    url: '/ai/apikey/' + id,
    method: 'delete'
  })
}
