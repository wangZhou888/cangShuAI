import request from '@/utils/request'

// 查询AI会话列表
export function listConversation(query) {
  return request({
    url: '/ai/conversation/list',
    method: 'get',
    params: query
  })
}

// 查询会话消息（按时间正序）
export function getMessages(conversationId) {
  return request({
    url: '/ai/conversation/' + conversationId + '/messages',
    method: 'get'
  })
}

// 删除会话（连带消息与Redis工作记忆）
export function delConversation(id) {
  return request({
    url: '/ai/conversation/' + id,
    method: 'delete'
  })
}
