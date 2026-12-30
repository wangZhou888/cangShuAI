<template>
  <div class="chat-container">
    <!-- 左侧：历史会话列表 -->
    <el-card class="conv-panel" shadow="never" body-style="padding: 12px; height: 100%; display: flex; flex-direction: column;">
      <template #header>
        <div class="conv-header">
          <span>会话列表</span>
          <el-button type="primary" size="small" :icon="Plus" @click="handleNewChat">新会话</el-button>
        </div>
      </template>
      <div class="conv-list" v-loading="convLoading">
        <div
          v-for="conv in conversations"
          :key="conv.conversationId"
          class="conv-item"
          :class="{ active: conv.conversationId === conversationId }"
          @click="handleOpenConversation(conv)"
        >
          <div class="conv-main">
            <div class="conv-title">{{ conv.title || '（无标题）' }}</div>
            <div class="conv-time">{{ conv.lastTime }}</div>
          </div>
          <el-icon
            v-if="isSessionUnread(conv.conversationId)"
            class="conv-unread"
            title="回复已完成"
          ><CircleCheckFilled /></el-icon>
          <el-icon
            v-else-if="isSessionSending(conv.conversationId)"
            class="conv-status is-loading"
            title="正在回复"
          ><Loading /></el-icon>
          <el-icon
            v-hasPermi="['ai:conversation:remove']"
            class="conv-del"
            title="删除会话"
            @click.stop="handleDeleteConversation(conv)"
          ><Delete /></el-icon>
        </div>
        <el-empty v-if="!conversations.length" description="暂无历史会话" :image-size="60" />
      </div>
    </el-card>

    <!-- 右侧：对话区 -->
    <el-card class="chat-panel" shadow="never" body-style="padding: 0; height: 100%; display: flex; flex-direction: column;">
      <template v-if="activeSession">
      <!-- 工具栏：模型/引擎/参数 -->
      <div class="toolbar">
        <el-select v-model="modelId" placeholder="选择模型" filterable style="width: 220px" :disabled="sending">
          <el-option v-for="m in chatModels" :key="m.id" :label="m.modelName" :value="m.id">
            <span style="display: flex; align-items: center; justify-content: space-between; gap: 12px; width: 100%">
              <span style="flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{ m.modelName }}</span>
              <span style="flex: none; color: var(--el-text-color-secondary); font-size: 12px">{{ modelTypeText(m.modelType) }}</span>
            </span>
          </el-option>
        </el-select>
        <el-tooltip :content="imageGeneration ? '文生图不使用温度参数' : '留空则使用模型默认温度'">
          <el-input-number v-model="temperature" :min="0" :max="2" :step="0.1" :precision="1" controls-position="right" style="width: 110px" :disabled="sending || imageGeneration" />
        </el-tooltip>
        <el-tooltip content="思考强度档位。各厂商取值不互通（OpenAI/Ollama 用 low/medium/high，DeepSeek/智谱用 thinking 开关），留空表示完全不向模型下发该字段，交由模型自身默认">
          <el-select v-model="reasoningEffort" placeholder="思考档位" clearable style="width: 120px" :disabled="sending || imageGeneration">
            <el-option v-for="lv in REASONING_LEVELS" :key="lv" :label="reasoningText(lv)" :value="lv" />
          </el-select>
        </el-tooltip>
        <el-tooltip content="选择本人技能作为本轮系统提示词（在「AI技能」页维护）">
          <el-select v-model="skillId" placeholder="技能（可选）" clearable filterable style="width: 170px" :disabled="sending">
            <el-option v-for="s in skills" :key="s.id" :label="s.skillName" :value="s.id">
              <span style="display: flex; align-items: center; justify-content: space-between; gap: 12px; width: 100%">
                <span style="flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">
                  {{ s.skillName }}
                  <el-tag v-if="s.skillType === 'rag'" type="warning" size="small" style="margin-left: 4px">RAG</el-tag>
                </span>
                <span style="flex: none; color: var(--el-text-color-secondary); font-size: 12px; max-width: 220px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{ s.description }}</span>
              </span>
            </el-option>
          </el-select>
        </el-tooltip>
        <el-tooltip content="系统提示词（可选，仅本轮生效）">
          <el-input v-model="systemPrompt" placeholder="系统提示词（可选）" clearable style="width: 240px" :disabled="sending" />
        </el-tooltip>
        <div class="flex-spacer" />
        <el-tag v-if="conversationId" type="info" size="small">会话 {{ conversationId.slice(0, 8) }}…</el-tag>
      </div>

      <!-- 消息流 -->
      <div ref="messagesRef" v-loading="activeSession.loading" class="messages">
        <div v-if="!messages.length" class="welcome">
          <el-icon :size="42"><ChatDotRound /></el-icon>
          <p>选择模型后开始流式对话，多轮上下文由服务端会话记忆自动携带</p>
        </div>
        <div v-for="(msg, index) in messages" :key="index" class="msg-row" :class="msg.role">
          <div class="bubble">
            <!-- 思考过程：独立于正文区块，纯文本渲染（思考里多是零碎推导，跑 markdown 既慢又容易把星号下划线当语法） -->
            <div v-if="msg.role === 'assistant' && msg.rounds && msg.rounds.length" class="thinking">
              <div class="thinking-head" @click="msg.thinkingOpen = !msg.thinkingOpen">
                <el-icon class="thinking-caret" :class="{ 'is-open': msg.thinkingOpen }"><ArrowRight /></el-icon>
                <span>{{ msg.content || !msg.streaming ? '思考过程' : '正在思考' }}</span>
                <span v-if="thinkingLabel(msg)" class="thinking-time">{{ thinkingLabel(msg) }}</span>
              </div>
              <div v-show="msg.thinkingOpen" class="thinking-body">
                <div v-for="round in msg.rounds" :key="round.round" class="thinking-round">
                  <div v-if="msg.rounds.length > 1" class="thinking-round-tag">第 {{ round.round + 1 }} 轮</div>
                  <div class="thinking-text">{{ round.text }}</div>
                </div>
              </div>
            </div>
            <!-- 助手回复：完整 Markdown 渲染（标题/列表/表格/引用/链接/行内代码 + 高亮代码块） -->
            <div v-if="msg.role === 'assistant'" class="content markdown-body" @click="onContentClick" @load.capture="onContentLoad">
              <span v-if="msg.generatingImage && msg.streaming && !msg.content">正在生成图片，请稍候…</span>
              <div v-html="renderMarkdown(msg.content)"></div>
              <span v-if="msg.streaming" class="cursor">▍</span>
            </div>
            <template v-else>
              <!-- 用户提交过的图片：按上传地址回显，点击放大（历史会话同样可回看） -->
              <div v-if="msg.images && msg.images.length" class="user-images">
                <el-image
                  v-for="(url, imgIndex) in msg.images"
                  :key="url"
                  :src="imageUrl(url)"
                  :preview-src-list="msg.images.map(imageUrl)"
                  :initial-index="imgIndex"
                  fit="cover"
                  class="user-image"
                  preview-teleported
                  hide-on-click-modal
                />
              </div>
              <span class="content">{{ msg.content }}</span>
            </template>
            <div v-if="msg.finished" class="reply-finished">
              <el-icon><CircleCheckFilled /></el-icon>
              <span>{{ msg.error ? '回复已结束' : '回复完成' }}</span>
            </div>
            <div v-if="msg.error" class="msg-error">{{ msg.error }}</div>
            <div v-if="msg.truncated" class="msg-truncated">回答可能在输出途中被截断了，回复「继续」可补全剩余内容</div>
            <div v-if="msg.meta" class="msg-meta">
              <!-- <el-tag size="small" type="success" effect="plain">{{ msg.meta.engine }}</el-tag> -->
              <span>tokens {{ nvl(msg.meta.promptTokens) }} / {{ nvl(msg.meta.completionTokens) }} / {{ nvl(msg.meta.totalTokens) }}</span>
              <span v-if="msg.meta.costTime != null">耗时 {{ msg.meta.costTime }}ms</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="input-bar">
        <div class="input-main">
          <!-- 待发送图片：上传中显示遮罩，失败则直接移除并提示，不会带着坏图发送 -->
          <div v-if="attachments.length" class="attachments">
            <div v-for="(att, attIndex) in attachments" :key="att.uid" class="attachment">
              <el-image v-if="att.url" :src="imageUrl(att.url)" :preview-src-list="[imageUrl(att.url)]"
                        fit="cover" class="attachment-img" preview-teleported />
              <div v-else class="attachment-img attachment-placeholder">
                <el-icon class="is-loading"><Loading /></el-icon>
              </div>
              <el-icon class="attachment-remove" @click="attachments.splice(attIndex, 1)"><Close /></el-icon>
            </div>
          </div>
          <el-input
            v-model="input"
            type="textarea"
            :rows="2"
            resize="none"
            :disabled="sending || speechListening"
            :placeholder="speechListening ? '正在聆听，说完后点击麦克风结束…' : (imageGeneration ? '描述想生成的图片（每次生成一张，不支持图片编辑）' : '输入消息，Enter 发送，Shift+Enter 换行，可直接粘贴图片')"
            @keydown.enter.exact.prevent="handleSend"
            @paste="handlePaste"
          />
          <el-tooltip :content="speechListening ? '结束语音输入' : speechTip" placement="top">
            <el-button
              class="voice-trigger"
              circle
              size="small"
              text
              :type="speechListening ? 'danger' : 'default'"
              :class="{ 'voice-listening': speechListening }"
              :disabled="sending"
              :aria-label="speechListening ? '结束语音输入' : '语音输入'"
              :aria-pressed="speechListening"
              @click="toggleSpeechInput"
            >
              <span v-if="speechListening" ref="voiceWaveRef" class="voice-wave" :class="{ 'is-fallback': !voiceVisualizing }" aria-hidden="true">
                <span v-for="bar in 5" :key="bar" class="voice-wave-bar" />
              </span>
              <el-icon v-else><Microphone /></el-icon>
            </el-button>
          </el-tooltip>
        </div>
        <div class="input-actions">
          <el-tooltip :content="visionTip" placement="top">
            <!-- 包一层 span：el-upload 在禁用态不响应点击，tooltip 需要可悬停的宿主 -->
            <span class="upload-host">
              <el-upload
                action="#"
                :show-file-list="false"
                :http-request="uploadImage"
                :before-upload="checkBeforeUpload"
                accept="image/png,image/jpeg,image/gif,image/bmp"
                multiple
                :disabled="!visionEnabled || sending"
              >
                <el-button :icon="Picture" :disabled="!visionEnabled || sending">图片</el-button>
              </el-upload>
            </span>
          </el-tooltip>
          <el-button v-if="sending" @click="handleStop">
            <el-icon class="mr-4"><CircleClose /></el-icon>停止
          </el-button>
          <el-button type="primary" :loading="sending" :disabled="!modelId" @click="handleSend">
            <el-icon class="mr-4"><Promotion /></el-icon>发送
          </el-button>
        </div>
      </div>
      </template>
    </el-card>
    <el-image-viewer v-if="previewImages.length" :url-list="previewImages" :initial-index="previewIndex"
                     teleported hide-on-click-modal @close="previewImages = []" />
    <OfficePreview v-if="officeFile" :file="officeFile" @close="officeFile = null" />
  </div>
