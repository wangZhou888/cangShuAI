import request from '@/utils/request'

// 获取动态路由菜单
export function getRouters() {
  return request({
    url: '/getRouters',
    method: 'get'
  })
}