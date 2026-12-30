import request from '@/utils/request'

// 查询AI调用日志列表
export function listCallLog(query) {
  return request({
    url: '/ai/calllog/list',
    method: 'get',
    params: query
  })
}

// 查询AI调用日志详细
export function getCallLog(id) {
  return request({
    url: '/ai/calllog/' + id,
    method: 'get'
  })
}

// 新增AI调用日志
export function addCallLog(data) {
  return request({
    url: '/ai/calllog',
    method: 'post',
    data: data
  })
}

// 修改AI调用日志
export function updateCallLog(data) {
  return request({
    url: '/ai/calllog',
    method: 'put',
    data: data
  })
}

// 删除AI调用日志
export function delCallLog(id) {
  return request({
    url: '/ai/calllog/' + id,
    method: 'delete'
  })
}

// 清空AI调用日志
export function cleanCallLog() {
  return request({
    url: '/ai/calllog/clean',
    method: 'delete'
  })
}