</template>

<script setup name="AiChat">
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick, defineAsyncComponent } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, ChatDotRound, CircleClose, CircleCheckFilled, Promotion, Picture, Loading, Close, Delete, Microphone, ArrowRight } from '@element-plus/icons-vue'
import { optionselectModel } from '@/api/ai/model'
import { optionselectSkill } from '@/api/ai/skill'
import { listConversation, getMessages, delConversation } from '@/api/ai/conversation'
import { gatewayChatStream, stopGatewayChat, uploadChatImage } from '@/api/ai/gateway'
import { renderMarkdown } from '@/utils/markdown'
import { getServerUrl } from '@/utils/ruoyi'
import { useUserStore } from '@/store/modules/user'

// 与后端 AiModelType.gatewayChat 白名单一致的可对话模型类型
const CHAT_TYPES = ['chat', 'reasoning', 'completion', 'multimodal', 'image']
const MODEL_TYPE_TEXT = {
  chat: '对话(chat)',
  reasoning: '推理(reasoning)',
  completion: '文本生成(completion)',
  multimodal: '多模态(multimodal)',
  image: '图像生成(image)'
}
function modelTypeText(type) {
  return MODEL_TYPE_TEXT[type] || type
}
// 思考档位：后端不翻译、原样透传给厂商，所以这里保留厂商原词，只加中文说明。
// 留空=请求体里压根不带该字段，不认识它的厂商也不会因此报 400
const REASONING_LEVELS = ['minimal', 'low', 'medium', 'high']
const REASONING_TEXT = { minimal: '最少 (minimal)', low: '少 (low)', medium: '中 (medium)', high: '多 (high)' }
function reasoningText(level) {
  return REASONING_TEXT[level] || level
}
// 思考耗时文案：正文已出则定格在「用时」，还在思考就跟着计时跳动；历史消息没有时间信息，返回空即不显示
function thinkingLabel(msg) {
  const seconds = msg.thinkSeconds != null ? msg.thinkSeconds : (msg.streaming && !msg.content ? msg.elapsed : null)
  if (seconds == null) return ''
  return seconds < 1 ? '不足 1 秒' : seconds.toFixed(1) + ' 秒'
}
// 图片输入上限：与后端 cangshu.ai.gateway.vision.* 同值，前端只是提前拦一次，最终以服务端校验为准
const MAX_IMAGES = 4
const MAX_IMAGE_MB = 8
// 会话ID按登录用户隔离存储：避免切换用户后残留上一个用户的 conversationId
// 触发 /messages 越权查询（后端返回“会话不存在或无权操作”）
const userStore = useUserStore()
function cidStorageKey() {
  return 'ai_chat_conversation_id:' + (userStore.name || 'anon')
}

