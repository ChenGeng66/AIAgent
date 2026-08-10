/**
 * SSE 流式请求工具（基于原生 EventSource）
 * 适用于 GET 请求、参数通过 query 传递的流式接口
 *
 * 行为约定：
 * - 收到内容为 [DONE] 的消息时，视为正常结束，主动关闭连接并触发 onComplete，不触发 onError
 * - onerror 触发时立即调用 source.close()，彻底禁止浏览器自动重连
 * - 连接异常断开（未收到 [DONE]）时触发 onError，由调用方根据已有内容决定是否提示
 * - close() 为静默关闭，不触发任何回调，用于组件卸载或发送新消息前清理
 *
 * 事件分类支持（向后兼容）：
 * - 默认仍监听 message 事件并回调 onMessage，未传 events 时行为与旧版完全一致
 * - 可通过 events 传入自定义命名事件回调（如 think / tool / status）
 * - [DONE] 结束标记识别兼容两处来源：message 事件 与 status 事件
 *
 * @param {Object} options
 * @param {string} options.url       接口路径，例如 /api/ai/love_app/chat/sse/emitter
 * @param {Object} options.params    query 参数键值对
 * @param {(chunk: string) => void} options.onMessage  message 事件回调（最终回答内容）
 * @param {() => void} options.onComplete              正常结束（收到 [DONE]）回调
 * @param {() => void} options.onError                 连接异常断开回调
 * @param {Object} [options.events]   自定义命名事件回调，如 { think, tool, status }
 * @returns {{ close: () => void }}  返回控制器，可手动静默关闭连接
 */
export function createSSEStream({ url, params = {}, onMessage, onComplete, onError, events = {} }) {
  // 拼接 query 参数
  const query = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
    .join('&')

  const fullUrl = query ? `${url}?${query}` : url

  // 原生 EventSource 仅支持 GET，正好契合后端接口
  const source = new EventSource(fullUrl)

  let finished = false

  // 监听默认 message 事件（后端 SseEmitter 默认事件名）
  source.onmessage = (event) => {
    // 收到 [DONE]：标记为正常结束，主动关闭连接，不触发错误提示
    if (event.data === '[DONE]') {
      finish(true)
      return
    }
    if (typeof onMessage === 'function') {
      onMessage(event.data)
    }
  }

  // 监听可能的自定义命名事件（兼容后端显式指定 event 的情况）
  // 这里不做特殊解析，统一把 data 当作文本片段追加
  source.addEventListener('data', (event) => {
    if (typeof onMessage === 'function') {
      onMessage(event.data)
    }
  })

  // status 事件：优先识别 [DONE] 正常结束信号；其余内容转发给业务回调
  // 注意：[DONE] 在此统一处理，业务回调不会收到 [DONE]
  source.addEventListener('status', (event) => {
    if (event.data === '[DONE]') {
      finish(true)
      return
    }
    if (typeof events.status === 'function') {
      events.status(event.data)
    }
  })

  // think 事件：智能体思考步骤，直接转发给业务回调（业务侧默认丢弃不展示）
  source.addEventListener('think', (event) => {
    if (typeof events.think === 'function') {
      events.think(event.data)
    }
  })

  // tool 事件：工具调用结果/原始数据，直接转发给业务回调（业务侧默认丢弃不展示）
  source.addEventListener('tool', (event) => {
    if (typeof events.tool === 'function') {
      events.tool(event.data)
    }
  })

  // onerror：连接异常触发时，必须立即 close()，彻底禁止浏览器自动重连
  source.onerror = () => {
    if (finished) return
    // 未收到 [DONE] 即断开，视为异常断开，交由调用方根据内容判断是否提示
    finish(false)
  }

  /**
   * 统一收尾：关闭 EventSource 并触发对应回调
   * @param {boolean} isNormal 是否为正常结束（true=onComplete，false=onError）
   */
  function finish(isNormal) {
    if (finished) return
    finished = true
    // 立即关闭 EventSource，彻底禁止浏览器自动重连
    try {
      source.close()
    } catch (e) {
      /* ignore */
    }
    if (isNormal) {
      if (typeof onComplete === 'function') onComplete()
    } else {
      if (typeof onError === 'function') onError()
    }
  }

  // 手动关闭：静默关闭，不触发任何回调（用于组件卸载或发送新消息前清理旧连接）
  return {
    close: () => {
      finished = true
      try {
        source.close()
      } catch (e) {
        /* ignore */
      }
    }
  }
}
