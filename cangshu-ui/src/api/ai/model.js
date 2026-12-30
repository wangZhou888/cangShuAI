import request from '@/utils/request'

// 查询AI模型列表
export function listModel(query) {
  return request({
    url: '/ai/model/list',
    method: 'get',
    params: query
  })
}

// 查询启用状态的模型下拉选项（其它 AI 页面选择用，可按 vendorId / modelType 收窄）
export function optionselectModel(query) {
  return request({
    url: '/ai/model/optionselect',
    method: 'get',
    params: query
  })
}

// 查询AI模型详细
export function getModel(id) {
  return request({
    url: '/ai/model/' + id,
    method: 'get'
  })
}

// 新增AI模型
export function addModel(data) {
  return request({
    url: '/ai/model',
    method: 'post',
    data: data
  })
}

// 修改AI模型
export function updateModel(data) {
  return request({
    url: '/ai/model',
    method: 'put',
    data: data
  })
}

// 删除AI模型
export function delModel(id) {
  return request({
    url: '/ai/model/' + id,
    method: 'delete'
  })
}