const conversations = ref([])
const convLoading = ref(false)
const models = ref([])
const skills = ref([])
const defaultModelId = ref(null)
const sessions = ref([])
const activeSessionId = ref('')
const messagesRef = ref(null)
const previewImages = ref([])
const previewIndex = ref(0)
// Office 预览组件按需加载：docx/xlsx 渲染库体积大，只在第一次点开文档时才拉取
const OfficePreview = defineAsyncComponent(() => import('@/components/OfficePreview/index.vue'))
const officeFile = ref(null)
const speechListening = ref(false)
const voiceVisualizing = ref(false)
const voiceWaveRef = ref(null)
const speechSupported = computed(() => typeof window !== 'undefined' && !!(window.SpeechRecognition || window.webkitSpeechRecognition))
const speechTip = computed(() => speechSupported.value ? '语音输入（普通话）' : '当前浏览器不支持语音识别，请使用 Chrome 或 Edge')
const activeSession = computed(() => sessions.value.find((session) => session.id === activeSessionId.value) || null)
const messages = computed(() => activeSession.value?.messages || [])
const attachments = computed(() => activeSession.value?.attachments || [])
const sending = computed(() => activeSession.value?.sending || false)
const conversationId = computed({
  get: () => activeSession.value?.conversationId || '',
  set: (value) => { if (activeSession.value) activeSession.value.conversationId = value }
})
const modelId = computed({
  get: () => activeSession.value?.modelId || null,
  set: (value) => { if (activeSession.value) activeSession.value.modelId = value }
})
const temperature = computed({
  get: () => activeSession.value?.temperature ?? null,
  set: (value) => { if (activeSession.value) activeSession.value.temperature = value }
})
const systemPrompt = computed({
  get: () => activeSession.value?.systemPrompt || '',
  set: (value) => { if (activeSession.value) activeSession.value.systemPrompt = value }
})
const skillId = computed({
  get: () => activeSession.value?.skillId || null,
  set: (value) => { if (activeSession.value) activeSession.value.skillId = value }
})
const reasoningEffort = computed({
  get: () => activeSession.value?.reasoningEffort || null,
  set: (value) => { if (activeSession.value) activeSession.value.reasoningEffort = value }
})
const input = computed({
  get: () => activeSession.value?.input || '',
  set: (value) => { if (activeSession.value) activeSession.value.input = value }
})
const imageGeneration = computed(() => models.value.find((m) => m.id === modelId.value)?.modelType === 'image')
let attachSeq = 0
let sessionSeq = 0
const streamControllers = new Map()
let speechRecognition = null
let speechSessionId = null
let speechBaseInput = ''
let speechPrefix = ''
let speechFinalText = ''
let speechHasResult = false
let voiceStream = null
let voiceAudioContext = null
let voiceAnalyser = null
let voiceFrame = null

const chatModels = computed(() => models.value.filter((m) => CHAT_TYPES.includes(m.modelType)))
// 图片只有多模态模型能认（后端 resolveRoute 同样按 modelType 把关），选错模型时提前禁用入口并说明原因
const visionEnabled = computed(() => {
  const model = models.value.find((m) => m.id === modelId.value)
  return !!model && model.modelType === 'multimodal'
})
const visionTip = computed(() =>
  visionEnabled.value
    ? `上传图片给模型看（最多 ${MAX_IMAGES} 张、单张不超过 ${MAX_IMAGE_MB}MB，也可直接粘贴）`
    : '当前模型不是多模态模型，无法识别图片，请在上方改选多模态(multimodal)类型的模型'
)

function createSession(options = {}) {
  const session = reactive({
    id: 'chat-session-' + ++sessionSeq,
    conversationId: options.conversationId || '',
    title: options.title || '新会话',
    messages: options.messages || [],
    input: '',
    attachments: [],
    modelId: options.modelId || defaultModelId.value,
    temperature: null,
    systemPrompt: '',
    skillId: null,
    reasoningEffort: options.reasoningEffort || null,
    sending: false,
    // 本次流式发送的客户端链路ID：点「停止」时凭它通知服务端取消，关闭页面只断开连接服务端会继续输出
    requestId: '',
    loading: !!options.loading,
    unread: false
  })
  sessions.value.push(session)
  if (options.activate !== false) activateSession(session)
  return session
}

