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

const SVG_PREV =
  '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7"/></svg>'
const SVG_NEXT =
  '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 5l7 7-7 7"/></svg>'

/**
 * 判断节点是否"纯图片块"，是则返回其中的 img 列表，否则返回 null
 * 纯图片块：单个 <img>，或仅由 <img>/<br>/空白文本构成的 <p>
 */
function onlyImages(node) {
  if (!node || node.nodeType !== 1) return null
  if (node.tagName === 'IMG') return [node]
  if (node.tagName !== 'P') return null
  const imgs = []
  for (const child of Array.from(node.childNodes)) {
    if (child.nodeType === 1 && child.tagName === 'IMG') imgs.push(child)
    else if (child.nodeType === 1 && child.tagName === 'BR') continue
    else if (child.nodeType === 3 && !child.textContent.trim()) continue
    else return null
  }
  return imgs.length ? imgs : null
}

/**
 * 把若干张图片组装成横向滑动轮播结构
 */
function buildCarousel(doc, imgs) {
  const wrap = doc.createElement('div')
  wrap.className = 'ic'

  const track = doc.createElement('div')
  track.className = 'ic-track'
  imgs.forEach((img) => {
    const slide = doc.createElement('div')
    slide.className = 'ic-slide'
    img.setAttribute('loading', 'lazy')
    img.setAttribute('draggable', 'false')
    // appendChild 会把 img 从原父节点移出
    slide.appendChild(img)
    track.appendChild(slide)
  })
  wrap.appendChild(track)

  if (imgs.length > 1) {
    const prev = doc.createElement('button')
    prev.type = 'button'
    prev.className = 'ic-nav ic-prev is-off'
    prev.setAttribute('aria-label', '上一张')
    prev.innerHTML = SVG_PREV

    const next = doc.createElement('button')
    next.type = 'button'
    next.className = 'ic-nav ic-next'
    next.setAttribute('aria-label', '下一张')
    next.innerHTML = SVG_NEXT

    const count = doc.createElement('div')
    count.className = 'ic-count'
    count.textContent = `1 / ${imgs.length}`

    wrap.appendChild(prev)
    wrap.appendChild(next)
    wrap.appendChild(count)
  }

  return wrap
}

/**
 * 把连续的图片合并成轮播：由多张竖排改为"只显示一张、左右滑动"
 * 只有 2 张及以上连续图片才会被合并，单张图片保持原样
 */
function groupImages(html) {
  if (!html.includes('<img')) return html
  const doc = new DOMParser().parseFromString(html, 'text/html')
  const body = doc.body

  let guard = 0
  while (guard++ < 40) {
    const nodes = Array.from(body.childNodes)
    let merged = false

    for (let i = 0; i < nodes.length; i++) {
      if (!onlyImages(nodes[i])) continue

      // 向后收集相邻的纯图片块（允许它们之间存在空白文本）
      const blocks = []
      const imgs = []
      let k = i
      while (k < nodes.length) {
        const node = nodes[k]
        if (node.nodeType === 3) {
          if (!node.textContent.trim()) { k++; continue }
          break
        }
        const found = onlyImages(node)
        if (!found) break
        blocks.push(node)
        imgs.push(...found)
        k++
      }

      if (imgs.length >= 2) {
        const carousel = buildCarousel(doc, imgs)
        body.insertBefore(carousel, blocks[0])
        blocks.forEach((b) => body.removeChild(b))
        merged = true
        break
      }

      // 这一组只有 1 张，跳过它继续找后面的
      i = k - 1
    }

    if (!merged) break
  }

  return body.innerHTML
}

/**
 * 将 Markdown 文本解析为安全的 HTML
 * - marked 解析为 HTML 片段
 * - 连续图片合并为轮播
 * - dompurify 过滤 XSS，并统一链接新窗口打开
 *
 * @param {string} text Markdown 原文
 * @returns {string} 安全的 HTML 字符串
 */
export function renderMarkdown(text) {
  if (!text) return ''
  const html = marked.parse(text)
  return DOMPurify.sanitize(groupImages(html))
}
