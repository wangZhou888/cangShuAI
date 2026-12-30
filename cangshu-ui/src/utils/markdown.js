import { marked } from 'marked'
import hljs from 'highlight.js'
import DOMPurify from 'dompurify'
import { getServerUrl } from '@/utils/ruoyi'
import 'highlight.js/styles/github-dark.css'

function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]))
}

// 代码高亮：命中语言用指定规则，否则自动识别，异常降级为转义纯文本
function highlight(code, lang) {
  try {
    if (lang && hljs.getLanguage(lang)) {
      return hljs.highlight(code, { language: lang, ignoreIllegals: true }).value
    }
    return hljs.highlightAuto(code).value
  } catch (e) {
    return escapeHtml(code)
  }
}

// /profile/ 是后端上传目录的匿名静态映射：相对地址要补接口前缀才拿得到文件，
// 模型有时也会直接给出带域名的绝对地址，两种都认
function fileUrl(href) {
  if (!href) return null
  if (href.startsWith('/profile/')) return getServerUrl() + href
  return /^https?:\/\//i.test(href) && href.includes('/profile/') ? href : null
}

// 自定义 code 渲染：输出「语言标签 + 复制按钮 + 高亮代码」结构，复制按钮用 data-copy 标记供事件委托识别
// 兼容 marked v13+ 的 token 形参与旧版 (code, infostring) 位置形参
const renderer = {
  image({ href, title, text }) {
    const src = fileUrl(href) || href
    return '<img src="' + escapeHtml(src) + '" alt="' + escapeHtml(text || '') + '"' +
      (title ? ' title="' + escapeHtml(title) + '"' : '') + ' />'
  },
  // 后端上传目录里的文件（AI 工具产出的文档等）强制新标签打开，避免点一次下载就把对话页切走。
  // 返回 false 让其余链接走 marked 默认实现（含它的 href 校验）
  link({ href, title, text, tokens, autolink }) {
    const url = fileUrl(href)
    if (!url) return false
    const label = autolink
      ? escapeHtml(text || '')
      : tokens ? this.parser.parseInline(tokens) : escapeHtml(text || '')
    return '<a href="' + escapeHtml(url) + '"' +
      (title ? ' title="' + escapeHtml(title) + '"' : '') +
      ' target="_blank" rel="noopener noreferrer">' + label + '</a>'
  },
  code(...args) {
    const arg = args[0]
    const text = typeof arg === 'string' ? arg : arg && arg.text != null ? arg.text : String(arg ?? '')
    const langRaw = typeof arg === 'string' ? args[1] : arg && arg.lang
    const lang = (langRaw || '').trim().split(/\s+/)[0]
    const html = highlight(text.replace(/\n$/, ''), lang)
    return (
      '<div class="code-block">' +
      '<div class="code-head">' +
      '<span class="code-lang">' + escapeHtml(lang || 'text') + '</span>' +
      '<button class="code-copy" type="button" data-copy>复制</button>' +
      '</div>' +
      '<pre class="code-pre"><code class="hljs">' + html + '</code></pre>' +
      '</div>'
    )
  }
}

// breaks：单换行转 <br>，贴合对话口吻；gfm：支持表格、删除线、任务列表
marked.use({ renderer, breaks: true, gfm: true })

/**
 * 将模型输出的 Markdown 渲染为净化后的 HTML 字符串（供 v-html 使用）。
 * 全程 DOMPurify 净化，防止模型返回的原始 HTML 造成 XSS。
 */
export function renderMarkdown(text) {
  if (!text) return ''
  const raw = marked.parse(text)
  // target 不在 DOMPurify 默认属性白名单里，不显式放行会把「新标签打开」净化掉，链接就在当前页跳转了
  return DOMPurify.sanitize(raw, { ADD_ATTR: ['data-copy', 'target'] })
}
