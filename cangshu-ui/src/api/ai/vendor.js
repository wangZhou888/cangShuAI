import request from '@/utils/request'

// 查询AI厂商列表
export function listVendor(query) {
  return request({
    url: '/ai/vendor/list',
    method: 'get',
    params: query
  })
}

// 查询启用状态的厂商下拉选项（其它 AI 页面选择用，无需厂商管理菜单权限）
export function optionselectVendor() {
  return request({
    url: '/ai/vendor/optionselect',
    method: 'get'
  })
}

// 查询AI厂商详细
export function getVendor(id) {
  return request({
    url: '/ai/vendor/' + id,
    method: 'get'
  })
}

// 新增AI厂商
export function addVendor(data) {
  return request({
    url: '/ai/vendor',
    method: 'post',
    data: data
  })
}

// 修改AI厂商
export function updateVendor(data) {
  return request({
    url: '/ai/vendor',
    method: 'put',
    data: data
  })
}

// 删除AI厂商
export function delVendor(id) {
  return request({
    url: '/ai/vendor/' + id,
    method: 'delete'
  })
}