function activateSession(session) {
  if (!session) return
  if (activeSessionId.value !== session.id) stopSpeechInput()
  activeSessionId.value = session.id
  session.unread = false
  if (session.conversationId) localStorage.setItem(cidStorageKey(), session.conversationId)
  else localStorage.removeItem(cidStorageKey())
  nextTick(scrollToBottom)
}

function findSessionByConversationId(id) {
  return sessions.value.find((session) => session.conversationId === id)
}

function isSessionUnread(id) {
  return !!findSessionByConversationId(id)?.unread
}

function isSessionSending(id) {
  return !!findSessionByConversationId(id)?.sending
}

function removeSession(session) {
  const controller = streamControllers.get(session.id)
  if (controller) controller.abort()
  streamControllers.delete(session.id)
  const index = sessions.value.indexOf(session)
  if (index >= 0) sessions.value.splice(index, 1)
  if (activeSessionId.value === session.id) {
    const next = sessions.value[Math.min(index, sessions.value.length - 1)]
    if (next) activateSession(next)
    else createSession()
  }
}

// 上传地址补服务前缀（外链原样用）
function imageUrl(url) {
  if (!url) return ''
  return url.startsWith('http') ? url : getServerUrl() + url
}

// ai_message.images 存的是地址数组的 JSON 串，坏数据一律当没图（回看历史不该因一列脏值报错）
function parseImages(raw) {
  if (!raw) return []
  try {
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed.filter((url) => typeof url === 'string' && url) : []
  } catch (e) {
    return []
  }
}

