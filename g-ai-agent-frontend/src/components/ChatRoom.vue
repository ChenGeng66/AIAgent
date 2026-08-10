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

// 滚动到底部
function scrollToBottom() {
  nextTick(() => {
    const el = scrollRef.value
    if (el) {
      el.scrollTop = el.scrollHeight
    }
  })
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

  // 推入 AI 占位消息，后续逐段追加
  const aiMessage = reactive({ role: 'assistant', content: '', streaming: true })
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
          // think 智能体思考步骤、tool 工具调用原始数据：前端默认隐藏，直接丢弃
          think: () => {},
          tool: () => {},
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
      // message 事件内容追加到 AI 消息气泡（两模式通用，参与 Markdown 渲染）
      aiMessage.content += chunk
      scrollToBottom()
    },
    onComplete: () => {
      aiMessage.streaming = false
      sending.value = false
      currentStream = null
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
  <div class="chat-room">
    <!-- 顶部标题栏 -->
    <header class="chat-header">
      <button class="back-btn" @click="goBack" title="返回">
        <span class="arrow">‹</span>
      </button>
      <h1 class="chat-title">{{ title }}</h1>
      <div class="header-right">
        <span v-if="needChatId" class="chat-id">会话ID：{{ chatId }}</span>
      </div>
    </header>

    <!-- 中间聊天记录区 -->
    <main ref="scrollRef" class="chat-body">
      <div class="message-wrap">
        <div
          v-for="(msg, idx) in messageList"
          :key="idx"
          class="message-row"
          :class="msg.role"
        >
          <div class="avatar">
            <span v-if="msg.role === 'user'">我</span>
            <span v-else-if="msg.role === 'assistant'">AI</span>
            <span v-else>!</span>
          </div>
          <div class="bubble">
            <span
              v-if="msg.role === 'assistant'"
              class="bubble-text markdown-body"
              v-html="renderMarkdown(msg.content)"
            ></span>
            <span v-else class="bubble-text">{{ msg.content }}</span>
            <span v-if="msg.streaming" class="cursor">▌</span>
          </div>
        </div>
        <div v-if="messageList.length === 0" class="empty-tip">
          开始你的对话吧 ✨
        </div>
      </div>
    </main>

    <!-- 底部输入栏 -->
    <footer class="chat-footer">
      <textarea
        v-model="inputText"
        class="input-box"
        rows="1"
        :placeholder="sending ? 'AI 正在回复中…' : '输入消息，按回车发送（Shift+Enter 换行）'"
        :disabled="sending"
        @keydown="handleKeydown"
      ></textarea>
      <button
        class="send-btn"
        :disabled="sending || !inputText.trim()"
        @click="handleSend"
      >
        {{ sending ? '发送中…' : '发送' }}
      </button>
    </footer>
  </div>
</template>

<style scoped>
.chat-room {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  background-color: #f5f6f8;
}

/* 顶部标题栏 */
.chat-header {
  flex: 0 0 60px;
  display: flex;
  align-items: center;
  padding: 0 20px;
  background: linear-gradient(135deg, #4f7cff 0%, #6a5cff 100%);
  color: #fff;
  box-shadow: 0 2px 8px rgba(79, 124, 255, 0.2);
}

.back-btn {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
  font-size: 22px;
  line-height: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.2s;
}

.back-btn:hover {
  background: rgba(255, 255, 255, 0.3);
}

.chat-title {
  flex: 1;
  margin-left: 16px;
  font-size: 18px;
  font-weight: 600;
}

.header-right {
  font-size: 12px;
  opacity: 0.85;
}

.chat-id {
  font-family: Consolas, Monaco, monospace;
}

/* 中间聊天记录区 */
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
}

.message-wrap {
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.message-row.user {
  flex-direction: row-reverse;
}

.avatar {
  flex: 0 0 36px;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #4f7cff 0%, #6a5cff 100%);
}

.message-row.user .avatar {
  background: linear-gradient(135deg, #36c5a0 0%, #2bb8c9 100%);
}

.message-row.error .avatar {
  background: linear-gradient(135deg, #ff6b6b 0%, #ee5253 100%);
}

.bubble {
  max-width: 70%;
  padding: 12px 16px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.04);
}

.message-row.user .bubble {
  background-color: #4f7cff;
  color: #fff;
  border-top-right-radius: 4px;
}

.message-row.assistant .bubble {
  background-color: #fff;
  color: #1f2329;
  border-top-left-radius: 4px;
}

.message-row.error .bubble {
  background-color: #fff1f0;
  color: #cf1322;
  border: 1px solid #ffccc7;
  border-top-left-radius: 4px;
}

.cursor {
  display: inline-block;
  margin-left: 2px;
  animation: blink 1s steps(2, start) infinite;
  color: #4f7cff;
}

@keyframes blink {
  to {
    visibility: hidden;
  }
}

/* Markdown 正文样式（仅 AI 消息生效） */
.markdown-body {
  display: block;
  /* 覆盖 .bubble 的 pre-wrap，交由块级元素自行处理换行 */
  white-space: normal;
}

.markdown-body :deep(p) {
  margin: 0 0 8px;
}

.markdown-body :deep(p:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  margin: 6px 0;
  padding-left: 22px;
}

.markdown-body :deep(li) {
  margin: 2px 0;
}

.markdown-body :deep(li > ul),
.markdown-body :deep(li > ol) {
  margin: 2px 0;
}

.markdown-body :deep(a) {
  color: #4f7cff;
  text-decoration: none;
}

.markdown-body :deep(a:hover) {
  text-decoration: underline;
}

.markdown-body :deep(strong),
.markdown-body :deep(b) {
  font-weight: 600;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4) {
  margin: 12px 0 8px;
  font-weight: 600;
  line-height: 1.4;
}

.markdown-body :deep(h1) {
  font-size: 18px;
}

.markdown-body :deep(h2) {
  font-size: 17px;
}

.markdown-body :deep(h3) {
  font-size: 16px;
}

.markdown-body :deep(h4) {
  font-size: 15px;
}

.markdown-body :deep(blockquote) {
  margin: 8px 0;
  padding: 4px 12px;
  border-left: 3px solid #e0e3e8;
  color: #8a8f99;
}

.markdown-body :deep(code) {
  background: rgba(0, 0, 0, 0.06);
  padding: 2px 5px;
  border-radius: 4px;
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
}

.markdown-body :deep(pre) {
  margin: 8px 0;
  padding: 10px 12px;
  background: rgba(0, 0, 0, 0.05);
  border-radius: 6px;
  overflow-x: auto;
}

.markdown-body :deep(pre code) {
  background: transparent;
  padding: 0;
}

.markdown-body :deep(table) {
  border-collapse: collapse;
  margin: 8px 0;
  font-size: 13px;
}

.markdown-body :deep(th),
.markdown-body :deep(td) {
  border: 1px solid #e0e3e8;
  padding: 6px 10px;
}

.markdown-body :deep(hr) {
  border: none;
  border-top: 1px solid #e0e3e8;
  margin: 10px 0;
}

.empty-tip {
  text-align: center;
  color: #8a8f99;
  font-size: 14px;
  margin-top: 40px;
}

/* 底部输入栏 */
.chat-footer {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px 20px;
  background-color: #fff;
  border-top: 1px solid #ececec;
}

.input-box {
  flex: 1;
  max-height: 120px;
  min-height: 40px;
  padding: 10px 14px;
  border: 1px solid #e0e3e8;
  border-radius: 10px;
  font-size: 14px;
  line-height: 1.5;
  resize: none;
  transition: border-color 0.2s;
}

.input-box:focus {
  border-color: #4f7cff;
}

.input-box:disabled {
  background-color: #f7f8fa;
  cursor: not-allowed;
}

.send-btn {
  flex: 0 0 auto;
  height: 42px;
  padding: 0 24px;
  border-radius: 10px;
  background: linear-gradient(135deg, #4f7cff 0%, #6a5cff 100%);
  color: #fff;
  font-size: 14px;
  font-weight: 500;
  transition: opacity 0.2s, transform 0.1s;
}

.send-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.send-btn:active:not(:disabled) {
  transform: scale(0.98);
}

.send-btn:disabled {
  background: #c5cad2;
  cursor: not-allowed;
}
</style>
