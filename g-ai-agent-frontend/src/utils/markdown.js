import { marked } from 'marked'
import DOMPurify from 'dompurify'

// 配置 marked：开启 GFM 与换行转 <br>
marked.setOptions({
  gfm: true,
  breaks: true
})

// 配置 DOMPurify：所有 <a> 统一在新窗口打开并附加安全属性
DOMPurify.addHook('afterSanitizeAttributes', (node) => {
  if (node.tagName === 'A') {
    node.setAttribute('target', '_blank')
    node.setAttribute('rel', 'noopener noreferrer')
  }
})

/**
 * 将 Markdown 文本解析为安全的 HTML
 * - marked 解析为 HTML 片段
 * - dompurify 过滤 XSS，并统一链接新窗口打开
 *
 * @param {string} text Markdown 原文
 * @returns {string} 安全的 HTML 字符串
 */
export function renderMarkdown(text) {
  if (!text) return ''
  const html = marked.parse(text)
  return DOMPurify.sanitize(html)
}