function checkBeforeUpload(file, session = activeSession.value) {
  if (!session) return false
  if (!file.type.startsWith('image/')) {
    ElMessage.warning('只能上传图片文件')
    return false
  }
  if (file.size > MAX_IMAGE_MB * 1024 * 1024) {
    ElMessage.warning(`单张图片不能超过 ${MAX_IMAGE_MB}MB`)
    return false
  }
  if (session.attachments.length >= MAX_IMAGES) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片`)
    return false
  }
  return true
}

// 自定义上传：走通用上传接口拿地址，成功后就地回填缩略图，失败不留残项
async function uploadImage(options, session = activeSession.value) {
  if (!session) return
  const uid = ++attachSeq
  session.attachments.push({ uid, url: '' })
  try {
    const res = await uploadChatImage(options.file)
    const url = res && res.data ? res.data.url : ''
    const target = session.attachments.find((item) => item.uid === uid)
    if (!target) return
    if (!url) {
      session.attachments.splice(session.attachments.indexOf(target), 1)
      ElMessage.error('图片上传失败：未返回图片地址')
      return
    }
    target.url = url
  } catch (e) {
    const target = session.attachments.find((item) => item.uid === uid)
    if (target) session.attachments.splice(session.attachments.indexOf(target), 1)
    ElMessage.error('图片上传失败，请重试')
  }
}

const SPEECH_ERRORS = {
  'not-allowed': '麦克风权限被拒绝，请在浏览器地址栏中允许麦克风访问',
  'service-not-allowed': '浏览器语音识别服务不可用，请检查系统语音服务设置',
  'audio-capture': '未检测到可用的麦克风，请检查设备连接',
  'network': '语音识别网络异常，请检查网络后重试',
  'language-not-supported': '当前浏览器不支持普通话语音识别',
  'no-speech': '没有听到声音，请靠近麦克风后重试'
}

async function startVoiceVisualizer() {
  if (!navigator.mediaDevices?.getUserMedia) return
  const AudioContextClass = window.AudioContext || window.webkitAudioContext
  if (!AudioContextClass) return
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true })
    if (!speechListening.value) {
      stream.getTracks().forEach((track) => track.stop())
      return
    }
    voiceStream = stream
    voiceAudioContext = new AudioContextClass()
    const source = voiceAudioContext.createMediaStreamSource(stream)
    voiceAnalyser = voiceAudioContext.createAnalyser()
    voiceAnalyser.fftSize = 256
    voiceAnalyser.smoothingTimeConstant = 0.75
    source.connect(voiceAnalyser)
    voiceVisualizing.value = true
    const frequencyData = new Uint8Array(voiceAnalyser.frequencyBinCount)
    const bands = [[1, 3], [3, 6], [6, 10], [10, 16], [16, 24]]
    const draw = () => {
      if (!voiceAnalyser) return
      if (!voiceWaveRef.value) {
        voiceFrame = requestAnimationFrame(draw)
        return
      }
      voiceAnalyser.getByteFrequencyData(frequencyData)
      const bars = voiceWaveRef.value.children
      bands.forEach(([start, end], index) => {
        let total = 0
        for (let i = start; i < end; i++) total += frequencyData[i]
        const level = Math.pow(total / (end - start) / 255, 0.7)
        if (bars[index]) bars[index].style.transform = `scaleY(${0.2 + level * 0.8})`
      })
      voiceFrame = requestAnimationFrame(draw)
    }
    draw()
  } catch (e) {
    stopVoiceVisualizer()
  }
}

function stopVoiceVisualizer() {
  voiceVisualizing.value = false
  if (voiceFrame !== null) cancelAnimationFrame(voiceFrame)
  voiceFrame = null
  voiceAnalyser = null
  if (voiceStream) voiceStream.getTracks().forEach((track) => track.stop())
  voiceStream = null
  if (voiceAudioContext) voiceAudioContext.close().catch(() => {})
  voiceAudioContext = null
}

function toggleSpeechInput() {
  if (speechListening.value) {
    stopSpeechInput()
    return
  }
  if (sending.value) return ElMessage.warning('请先停止当前输出')
  if (!speechSupported.value) return ElMessage.warning('当前浏览器不支持语音识别，请使用 Chrome 或 Edge')

  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
  const recognition = new SpeechRecognition()
  speechRecognition = recognition
  speechSessionId = activeSession.value.id
  speechBaseInput = input.value
  speechPrefix = speechBaseInput ? speechBaseInput + (/\s$/.test(speechBaseInput) ? '' : ' ') : ''
  speechFinalText = ''
  speechHasResult = false
  recognition.lang = 'zh-CN'
  recognition.continuous = true
  recognition.interimResults = true
  recognition.maxAlternatives = 1
  recognition.onresult = (event) => {
    let interim = ''
    for (let i = event.resultIndex; i < event.results.length; i++) {
      const result = event.results[i]
      if (result.isFinal) speechFinalText += result[0].transcript
      else interim += result[0].transcript
    }
    speechHasResult = true
    const session = sessions.value.find((item) => item.id === speechSessionId)
    if (session) session.input = speechPrefix + speechFinalText + (interim ? (speechFinalText ? ' ' : '') + interim : '')
  }
  recognition.onerror = (event) => {
    if (event.error !== 'aborted') ElMessage.warning(SPEECH_ERRORS[event.error] || '语音识别失败，请重试')
  }
  recognition.onend = () => {
    speechListening.value = false
    speechRecognition = null
    stopVoiceVisualizer()
    const session = sessions.value.find((item) => item.id === speechSessionId)
    if (!speechHasResult && session) session.input = speechBaseInput
    speechSessionId = null
  }
  try {
    recognition.start()
    speechListening.value = true
    startVoiceVisualizer()
  } catch (e) {
    speechRecognition = null
    speechSessionId = null
    speechListening.value = false
    input.value = speechBaseInput
    ElMessage.error('无法启动语音识别，请检查麦克风权限后重试')
  }
}

function stopSpeechInput() {
  const recognition = speechRecognition
  if (!recognition) return
  speechRecognition = null
  try {
    recognition.stop()
  } catch (e) {}
}

// 截图/文件直接粘贴进输入框：拦截粘贴事件转成上传，避免半截 data: 文本落进输入框
function handlePaste(event) {
  const session = activeSession.value
  if (!session || !visionEnabled.value || session.sending) return
  const items = event.clipboardData && event.clipboardData.items
  if (!items) return
  const files = []
  for (const item of items) {
    if (item.kind === 'file' && item.type.startsWith('image/')) {
      const file = item.getAsFile()
      if (file) files.push(file)
    }
  }
  if (!files.length) return
  event.preventDefault()
  files.forEach((file) => {
    if (checkBeforeUpload(file, session)) uploadImage({ file }, session)
  })
}

function nvl(v) {
  return v == null ? '-' : v
}

function onContentLoad(e) {
  if (e.target.tagName === 'IMG') scrollToBottom()
}

// 事件委托：v-html 渲染的代码块不在 Vue 响应式内，复制按钮靠容器点击代理处理
function onContentClick(e) {
  if (e.target.tagName === 'IMG' && e.target.getAttribute('src')) {
    e.preventDefault()
    const images = Array.from(e.currentTarget.querySelectorAll('img[src]'))
    previewIndex.value = images.indexOf(e.target)
    previewImages.value = images.map((img) => img.src)
    return
  }
  // AI 产出的 Office 文档拦下来在弹窗里预览；PDF 等其余文件保持链接自身的新标签打开
  const anchor = e.target.closest('a[href]')
  if (anchor) {
    const path = (anchor.getAttribute('href') || '').split(/[?#]/)[0]
    const ext = path.slice(path.lastIndexOf('.') + 1).toLowerCase()
    if (path.includes('/profile/') && (ext === 'docx' || ext === 'xlsx')) {
      e.preventDefault()
      const fileName = decodeURIComponent(path.slice(path.lastIndexOf('/') + 1))
      officeFile.value = { url: anchor.href, name: anchor.textContent.trim() || fileName }
    }
    return
  }
  const btn = e.target.closest('.code-copy')
  if (!btn) return
  const code = btn.closest('.code-block')?.querySelector('code')
  if (code) copyCode(code.innerText, btn)
}

// 复制代码块内容（优先异步 Clipboard API，失败降级为 execCommand），并就地反馈
async function copyCode(text, btn) {
  let ok = false
  try {
    await navigator.clipboard.writeText(text)
    ok = true
  } catch (e) {
    const ta = document.createElement('textarea')
    ta.value = text
    ta.style.position = 'fixed'
    ta.style.opacity = '0'
    document.body.appendChild(ta)
    ta.select()
    try {
      ok = document.execCommand('copy')
    } catch (err) {
      ok = false
    }
    document.body.removeChild(ta)
  }
  if (btn) {
    btn.textContent = ok ? '已复制' : '复制失败'
    setTimeout(() => {
      if (btn) btn.textContent = '复制'
    }, 1500)
  } else {
    ok ? ElMessage.success('已复制到剪贴板') : ElMessage.error('复制失败')
  }
}

function loadModels() {
  optionselectModel().then((res) => {
    models.value = res.data || []
    if (!defaultModelId.value && chatModels.value.length) defaultModelId.value = chatModels.value[0].id
    sessions.value.forEach((session) => {
      if (!session.modelId && defaultModelId.value) session.modelId = defaultModelId.value
    })
  })
}

function loadSkills() {
  optionselectSkill().then((res) => {
    skills.value = res.data || []
    // 会话引用的技能可能已在技能页删除/停用：下拉里找不到就清掉，避免带着坏 skillId 发送
    sessions.value.forEach((session) => {
      if (session.skillId && !skills.value.some((s) => s.id === session.skillId)) session.skillId = null
    })
  }).catch(() => {
    skills.value = []
  })
}

function loadConversations() {
  convLoading.value = true
  return listConversation({ pageNum: 1, pageSize: 50 })
    .then((res) => {
      conversations.value = res.data.rows || []
    })
    .finally(() => {
      convLoading.value = false
    })
}

// 打开历史会话：已开启的会话直接切换过去，未开启的拉取消息后新建一个会话面板
function handleOpenConversation(conv) {
  const opened = findSessionByConversationId(conv.conversationId)
  if (opened) {
    activateSession(opened)
    return
  }
  const session = createSession({
    conversationId: conv.conversationId,
    title: conv.title,
    modelId: conv.modelId || defaultModelId.value,
    loading: true
  })
  getMessages(conv.conversationId)
    .then((res) => {
      session.messages = (res.data || [])
        .filter((m) => m.msgRole === 'user' || m.msgRole === 'assistant')
        .map((m) => ({
          role: m.msgRole,
          content: m.content,
          images: parseImages(m.images),
          // 历史里的思考是落库整段（多轮已按空行分隔），不再拆轮次，也默认收起避免刷屏
          rounds: m.reasoning ? [{ round: 0, text: m.reasoning }] : [],
          thinkingOpen: false,
          meta:
            m.msgRole === 'assistant' && m.totalTokens != null
              ? { engine: m.engine, promptTokens: m.promptTokens, completionTokens: m.completionTokens, totalTokens: m.totalTokens }
              : null
        }))
      session.loading = false
      if (activeSessionId.value === session.id) scrollToBottom(session)
    })
    .catch(() => {
      session.loading = false
      ElMessage.error('加载会话消息失败')
    })
}

function handleNewChat() {
  // 没有标签栏兜底了，空会话找不着也关不掉：全局复用一个空白会话，别让它越积越多
  const blank = sessions.value.find((session) => !session.conversationId && !session.messages.length)
  if (blank) {
    activateSession(blank)
    return
  }
  createSession()
  loadConversations()
}

// 删除会话：走 /ai/conversation/{id} 连带清除消息与服务端记忆；删的是当前打开会话时回到新会话视图
function handleDeleteConversation(conv) {
  ElMessageBox.confirm('删除会话将连带清除其全部消息与服务器端记忆，是否继续？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  })
    .then(() => delConversation(conv.id))
    .then(() => {
      ElMessage.success('删除成功')
      const session = findSessionByConversationId(conv.conversationId)
      if (session) removeSession(session)
      loadConversations()
    })
    .catch(() => {})
}

function newRequestId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  return 'chat-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12)
}

// 新会话ID同样本地预生成（网关接受客户端传入的 conversationId）：服务端在流开始时就预建会话记录，
// 本地从一开始就知道 ID，首包到达前切走再回来，也能凭 ID 对回这个在跑的会话而不是开出重复面板
function newConversationId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') return crypto.randomUUID()
  return 'conv-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 12)
}

function handleSend() {
  const session = activeSession.value
  if (!session || session.sending) return
  const prompt = session.input.trim()
  stopSpeechInput()
  if (!prompt && !session.attachments.length) return
  if (!session.modelId) return ElMessage.warning('请先选择模型')
  if (!prompt) return ElMessage.warning('请补充想问的内容')
  if (session.attachments.some((item) => !item.url)) return ElMessage.warning('还有图片在上传，稍等一下再发送')
  const images = session.attachments.map((item) => item.url)
  if (images.length && !visionEnabled.value) return ElMessage.warning('当前模型不支持图片，请改选多模态模型')

  session.messages.push({ role: 'user', content: prompt, images })
  // 新会话在发送时就定下 conversationId（服务端据此预建会话记录，列表入口第一时间出现）
  if (!session.conversationId) {
    session.conversationId = newConversationId()
    localStorage.setItem(cidStorageKey(), session.conversationId)
  }
  const assistant = reactive({ role: 'assistant', content: '', rounds: [], thinkingOpen: true, elapsed: 0, thinkSeconds: null, streaming: true, finished: false, generatingImage: imageGeneration.value, meta: null, error: null, truncated: false })
  // 思考耗时按秒跳动：用户看到「正在思考 12.3 秒」至少知道没卡死，比任何提示文案都更能消解「反应慢」的错觉
  const startedAt = Date.now()
  const ticker = setInterval(() => { assistant.elapsed = (Date.now() - startedAt) / 1000 }, 200)
  session.messages.push(assistant)
  if (!session.conversationId && session.title === '新会话') {
    session.title = prompt.slice(0, 18) + (prompt.length > 18 ? '…' : '')
  }
  session.input = ''
  session.attachments = []
  session.sending = true
  session.unread = false
  const requestId = newRequestId()
  session.requestId = requestId
  let listRefreshed = false
  scrollToBottom(session)

  const controller = gatewayChatStream(
    {
      requestId,
      modelId: session.modelId,
      conversationId: session.conversationId || undefined,
      systemPrompt: session.systemPrompt || undefined,
      skillId: session.skillId || undefined,
      prompt,
      temperature: session.temperature ?? undefined,
      reasoningEffort: session.reasoningEffort || undefined,
      images: images.length ? images : undefined
    },
    {
      onEvent(ev) {
        // 首包一到（含心跳）就刷一次列表：服务端在流开始时已预建会话记录，让它第一时间出现在左侧——
        // 左侧列表是唯一的会话入口，慢一步切走就再也回不到这个在跑的流
        if (!listRefreshed) {
          listRefreshed = true
          loadConversations()
        }
        if (ev.heartbeat) return
        if (ev.conversationId && !session.conversationId) {
          session.conversationId = ev.conversationId
          if (activeSessionId.value === session.id) localStorage.setItem(cidStorageKey(), ev.conversationId)
        }
        if (!ev.done) {
          if (ev.thinking) {
            // 按 thinkingRound 分段：多轮工具调用每轮各有一段思考，混成一段就看不出哪段对应哪次工具调用
            let round = assistant.rounds[assistant.rounds.length - 1]
            if (!round || round.round !== ev.thinkingRound) {
              round = { round: ev.thinkingRound ?? assistant.rounds.length, text: '' }
              assistant.rounds.push(round)
            }
            round.text += ev.thinking
          }
          if (ev.delta) {
            // 正文一出现就把思考收起、耗时定格，版面让给答案
            if (!assistant.content && assistant.thinkSeconds == null) {
              assistant.thinkSeconds = (Date.now() - startedAt) / 1000
              assistant.thinkingOpen = false
            }
            assistant.content += ev.delta
          }
          scrollToBottom(session)
        } else {
          assistant.meta = {
            engine: ev.engine,
            promptTokens: ev.promptTokens,
            completionTokens: ev.completionTokens,
            totalTokens: ev.totalTokens,
            costTime: ev.costTime
          }
          // 服务端自动续写仍未补全：标记截断，提示用户手动回复「继续」
          assistant.truncated = !!ev.truncated
        }
      },
      onError(msg) {
        assistant.error = msg
        ElMessage.error(msg)
      },
      onFinish() {
        clearInterval(ticker)
        // 只思考没出正文（被中断/报错）也要给个耗时收尾，否则计时器会永远跳下去
        if (assistant.thinkSeconds == null && assistant.rounds.length) {
          assistant.thinkSeconds = (Date.now() - startedAt) / 1000
        }
        assistant.streaming = false
        session.sending = false
        if (session.requestId === requestId) session.requestId = ''
        streamControllers.delete(session.id)
        if (!controller.signal.aborted && activeSessionId.value !== session.id) {
          session.unread = true
          assistant.finished = true
        }
        loadConversations()
      }
    }
  )
  streamControllers.set(session.id, controller)
}

function handleStop() {
  const session = activeSession.value
  if (!session) return
  const controller = streamControllers.get(session.id)
  // 必须先调停止接口再断开本地连接：只断开连接等同于关闭页面，服务端会继续把回答生成完
  if (session.requestId) stopGatewayChat(session.requestId).catch(() => {})
  if (controller) controller.abort()
}

function scrollToBottom(session = activeSession.value) {
  if (!session || session.id !== activeSessionId.value) return
  nextTick(() => {
    const el = messagesRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

onBeforeUnmount(() => {
  stopVoiceVisualizer()
  stopSpeechInput()
  for (const controller of streamControllers.values()) controller.abort()
  streamControllers.clear()
})

onMounted(() => {
  loadModels()
  loadSkills()
  createSession()
  loadConversations().then(() => {
    const stored = localStorage.getItem(cidStorageKey())
    if (!stored) return
    const owned = conversations.value.find((c) => c.conversationId === stored)
    if (!owned) {
      localStorage.removeItem(cidStorageKey())
      return
    }
    sessions.value = []
    handleOpenConversation(owned)
  })
})
</script>

<style scoped>
.chat-container {
  display: flex;
  gap: 12px;
  /* 84px = navbar 50 + tags-view 34：正好占满头部以下的可视区，页面级不再出滚动条 */
  height: calc(100vh - 84px);
}
.conv-panel {
  width: 260px;
  flex: none;
  height: 100%;
}
.conv-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.conv-list {
  flex: 1;
  overflow-y: auto;
}
.conv-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}
.conv-main {
  flex: 1;
  min-width: 0;
}
.conv-unread,
.conv-status {
  flex: none;
  font-size: 16px;
}
.conv-unread {
  color: var(--el-color-success);
}
.conv-status {
  color: var(--el-color-primary);
}
.conv-del {
  flex: none;
  padding: 1px;
  border-radius: 4px;
  color: var(--el-text-color-secondary);
  visibility: hidden;
}
.conv-item:hover .conv-del {
  visibility: visible;
}
.conv-del:hover {
  color: var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}
.conv-item:hover {
  background: var(--el-fill-color-light);
}
.conv-item.active {
  background: var(--el-color-primary-light-9);
}
.conv-title {
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.conv-time {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.chat-panel {
  flex: 1;
  height: 100%;
  min-width: 0;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  flex-wrap: wrap;
}
.flex-spacer {
  flex: 1;
}
.messages {
  flex: 1;
  /* 卡片体是 flex column：靠 min-height:0 才能收缩，滚动只发生在消息区 */
  min-height: 0;
  overflow-y: auto;
  padding: 16px;
}
.welcome {
  text-align: center;
  color: var(--el-text-color-secondary);
  padding-top: 60px;
}
.msg-row {
  display: flex;
  margin-bottom: 12px;
}
.msg-row.user {
  justify-content: flex-end;
}
.bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 10px;
  font-size: 14px;
  line-height: 1.6;
}
.msg-row.user .bubble {
  background: var(--el-color-primary);
  color: #fff;
}
.msg-row.assistant .bubble {
  background: var(--el-fill-color-light);
}
/* 思考区：与正文同样宽但弱化处理，让用户一眼分清「在想」和「答完」 */
.thinking {
  margin-bottom: 8px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  background: var(--el-fill-color-blank);
  overflow: hidden;
}
.thinking-head {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  cursor: pointer;
  user-select: none;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.thinking-head:hover {
  background: var(--el-fill-color-light);
}
.thinking-caret {
  transition: transform 0.2s;
}
.thinking-caret.is-open {
  transform: rotate(90deg);
}
.thinking-time {
  margin-left: auto;
  font-variant-numeric: tabular-nums;
  font-size: 12px;
}
.thinking-body {
  padding: 2px 10px 8px;
  border-top: 1px dashed var(--el-border-color-lighter);
}
.thinking-round + .thinking-round {
  margin-top: 6px;
}
.thinking-round-tag {
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}
.thinking-text {
  /* 思考文本按原样换行显示，不参与 Markdown 解析 */
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
  max-height: 260px;
  overflow-y: auto;
}
.content {
  white-space: pre-wrap;
  word-break: break-word;
}
/* Markdown 内容：v-html 渲染的子节点不带 scoped 属性，必须用 :deep() 命中 */
.markdown-body {
  white-space: normal;
}
.markdown-body :deep(> div > :first-child) {
  margin-top: 0;
}
.markdown-body :deep(p) {
  margin: 0 0 10px;
  line-height: 1.7;
}
.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  margin: 0 0 10px;
  padding-left: 24px;
}
.markdown-body :deep(li) {
  margin: 3px 0;
  line-height: 1.7;
}
.markdown-body :deep(li) :deep(p) {
  margin: 0;
}
.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4),
.markdown-body :deep(h5),
.markdown-body :deep(h6) {
  margin: 14px 0 8px;
  font-weight: 600;
  line-height: 1.4;
}
.markdown-body :deep(h1) { font-size: 1.5em; }
.markdown-body :deep(h2) { font-size: 1.3em; }
.markdown-body :deep(h3) { font-size: 1.15em; }
.markdown-body :deep(a) {
  color: var(--el-color-primary);
  text-decoration: none;
}
.markdown-body :deep(a:hover) {
  text-decoration: underline;
}
.markdown-body :deep(blockquote) {
  margin: 8px 0;
  padding: 4px 12px;
  border-left: 3px solid var(--el-border-color);
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-light);
  border-radius: 0 4px 4px 0;
}
.markdown-body :deep(hr) {
  border: none;
  border-top: 1px solid var(--el-border-color-lighter);
  margin: 12px 0;
}
.markdown-body :deep(table) {
  border-collapse: collapse;
  margin: 10px 0;
  display: block;
  overflow-x: auto;
  max-width: 100%;
}
.markdown-body :deep(th),
.markdown-body :deep(td) {
  border: 1px solid var(--el-border-color);
  padding: 6px 12px;
  text-align: left;
}
.markdown-body :deep(th) {
  background: var(--el-fill-color-light);
  font-weight: 600;
}
.markdown-body :deep(img) {
  max-width: 100%;
  max-height: 360px;
  object-fit: contain;
  border-radius: 6px;
  cursor: zoom-in;
}
/* 行内代码（非代码块内的 code） */
.markdown-body :deep(:not(pre) > code) {
  background: rgba(128, 128, 160, 0.18);
  color: var(--el-color-danger);
  padding: 1px 5px;
  border-radius: 4px;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  font-size: 0.9em;
}
/* 代码块 */
.markdown-body :deep(.code-block) {
  margin: 10px 0;
  border-radius: 8px;
  overflow: hidden;
  background: #1e1e2e;
  border: 1px solid #303044;
}
.markdown-body :deep(.code-head) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 10px;
  background: #2a2a3c;
  font-size: 12px;
}
.markdown-body :deep(.code-lang) {
  color: #9aa0c0;
  font-family: Consolas, Monaco, monospace;
}
.markdown-body :deep(.code-copy) {
  border: none;
  background: transparent;
  color: #9aa0c0;
  cursor: pointer;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 4px;
}
.markdown-body :deep(.code-copy:hover) {
  background: #3a3a52;
  color: #fff;
}
.markdown-body :deep(.code-pre) {
  margin: 0;
  padding: 12px;
  overflow-x: auto;
  font-size: 13px;
  line-height: 1.55;
}
.markdown-body :deep(.code-pre code.hljs) {
  background: transparent;
  padding: 0;
  font-family: Consolas, Monaco, 'Courier New', monospace;
  white-space: pre;
}
.cursor {
  animation: blink 1s infinite;
}
@keyframes blink {
  50% {
    opacity: 0;
  }
}
.reply-finished {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  color: var(--el-color-success);
  font-size: 12px;
}
.msg-error {
  color: var(--el-color-danger);
  font-size: 12px;
  margin-top: 6px;
}
.msg-truncated {
  color: var(--el-color-warning);
  font-size: 12px;
  margin-top: 6px;
}
.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 8px;
}
.input-bar {
  border-top: 1px solid var(--el-border-color-lighter);
  padding: 10px 14px;
  display: flex;
  gap: 10px;
  align-items: flex-end;
}
.input-actions {
  display: flex;
  gap: 8px;
}
.voice-wave {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 24px;
  height: 16px;
  margin-right: 4px;
  vertical-align: middle;
}
.voice-trigger .voice-wave {
  width: 16px;
  gap: 1px;
  margin: 0;
}
.voice-wave-bar {
  width: 2px;
  height: 14px;
  border-radius: 2px;
  background: currentColor;
  transform: scaleY(0.25);
  transition: transform 80ms linear;
}
.voice-trigger .voice-wave-bar {
  width: 1px;
  height: 11px;
}
.voice-wave.is-fallback .voice-wave-bar {
  animation: voice-wave-fallback 0.7s ease-in-out infinite alternate;
}
.voice-wave.is-fallback .voice-wave-bar:nth-child(2) { animation-delay: -0.45s; }
.voice-wave.is-fallback .voice-wave-bar:nth-child(3) { animation-delay: -0.2s; }
.voice-wave.is-fallback .voice-wave-bar:nth-child(4) { animation-delay: -0.55s; }
.voice-wave.is-fallback .voice-wave-bar:nth-child(5) { animation-delay: -0.35s; }
@keyframes voice-wave-fallback {
  from { transform: scaleY(0.25); }
  to { transform: scaleY(1); }
}
.voice-listening :deep(.el-icon) {
  animation: voice-pulse 1.2s ease-in-out infinite;
}
@keyframes voice-pulse {
  50% {
    opacity: 0.35;
  }
}
.mr-4 {
  margin-right: 4px;
}
.input-main {
  flex: 1;
  min-width: 0;
  position: relative;
}
.input-main :deep(.el-textarea__inner) {
  padding-right: 44px;
}
.voice-trigger {
  position: absolute;
  right: 8px;
  bottom: 8px;
  z-index: 1;
  width: 28px;
  height: 28px;
  padding: 0;
  background: var(--el-bg-color);
}
.voice-trigger :deep(.el-icon) {
  font-size: 14px;
}
.upload-host {
  display: inline-flex;
}
.upload-host :deep(.el-upload) {
  display: inline-block;
}
/* 待发送图片：小方格 + 上传中占位 + 右上角删除 */
.attachments {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}
.attachment {
  position: relative;
  width: 68px;
  height: 68px;
}
.attachment-img,
.attachment-placeholder {
  width: 68px;
  height: 68px;
  border-radius: 6px;
  border: 1px solid var(--el-border-color);
  background: var(--el-fill-color-light);
}
.attachment-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--el-text-color-secondary);
}
.attachment-remove {
  position: absolute;
  top: -6px;
  right: -6px;
  padding: 2px;
  border-radius: 50%;
  background: var(--el-bg-color);
  color: var(--el-text-color-secondary);
  cursor: pointer;
}
.attachment-remove:hover {
  color: var(--el-color-danger);
}
/* 用户气泡里的图片：多张换行而不是撑开横向滚动，超出高度纵向滚 */
.user-images {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 220px;
  overflow-y: auto;
  margin-bottom: 6px;
}
.user-image {
  width: 112px;
  height: 112px;
  border-radius: 6px;
  cursor: zoom-in;
  background: var(--el-fill-color-light);
}
</style>
