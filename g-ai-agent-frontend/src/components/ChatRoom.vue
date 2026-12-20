<script setup>
import { ref, reactive, nextTick, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { createSSEStream } from '../utils/sse'
import { generateChatId } from '../utils/chatId'
import { renderMarkdown } from '../utils/markdown'

const props = defineProps({
  // 页面/标题栏标题
  title: { type: String, default: 'AI 对话' },
  // SSE 接口路径（相对 /api 前缀），例如 /ai/love_app/chat/sse/emitter
  apiPath: { type: String, required: true },
  // 是否需要传 chatId
  needChatId: { type: Boolean, default: true },
  // 是否需要传 userId
  needUserId: { type: Boolean, default: true },
  // 固定 userId（仅当 needUserId=true 时使用）
  userId: { type: String, default: 'test01' },
  // 事件模式：simple（默认，兼容健康大师）/ agent（超级智能体分类事件）
  eventMode: { type: String, default: 'simple' }
})

const router = useRouter()

// 消息列表：{ role: 'user' | 'assistant' | 'error', content: string, streaming?: boolean }
const messageList = reactive([])
const inputText = ref('')
const sending = ref(false)
const scrollRef = ref(null)
// 当前 SSE 控制器，用于组件卸载时关闭
let currentStream = null

// 进入页面时生成一次 chatId，生命周期内复用
const chatId = generateChatId()

// 空状态建议问题
const suggestions = [
  '帮我制定一份减脂食谱',
  '今天晚餐吃什么比较健康？',
  '如何科学地安排一日三餐？'
]

// 滚动到底部
function scrollToBottom() {
  nextTick(() => {
    const el = scrollRef.value
    if (el) {
      el.scrollTop = el.scrollHeight
    }
  })
}

/* ---------- AI 回复中的多图轮播（只显示一张，左右滑动） ---------- */

// 找到当前停在第几张
function currentSlideIndex(track) {
  const slides = Array.from(track.children)
  if (!slides.length) return 0
  const base = slides[0].offsetLeft
  let best = 0
  let bestDist = Infinity
  slides.forEach((slide, i) => {
    const dist = Math.abs(slide.offsetLeft - base - track.scrollLeft)
    if (dist < bestDist) {
      bestDist = dist
      best = i
    }
  })
  return best
}

// 同步计数与箭头状态
function syncCarousel(track) {
  const box = track.closest('.ic')
  if (!box) return
  const slides = Array.from(track.children)
  const index = currentSlideIndex(track)
  const label = box.querySelector('.ic-count')
  if (label) label.textContent = `${index + 1} / ${slides.length}`
  const prev = box.querySelector('.ic-prev')
  const next = box.querySelector('.ic-next')
  if (prev) prev.classList.toggle('is-off', index === 0)
  if (next) next.classList.toggle('is-off', index === slides.length - 1)
}

// 滑动时更新计数（用 rAF 节流，避免高频重算）
let carouselFrame = 0
function onBodyScroll(e) {
  const track = e.target
  if (!track || !track.classList || !track.classList.contains('ic-track')) return
  if (carouselFrame) cancelAnimationFrame(carouselFrame)
  carouselFrame = requestAnimationFrame(() => {
    carouselFrame = 0
    syncCarousel(track)
  })
}

// 点击左右箭头翻页
function onBodyClick(e) {
  const btn = e.target.closest && e.target.closest('.ic-nav')
  if (!btn) return
  const box = btn.closest('.ic')
  const track = box && box.querySelector('.ic-track')
  if (!track) return
  const slides = Array.from(track.children)
  if (!slides.length) return
  const index = currentSlideIndex(track)
  const target = btn.classList.contains('ic-prev')
    ? Math.max(0, index - 1)
    : Math.min(slides.length - 1, index + 1)
  track.scrollTo({ left: slides[target].offsetLeft - slides[0].offsetLeft, behavior: 'smooth' })
}

// 发送消息
function handleSend() {
  const content = inputText.value.trim()
  // 输入为空禁止发送
  if (!content || sending.value) return

  // 发送新消息前，必须先关闭上一个旧的 SSE 连接，避免多个连接叠加
  if (currentStream) {
    currentStream.close()
    currentStream = null
  }

  // 推入用户消息
  messageList.push({ role: 'user', content })
  inputText.value = ''
  sending.value = true

  // 推入 AI 占位消息，后续逐段追加；progress 用于展示智能体的实时进度
  const aiMessage = reactive({ role: 'assistant', content: '', streaming: true, progress: '', startedAt: Date.now() - 1000, files: [] })
  messageList.push(aiMessage)
  scrollToBottom()

  // 组装请求参数
  const params = { message: content }
  if (props.needChatId) params.chatId = chatId
  if (props.needUserId) params.userId = props.userId

  // 错误处理统一封装，防止 status 错误与连接断开重复触发错误提示
  let errorHandled = false
  const triggerError = () => {
    if (errorHandled) return
    errorHandled = true
    aiMessage.streaming = false
    // 仅当 AI 回复内容为空且连接断开时，才显示错误提示气泡
    // 正常结束（收到 [DONE]）的连接会走 onComplete，不会进入此回调，因此不会弹出错误提示
    if (!aiMessage.content) {
      aiMessage.role = 'error'
      aiMessage.content = '连接已中断，回复可能不完整。'
    }
    // 内容非空时保留已收到的回复，不再追加错误提示气泡
    sending.value = false
    currentStream = null
    scrollToBottom()
  }

  // agent 模式：处理超级智能体 think / tool / status 分类事件
  // simple 模式：不传 events，行为与原逻辑完全一致，兼容健康大师
  const events =
    props.eventMode === 'agent'
      ? {
          // think / tool 事件：作为实时进度显示在 AI 卡片里
          think: (data) => { if (data) aiMessage.progress = data },
          tool: (data) => { if (data) aiMessage.progress = data },
          // status 事件：[DONE] 已由 sse.js 统一识别并正常结束；
          // 其余内容若含错误信息，则关闭连接并触发错误提示
          status: (data) => {
            if (isStatusError(data)) {
              if (currentStream) {
                currentStream.close()
                currentStream = null
              }
              triggerError()
            }
            // 其他 status 内容（进度通知等）不直接展示
          }
        }
      : undefined

  // 调用 SSE 流式接口
  currentStream = createSSEStream({
    url: props.apiPath,
    params,
    onMessage: (chunk) => {
      // 收到正式答案后清掉进度行，开始逐段累加内容
      if (aiMessage.progress) aiMessage.progress = ''
      aiMessage.content += chunk
      scrollToBottom()
    },
    onComplete: async () => {
      aiMessage.streaming = false
      sending.value = false
      currentStream = null
      // 文件按钮以后端实际生成结果为准，避免模型漏写文件名导致没有下载入口。
      try {
        const response = await fetch(`/api/files/recent?since=${aiMessage.startedAt}`)
        if (response.ok) {
          const files = await response.json()
          if (Array.isArray(files) && files.length) aiMessage.files = files
        }
      } catch (error) {
        console.error('获取生成文件列表失败:', error)
      }
    },
    onError: () => triggerError(),
    events
  })
}

// 判断 status 事件内容是否为错误信息（启发式关键字匹配）
function isStatusError(data) {
  if (!data) return false
  const text = String(data).toLowerCase()
  return /error|错误|失败|fail|exception/.test(text)
}

// 回车发送（Shift+Enter 换行）
function handleKeydown(e) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

// 点击建议问题直接发送
function useSuggestion(text) {
  if (sending.value) return
  inputText.value = text
  handleSend()
}

// 提取回复中生成的文件名；页面只展示文件名与操作按钮，不展示服务器路径。
function generatedFiles(content) {
  const matches = content.match(/[\w\u4e00-\u9fa5（）()\-]+\.(?:pdf|txt)/gi) || []
  return [...new Set(matches)]
}

// 兼容旧回复：隐藏服务器路径段落，其余描述正常保留。
function displayContent(content) {
  return content
    .replace(/^.*(?:文件路径|保存路径)\s*[：:].*$/gmi, '')
    .replace(/^[A-Za-z]:[\\/].*$/gm, '')
    .trim()
}

function fileUrl(fileName, inline = false) {
  return `/api/files/download?fileName=${encodeURIComponent(fileName)}${inline ? '&inline=true' : ''}`
}

function messageFiles(msg) {
  return [...new Set([...(msg.files || []), ...generatedFiles(msg.content)])]
}

function openFile(fileName) {
  window.open(fileUrl(fileName, true), '_blank', 'noopener,noreferrer')
}

// 保留“另存为”能力，但不再是主操作。
async function saveFile(fileName) {
  const url = fileUrl(fileName)
  try {
    if (window.showSaveFilePicker) {
      const extension = fileName.split('.').pop().toLowerCase()
      const handle = await window.showSaveFilePicker({
        suggestedName: fileName,
        types: [{
          description: extension === 'pdf' ? 'PDF 文档' : '文本文件',
          accept: { [extension === 'pdf' ? 'application/pdf' : 'text/plain']: [`.${extension}`] }
        }]
      })
      const response = await fetch(url)
      if (!response.ok) throw new Error('文件读取失败')
      const writable = await handle.createWritable()
      await writable.write(await response.blob())
      await writable.close()
      return
    }
    window.location.href = url
  } catch (error) {
    if (error.name !== 'AbortError') console.error('保存文件失败:', error)
  }
}

// 返回首页
function goBack() {
  router.push('/')
}

// 组件卸载时关闭当前 SSE 连接，释放资源，避免连接泄漏
onUnmounted(() => {
  if (currentStream) {
    currentStream.close()
    currentStream = null
  }
})
</script>

<template>
  <div class="chat">
    <!-- ============ 顶栏 ============ -->
    <header class="topbar">
      <button class="back" @click="goBack" title="返回首页">←</button>
      <div class="heading">
        <span class="kicker">Wellness Assistant &nbsp;·&nbsp; 对话</span>
        <h1 class="title">{{ title }}</h1>
      </div>
      <div class="header-right">
        <span class="live"><i></i> 在线</span>
        <span v-if="needChatId" class="chat-id">{{ chatId }}</span>
      </div>
    </header>

    <!-- ============ 消息区 ============ -->
    <main ref="scrollRef" class="stream">
      <div class="col">
        <div
          v-for="(msg, idx) in messageList"
          :key="idx"
          class="msg"
          :class="msg.role"
        >
          <div v-if="msg.role === 'user'" class="user-row">
            <div class="user-bubble">{{ msg.content }}</div>
            <div class="user-avatar" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="currentColor">
                <circle cx="12" cy="8.5" r="3.6" />
                <path d="M4.8 20.2c0-3.7 3.3-6 7.2-6s7.2 2.3 7.2 6z" />
              </svg>
            </div>
          </div>
          <div v-else class="ai-row">
            <div class="ai-mark">{{ msg.role === 'error' ? '!' : 'K' }}</div>
            <div class="ai-content">
              <div class="ai-label">{{ msg.role === 'error' ? '系统提示' : '康源 AI' }}</div>
              <div v-if="msg.progress" class="ai-progress">
                <span class="ai-progress-dot"></span>{{ msg.progress }}
              </div>
              <div
                v-if="msg.role === 'assistant'"
                class="ai-body markdown-body"
                v-html="renderMarkdown(displayContent(msg.content))"
                @click="onBodyClick"
                @scroll.capture="onBodyScroll"
              ></div>
              <div v-else class="ai-body ai-error">{{ msg.content }}</div>
              <div v-if="messageFiles(msg).length" class="file-downloads">
                <div v-for="(file, fileIndex) in messageFiles(msg)" :key="`${idx}-${fileIndex}`" class="file-card">
                  <span class="file-icon">{{ file.split('.').pop().toUpperCase() }}</span>
                  <span class="file-name">{{ file }}</span>
                  <button class="open-file-btn" @click="openFile(file)">打开文件</button>
                  <button class="save-file-btn" @click="saveFile(file)">另存为</button>
                </div>
              </div>
              <span v-if="msg.streaming" class="cursor">▌</span>
            </div>
          </div>
        </div>

        <!-- 空状态 -->
        <div v-if="messageList.length === 0" class="welcome">
          <div class="welcome-no">K<span>.</span></div>
          <div class="kicker welcome-kicker">A GOOD PLACE TO START</div>
          <h2 class="welcome-title">你好，今天想聊点什么？</h2>
          <p class="welcome-desc">
            我是你的健康助手。关于饮食、运动、作息——
            任何想了解的事，都可以从这里开始。
          </p>
          <div class="suggest-list">
            <button
              v-for="s in suggestions"
              :key="s"
              class="suggest"
              :disabled="sending"
              @click="useSuggestion(s)"
            >
              <span>{{ s }}</span><i>→</i>
            </button>
          </div>
        </div>
      </div>
    </main>

    <!-- ============ 输入区 ============ -->
    <footer class="composer">
      <div class="composer-inner">
        <textarea
          v-model="inputText"
          class="input-box"
          rows="1"
          :placeholder="sending ? 'AI 正在回复中…' : '输入你的问题，回车发送…'"
          :disabled="sending"
          @keydown="handleKeydown"
        ></textarea>
        <button
          class="send-btn"
          :disabled="sending || !inputText.trim()"
          @click="handleSend"
        >
          <span>{{ sending ? '…' : '发送' }}</span>
          <i>↑</i>
        </button>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.chat {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100vh;
  position: relative;
  background: var(--paper);
}
/* ---------- 与首页同一张插画背景 ---------- */
.chat::before {
  content: '';
  position: absolute;
  inset: 0;
  background: url('/images/health-desk.jpg') center 44% / cover no-repeat;
  opacity: 0.6;
  filter: saturate(0.92) contrast(0.98);
  mix-blend-mode: multiply;
  pointer-events: none;
}
/* 纸面雾化：中间阅读区厚一点，两侧留出画面 */
.chat::after {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(92% 82% at 48% 42%,
      oklch(98.4% 0.012 92 / 0.74) 0%,
      oklch(98.4% 0.012 92 / 0.5) 52%,
      oklch(98.4% 0.012 92 / 0.3) 100%),
    linear-gradient(180deg, oklch(98.4% 0.012 92 / 0.42) 0%, transparent 20%, transparent 72%, oklch(98.4% 0.012 92 / 0.66) 100%);
  pointer-events: none;
}
.topbar, .stream, .composer { position: relative; z-index: 1; }

/* ---------- 顶栏 ---------- */
.topbar {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  padding: 18px clamp(20px, 4vw, 56px);
  border-bottom: 1px solid var(--line-strong);
  background: oklch(99% 0.004 100 / 0.8);
  backdrop-filter: blur(8px);
}
.back {
  justify-self: start;
  width: 38px; height: 38px;
  display: grid; place-items: center;
  font-size: 20px; color: var(--forest);
  border: 1px solid var(--line-strong);
  border-radius: 50%;
  transition: background var(--d-1), color var(--d-1), transform var(--d-1) var(--ease-out);
}
.back:hover { background: var(--forest); color: var(--paper); transform: translateX(-2px); }
.heading { text-align: center; }
.heading .kicker { color: var(--leaf); }
.title { font-size: clamp(20px, 1.8vw, 26px); margin-top: 3px; letter-spacing: -0.02em; }
.header-right { justify-self: end; display: flex; align-items: center; gap: 16px; }
.live { display: inline-flex; align-items: center; gap: 7px; font-size: 12px; color: var(--forest); }
.live i { width: 7px; height: 7px; border-radius: 50%; background: var(--leaf); box-shadow: 0 0 0 3px var(--lime-soft); }
.chat-id { font-family: var(--font-mono); font-size: 10px; color: var(--ink-3); opacity: 0.7; }

/* ---------- 消息流 ---------- */
.stream {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: clamp(24px, 4vw, 56px) clamp(20px, 5vw, 72px);
}
.col { max-width: 960px; min-height: 100%; margin: 0 auto; display: flex; flex-direction: column; gap: clamp(24px, 3vw, 38px); }
.msg { display: flex; flex-direction: column; }

/* 用户消息 */
.user-row { display: flex; justify-content: flex-end; align-items: flex-start; gap: 12px; }
.user-avatar {
  flex: 0 0 40px; width: 40px; height: 40px;
  display: grid; place-items: center;
  border-radius: 12px;
  color: var(--paper);
  background: var(--leaf);
  box-shadow: 0 4px 12px oklch(72% 0.13 145 / 0.42);
}
.user-avatar svg { width: 24px; height: 24px; }
.user-bubble {
  max-width: 78%;
  padding: 14px 22px;
  font-size: 16px; line-height: 1.7;
  color: var(--paper);
  background: var(--forest);
  border-radius: 16px 16px 4px 16px;
  box-shadow: 0 6px 18px oklch(35% 0.05 150 / 0.16);
  white-space: pre-wrap; word-break: break-word;
}

/* AI 消息 — 玻璃卡片，与首页同一视觉语言 */
.ai-row { display: flex; gap: 18px; align-items: flex-start; }
.ai-mark {
  flex: 0 0 40px; width: 40px; height: 40px;
  display: grid; place-items: center;
  font-family: var(--font-display); font-size: 19px; font-weight: 700;
  color: var(--forest-deep); background: var(--lime);
  border-radius: 12px;
  box-shadow: 0 4px 12px oklch(78% 0.12 118 / 0.4);
}
.ai-content {
  flex: 1; min-width: 0;
  padding: clamp(18px, 2vw, 26px) clamp(20px, 2.4vw, 32px);
  background: oklch(100% 0 0 / 0.86);
  border: 1px solid oklch(82% 0.025 140 / 0.55);
  border-radius: var(--r-md);
  -webkit-backdrop-filter: blur(10px) saturate(1.03);
  backdrop-filter: blur(10px) saturate(1.03);
  box-shadow: 0 8px 28px oklch(45% 0.04 145 / 0.08);
}
.ai-label { font-size: 12px; font-weight: 700; letter-spacing: 0.12em; color: var(--leaf); text-transform: uppercase; margin-bottom: 12px; }
.ai-progress {
  display: inline-flex; align-items: center; gap: 9px;
  font-size: 15px; color: var(--forest); padding: 4px 0 8px;
}
.ai-progress-dot {
  width: 8px; height: 8px; border-radius: 50%; background: var(--leaf);
  animation: pulse 1.1s ease-in-out infinite;
}
@keyframes pulse { 0%, 100% { opacity: 0.35; transform: scale(0.85); } 50% { opacity: 1; transform: scale(1.15); } }
.ai-body { font-size: 16.5px; line-height: 1.85; color: var(--ink); word-break: break-word; }
.ai-error { color: #b23b3b; }
.file-downloads { display: flex; flex-direction: column; gap: 10px; margin-top: 18px; }
.file-card {
  display: flex; align-items: center; gap: 12px; padding: 12px 16px;
  background: var(--lime-soft); border: 1px solid var(--line-strong); border-radius: var(--r-sm);
}
.file-icon {
  flex: 0 0 auto; padding: 5px 7px; border-radius: 5px;
  color: var(--paper); background: var(--forest);
  font-family: var(--font-mono); font-size: 10px; font-weight: 700;
}
.file-name { flex: 1; min-width: 0; overflow-wrap: anywhere; font-size: 14px; font-weight: 600; color: var(--forest); }
.open-file-btn, .save-file-btn {
  flex: 0 0 auto; padding: 7px 12px; border-radius: 7px; cursor: pointer;
  font-size: 13px; border: 1px solid var(--leaf);
}
.open-file-btn { color: var(--paper); background: var(--forest); }
.save-file-btn { color: var(--forest); background: transparent; }
.open-file-btn:hover { filter: brightness(1.12); }
.save-file-btn:hover { background: var(--paper-2); }
@media (max-width: 520px) {
  .file-card { flex-wrap: wrap; gap: 8px; }
  .save-file-btn { margin-left: auto; }
}
.cursor { display: inline-block; margin-left: 2px; color: var(--forest); animation: blink 1s steps(2, start) infinite; }
@keyframes blink { to { visibility: hidden; } }

/* ---------- 空状态 ---------- */
.welcome {
  margin: auto 0 auto clamp(80px, 14vw, 220px);
  padding: clamp(24px, 5vw, 64px) 0;
  animation: rise var(--d-3) var(--ease-out) both;
}
.welcome-no {
  font-family: var(--font-display); font-size: clamp(88px, 10.4vw, 148px);
  font-weight: 600; line-height: 0.9; color: var(--forest); letter-spacing: -0.05em;
}
.welcome-no span { color: var(--lime); }
.welcome-kicker { color: var(--leaf); margin-top: 24px; }
.welcome-title { font-size: clamp(32px, 3.7vw, 52px); margin: 14px 0 20px; letter-spacing: -0.03em; }
.welcome-desc { font-size: clamp(16px, 1.25vw, 18px); line-height: 1.75; color: var(--ink-2); max-width: 58ch; }
.suggest-list { display: flex; flex-direction: column; gap: 12px; margin-top: clamp(32px, 4vw, 52px); max-width: 660px; }
.suggest {
  display: flex; align-items: center; justify-content: space-between;
  padding: 18px 24px; text-align: left;
  font-size: 16px; color: var(--ink);
  background: oklch(100% 0 0 / 0.8);
  border: 1px solid oklch(80% 0.025 140 / 0.45);
  border-radius: var(--r-sm);
  -webkit-backdrop-filter: blur(6px) saturate(1.02);
  backdrop-filter: blur(6px) saturate(1.02);
  transition: border-color var(--d-1), transform var(--d-1) var(--ease-out), background var(--d-1);
}
.suggest i { font-style: normal; color: var(--leaf); font-size: 19px; transition: transform var(--d-1) var(--ease-out); }
.suggest:hover:not(:disabled) { border-color: var(--forest); background: oklch(100% 0 0 / 0.95); transform: translateX(4px); }
.suggest:hover:not(:disabled) i { transform: translateX(4px); }

/* ---------- 输入区 ---------- */
.composer {
  flex: 0 0 auto;
  padding: 16px clamp(20px, 5vw, 72px) 22px;
  border-top: none;
  background: transparent;
  -webkit-backdrop-filter: none;
  backdrop-filter: none;
}
.composer-inner {
  max-width: 960px; margin: 0 auto;
  display: flex; align-items: flex-end; gap: 12px;
  padding: 10px 10px 10px 24px;
  background: oklch(100% 0 0 / 0.86);
  border: 1px solid var(--line-strong);
  border-radius: var(--r-md);
  -webkit-backdrop-filter: blur(12px) saturate(1.02);
  backdrop-filter: blur(12px) saturate(1.02);
  transition: border-color var(--d-1), box-shadow var(--d-1), background var(--d-1);
}
/* 只保留外壳这一道边：聚焦时整条外框变绿，内层输入框不再单独出框 */
.composer-inner:focus-within {
  border-color: var(--leaf);
  background: oklch(100% 0 0 / 0.94);
  box-shadow: 0 0 0 3px oklch(94% 0.07 128 / 0.65);
}
.input-box {
  flex: 1; min-height: 48px; max-height: 140px;
  padding: 12px 0;
  border: 0; outline: 0; box-shadow: none;
  -webkit-appearance: none; appearance: none;
  background: transparent;
  font-size: 17px; line-height: 1.6; resize: none;
}
.input-box:focus,
.input-box:focus-visible { border: 0; outline: 0; box-shadow: none; }
.input-box::placeholder { color: var(--ink-3); }
.input-box:disabled { cursor: not-allowed; }
.send-btn {
  flex: 0 0 auto;
  display: inline-flex; align-items: center; gap: 8px;
  height: 46px; padding: 0 22px;
  color: var(--paper); background: var(--forest);
  border-radius: 12px;
  font-size: 15px; font-weight: 600;
  transition: filter var(--d-1), transform var(--d-1) var(--ease-out);
}
.send-btn i { font-style: normal; font-size: 18px; }
.send-btn:hover:not(:disabled) { filter: brightness(1.12); }
.send-btn:active:not(:disabled) { transform: scale(0.96); }
.send-btn:disabled { background: var(--line); color: var(--ink-3); cursor: not-allowed; }
.composer-hint { text-align: center; font-size: 12px; color: var(--ink-3); margin-top: 12px; }

/* ---------- Markdown ---------- */
.markdown-body :deep(p) { margin: 0 0 14px; }
.markdown-body :deep(p:last-child) { margin-bottom: 0; }
.markdown-body :deep(ul), .markdown-body :deep(ol) { margin: 12px 0; padding-left: 28px; }
.markdown-body :deep(li) { margin: 7px 0; padding-left: 2px; }
.markdown-body :deep(li::marker) { color: var(--leaf); }
.markdown-body :deep(li > ul), .markdown-body :deep(li > ol) { margin: 6px 0; }
.markdown-body :deep(a) { color: var(--forest); text-decoration: underline; text-underline-offset: 3px; }
.markdown-body :deep(strong), .markdown-body :deep(b) { font-weight: 700; color: var(--forest-deep); }
.markdown-body :deep(h1), .markdown-body :deep(h2), .markdown-body :deep(h3), .markdown-body :deep(h4) { font-family: var(--font-display); margin: 20px 0 10px; font-weight: 600; line-height: 1.4; }
.markdown-body :deep(h1) { font-size: 1.65rem; }
.markdown-body :deep(h2) { font-size: 1.42rem; }
.markdown-body :deep(h3) { font-size: 1.22rem; }
.markdown-body :deep(blockquote) { margin: 10px 0; padding: 6px 16px; border-left: 3px solid var(--lime); color: var(--ink-2); background: var(--lime-soft); border-radius: 0 var(--r-sm) var(--r-sm) 0; }
.markdown-body :deep(code) { background: var(--paper-2); padding: 2px 6px; border-radius: 5px; font-family: var(--font-mono); font-size: 0.9em; }
.markdown-body :deep(pre) { margin: 10px 0; padding: 14px 16px; background: var(--paper-2); border-radius: var(--r-sm); overflow-x: auto; }
.markdown-body :deep(pre code) { background: transparent; padding: 0; }
.markdown-body :deep(table) { border-collapse: collapse; margin: 10px 0; font-size: 13px; width: 100%; }
.markdown-body :deep(th), .markdown-body :deep(td) { border: 1px solid var(--line); padding: 8px 12px; text-align: left; }
.markdown-body :deep(th) { background: var(--paper-2); font-weight: 600; }
.markdown-body :deep(hr) { border: none; border-top: 1px solid var(--line); margin: 16px 0; }
/* 图片：自适应卡片宽度，避免竖图过窄/大图撑破卡片 */
.markdown-body :deep(img) {
  display: block; max-width: 100%; height: auto;
  border-radius: var(--r-sm);
  box-shadow: 0 4px 14px oklch(45% 0.04 145 / 0.1);
  margin: 12px 0;
}

/* ---------- 多图轮播：只显示一张，左右滑动 ---------- */
.markdown-body :deep(.ic) {
  position: relative;
  margin: 14px 0 18px;
  border-radius: 14px;
  overflow: hidden;
  background: var(--paper-2);
  box-shadow: 0 6px 22px oklch(45% 0.04 145 / 0.14);
}
.markdown-body :deep(.ic-track) {
  display: flex;
  overflow-x: auto;
  overflow-y: hidden;
  scroll-snap-type: x mandatory;
  scroll-behavior: smooth;
  -webkit-overflow-scrolling: touch;
  scrollbar-width: none;
  -ms-overflow-style: none;
}
.markdown-body :deep(.ic-track::-webkit-scrollbar) { width: 0; height: 0; display: none; }
.markdown-body :deep(.ic-slide) {
  flex: 0 0 100%;
  width: 100%;
  scroll-snap-align: center;
  scroll-snap-stop: always;
}
/* 统一比例 + 裁切填充，让横竖图看起来一样大，切换时不跳高度 */
.markdown-body :deep(.ic-slide img) {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  object-position: center;
  margin: 0;
  border-radius: 0;
  box-shadow: none;
}
.markdown-body :deep(.ic-nav) {
  position: absolute;
  top: 50%;
  margin-top: -17px;
  width: 34px; height: 34px;
  display: grid; place-items: center;
  padding: 0;
  border: none;
  border-radius: 50%;
  color: var(--forest-deep);
  background: oklch(100% 0 0 / 0.78);
  -webkit-backdrop-filter: blur(8px) saturate(1.1);
  backdrop-filter: blur(8px) saturate(1.1);
  box-shadow: 0 2px 10px oklch(30% 0.03 145 / 0.2);
  cursor: pointer;
  opacity: 0.92;
  z-index: 2;
  transition: opacity 0.18s var(--ease-out), background 0.18s var(--ease-out);
}
.markdown-body :deep(.ic-nav:hover) { opacity: 1; background: oklch(100% 0 0 / 0.96); }
.markdown-body :deep(.ic-nav.is-off) { opacity: 0; pointer-events: none; }
.markdown-body :deep(.ic-prev) { left: 10px; }
.markdown-body :deep(.ic-next) { right: 10px; }
.markdown-body :deep(.ic-count) {
  position: absolute;
  right: 10px; bottom: 10px;
  padding: 3px 10px;
  font-size: 12px; font-weight: 600; letter-spacing: 0.05em;
  color: oklch(98% 0.01 140);
  background: oklch(28% 0.03 150 / 0.5);
  -webkit-backdrop-filter: blur(6px);
  backdrop-filter: blur(6px);
  border-radius: 999px;
  z-index: 2;
  pointer-events: none;
}
@media (max-width: 520px) {
  .markdown-body :deep(.ic-nav) { width: 30px; height: 30px; margin-top: -15px; }
  .markdown-body :deep(.ic-prev) { left: 6px; }
  .markdown-body :deep(.ic-next) { right: 6px; }
}

@keyframes rise {
  from { opacity: 0; transform: translateY(16px); }
  to { opacity: 1; transform: none; }
}

/* 矮屏：压缩空状态，让建议一键露出 */
@media (max-height: 820px) {
  .welcome-no { font-size: clamp(56px, 7vw, 88px); }
  .welcome { padding: 12px 0; }
  .welcome-kicker { margin-top: 12px; }
  .welcome-title { margin: 6px 0 10px; }
  .suggest-list { margin-top: 20px; gap: 8px; }
  .suggest { padding: 12px 18px; }
}

@media (max-width: 720px) {
  .topbar { grid-template-columns: auto 1fr; }
  .heading { text-align: left; }
  .header-right { display: none; }
}
</style>
