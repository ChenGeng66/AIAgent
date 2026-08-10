<script setup>
import ChatRoom from '../components/ChatRoom.vue'

// AI 健康大师页面：调用 SSE 流式接口，需携带 message / chatId / userId
</script>

<template>
  <ChatRoom
    title="AI 健康大师"
    api-path="/api/ai/love_app/chat/sse/emitter"
    :need-chat-id="true"
    :need-user-id="true"
    user-id="test01"
  />
</template>
