<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

const apps = [
  {
    key: 'health-app',
    title: 'AI 健康大师',
    desc: '基于 SSE 流式对话的健康咨询助手，支持多轮会话与实时逐字回复。',
    color: 'linear-gradient(135deg, #4f7cff 0%, #6a5cff 100%)',
    icon: '💊'
  },
  {
    key: 'manus-agent',
    title: 'AI 超级智能体',
    desc: '通用超级智能体对话，支持流式输出，快速响应你的各类问题。',
    color: 'linear-gradient(135deg, #36c5a0 0%, #2bb8c9 100%)',
    icon: '🤖'
  }
]

function enterApp(key) {
  router.push(`/${key}`)
}
</script>

<template>
  <div class="home">
    <header class="home-header">
      <h1 class="home-title">AI 应用中心</h1>
      <p class="home-subtitle">选择一个应用，开启智能对话体验</p>
    </header>

    <main class="home-content">
      <div
        v-for="app in apps"
        :key="app.key"
        class="app-card"
        @click="enterApp(app.key)"
      >
        <div class="card-icon" :style="{ background: app.color }">
          {{ app.icon }}
        </div>
        <div class="card-info">
          <h2 class="card-title">{{ app.title }}</h2>
          <p class="card-desc">{{ app.desc }}</p>
        </div>
        <div class="card-arrow">›</div>
      </div>
    </main>
  </div>
</template>

<style scoped>
.home {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  background: linear-gradient(180deg, #f5f6f8 0%, #eef1f6 100%);
}

.home-header {
  text-align: center;
  padding: 64px 20px 32px;
}

.home-title {
  font-size: 36px;
  font-weight: 700;
  background: linear-gradient(135deg, #4f7cff 0%, #6a5cff 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.home-subtitle {
  margin-top: 12px;
  font-size: 15px;
  color: #8a8f99;
}

.home-content {
  width: 100%;
  max-width: 880px;
  padding: 24px 20px 40px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.app-card {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 24px;
  background-color: #fff;
  border-radius: 16px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.06);
  cursor: pointer;
  transition: transform 0.25s ease, box-shadow 0.25s ease;
}

.app-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 10px 28px rgba(79, 124, 255, 0.18);
}

.card-icon {
  flex: 0 0 64px;
  width: 64px;
  height: 64px;
  border-radius: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 30px;
  color: #fff;
}

.card-info {
  flex: 1;
  min-width: 0;
}

.card-title {
  font-size: 20px;
  font-weight: 600;
  color: #1f2329;
}

.card-desc {
  margin-top: 8px;
  font-size: 14px;
  color: #8a8f99;
  line-height: 1.6;
}

.card-arrow {
  flex: 0 0 auto;
  font-size: 28px;
  color: #c5cad2;
  transition: transform 0.2s, color 0.2s;
}

.app-card:hover .card-arrow {
  color: #4f7cff;
  transform: translateX(4px);
}
</style>
