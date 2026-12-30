import request from '@/utils/request'
import { getToken } from '@/utils/auth'

const baseApi = import.meta.env.VITE_APP_BASE_API || '/dev-api'

// 网关同步对话（备用入口，流式见 gatewayChatStream）
export function gatewayChat(data) {
  return request({
    url: '/ai/gateway/chat',
    method: 'post',
    data: data
  })
}

/**
 * 对话图片上传：走通用上传接口，落服务端本地上传目录，返回 /profile/... 相对地址。
 * 该地址随对话请求提交，由网关读盘转 base64 后交给多模态模型（厂商抓不到我们的内网地址，
 * 所以前端只负责拿地址，不负责把地址交给模型）。
 */
export function uploadChatImage(file) {
  const data = new FormData()
  data.append('file', file)
  return request({
    url: '/common/upload',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    data: data
  })
}

/**
 * 停止流式对话：通知服务端取消本次生成并把已输出部分写入会话历史。
 * 仅断开 fetch 连接不会停（服务端视为关页面，会继续把回答生成完），必须由「停止」按钮显式调用。
 *
 * @param requestId 发起流式对话时传入的客户端链路ID
 */
export function stopGatewayChat(requestId) {
  return request({
    url: '/ai/gateway/chat/stop',
    method: 'post',
    data: { requestId }
  })
}

/**
 * 网关流式对话（SSE）。
 * EventSource 无法携带 Authorization 头，故用 fetch + ReadableStream 手动解析 SSE 帧。
 * 后端事件协议：data:{GatewayChatEvent JSON}，done=false 携带 delta，done=true 为末尾汇总。
 *
 * @param payload  { requestId, modelId, conversationId, systemPrompt, skillId, prompt, temperature, maxTokens, engine, images }
 * @param handlers { onEvent(event), onError(msg), onFinish() }
 * @returns AbortController 调用方 ctrl.abort() 可随时中断输出
 */
export function gatewayChatStream(payload, handlers) {
  const controller = new AbortController()
  fetch(baseApi + '/ai/gateway/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      Authorization: 'Bearer ' + getToken()
    },
    body: JSON.stringify(payload),
    signal: controller.signal
  })
    .then(async (resp) => {
      const contentType = resp.headers.get('content-type') || ''
      // 非 event-stream：前置校验失败（未认证/无权限/路由错误），后端返回统一 R JSON
      if (!contentType.includes('text/event-stream')) {
        let msg = '请求失败（HTTP ' + resp.status + '）'
        try {
          const body = await resp.json()
          if (body && body.msg) msg = body.msg
        } catch (e) { /* 非 JSON 响应保留默认文案 */ }
        handlers.onError && handlers.onError(msg)
        handlers.onFinish && handlers.onFinish()
        return
      }
      const reader = resp.body.getReader()
      const decoder = new TextDecoder('utf-8')
      let buffer = ''
      // 循环读流：按 SSE 帧分隔符 \n\n 切分，残帧留在 buffer 等待下一 chunk
      for (;;) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        let idx
        while ((idx = buffer.indexOf('\n\n')) >= 0) {
          const frame = buffer.slice(0, idx)
          buffer = buffer.slice(idx + 2)
          for (const line of frame.split('\n')) {
            if (line.startsWith('data:')) {
              try {
                handlers.onEvent && handlers.onEvent(JSON.parse(line.slice(5)))
              } catch (e) { /* 忽略坏帧/心跳 */ }
            }
          }
        }
      }
      handlers.onFinish && handlers.onFinish()
    })
    .catch((err) => {
      if (err.name === 'AbortError') {
        handlers.onFinish && handlers.onFinish()
      } else {
        handlers.onError && handlers.onError('连接异常：' + (err.message || err))
        handlers.onFinish && handlers.onFinish()
      }
    })
  return controller
}
