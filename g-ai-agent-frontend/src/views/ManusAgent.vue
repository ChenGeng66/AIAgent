<script setup>
import ChatRoom from '../components/ChatRoom.vue'

// AI 超级智能体页面：仅传递 message 参数，不需要 chatId / userId
// eventMode=agent：启用分类事件，仅展示 message 最终回答，隐藏 think/tool 中间日志
</script>

<template>
  <ChatRoom
    title="AI 超级智能体"
    api-path="/api/ai/manus/chat"
    :need-chat-id="false"
    :need-user-id="false"
    event-mode="agent"
  />
</template>
