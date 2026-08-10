import { createRouter, createWebHistory } from 'vue-router'

// 路由表
const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('../views/Home.vue'),
    meta: { title: 'AI应用中心' }
  },
  {
    path: '/health-app',
    name: 'HealthApp',
    component: () => import('../views/HealthApp.vue'),
    meta: { title: 'AI健康大师' }
  },
  {
    path: '/manus-agent',
    name: 'ManusAgent',
    component: () => import('../views/ManusAgent.vue'),
    meta: { title: 'AI超级智能体' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 切换路由时同步页面标题
router.afterEach((to) => {
  if (to.meta?.title) {
    document.title = to.meta.title
  }
})

export default router
