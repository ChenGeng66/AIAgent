<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'

const router = useRouter()

// 应用入口
const apps = [
  {
    key: 'health-app',
    no: '01',
    sub: 'HEALTH NUTRITIONIST',
    title: 'AI 健康大师',
    tags: ['膳食规划', '减重塑形']
  },
  {
    key: 'manus-agent',
    no: '02',
    sub: 'SUPER AGENT',
    title: 'AI 超级智能体',
    tags: ['智能问答', '运动建议']
  }
]

function enterApp(key) {
  router.push(`/${key}`)
}

/* ---------- 每日内容：用“日期种子”轮换（纯前端，无需后端） ---------- */
function daySeed(d = new Date()) {
  const zero = new Date(d.getFullYear(), d.getMonth(), d.getDate())
  return Math.floor(zero.getTime() / 86400000)
}

// —— 一日三餐推荐方案 ——
const mealPlans = [
  {
    theme: '均衡营养日', kcal: '1800 KCAL',
    meals: [
      { time: '晨', name: '全麦活力三明治', dishes: ['全麦面包 + 生菜 + 煎蛋', '水煮蛋 1 个', '无糖豆浆 1 杯'], note: '豆子前一晚泡好，5 分钟搞定。' },
      { time: '午', name: '香煎鸡胸杂粮饭', dishes: ['杂粮饭 1 碗', '香煎鸡胸肉 150g', '清炒西兰花'], note: '鸡胸用黑胡椒腌 10 分钟更嫩。' },
      { time: '晚', name: '清蒸鱼 · 番茄豆腐汤', dishes: ['清蒸鲈鱼 150g', '番茄豆腐汤 1 碗', '凉拌菠菜'], note: '晚餐清淡少油，七分饱即可。' }
    ]
  },
  {
    theme: '轻盈减脂日', kcal: '1500 KCAL',
    meals: [
      { time: '晨', name: '燕麦水果杯', dishes: ['无糖燕麦 + 牛奶', '蓝莓 / 香蕉半根', '水煮蛋 1 个'], note: '燕麦用温牛奶泡 3 分钟即可。' },
      { time: '午', name: '牛肉糙米沙拉碗', dishes: ['糙米饭 半碗', '卤牛肉 100g', '蔬菜 + 油醋汁'], note: '酱汁单独放，热量更可控。' },
      { time: '晚', name: '虾仁豆腐蒸蛋', dishes: ['虾仁豆腐蒸蛋 1 份', '白灼菜心', '紫薯 半个'], note: '蒸蛋加 1.5 倍温水更滑嫩。' }
    ]
  },
  {
    theme: '高蛋白增肌日', kcal: '2100 KCAL',
    meals: [
      { time: '晨', name: '鸡蛋牛油果吐司', dishes: ['全麦吐司 + 牛油果', '煎蛋 2 个', '希腊酸奶 1 杯'], note: '牛油果压泥抹吐司，撒黑胡椒。' },
      { time: '午', name: '照烧鸡腿藜麦饭', dishes: ['藜麦饭 1 碗', '照烧鸡腿 180g', '炒时蔬'], note: '鸡腿去皮更清爽，蛋白质依旧足。' },
      { time: '晚', name: '三文鱼意面', dishes: ['全麦意面 80g', '香煎三文鱼 120g', '芦笋'], note: '运动后 1 小时内吃，吸收更好。' }
    ]
  },
  {
    theme: '清淡养生日', kcal: '1650 KCAL',
    meals: [
      { time: '晨', name: '小米南瓜粥', dishes: ['小米南瓜粥 1 碗', '蒸红薯 1 个', '水煮蛋 1 个'], note: '小米南瓜煮 20 分钟，暖胃养脾。' },
      { time: '午', name: '香菇滑鸡饭', dishes: ['米饭 1 碗', '香菇滑鸡 150g', '蒜蓉菜心'], note: '鸡肉用生粉抓一下更嫩滑。' },
      { time: '晚', name: '山药排骨汤', dishes: ['山药排骨汤 1 碗', '清蒸豆腐', '凉拌木耳'], note: '排骨焯水去浮沫，汤更清甜。' }
    ]
  },
  {
    theme: '元气活力日', kcal: '1900 KCAL',
    meals: [
      { time: '晨', name: '香蕉花生酱吐司', dishes: ['全麦吐司 + 花生酱', '香蕉 1 根', '牛奶 1 杯'], note: '花生酱选无糖款，抹薄一层。' },
      { time: '午', name: '番茄牛肉烩饭', dishes: ['米饭 1 碗', '番茄炖牛肉 150g', '清炒生菜'], note: '番茄炒出沙再炖牛肉更开胃。' },
      { time: '晚', name: '鸡蛋蔬菜饼 · 紫菜汤', dishes: ['鸡蛋蔬菜饼 1 份', '紫菜蛋花汤 1 碗', '凉拌黄瓜'], note: '面糊里加胡萝卜丝更均衡。' }
    ]
  },
  {
    theme: '地中海风味日', kcal: '1750 KCAL',
    meals: [
      { time: '晨', name: '希腊酸奶坚果碗', dishes: ['希腊酸奶 1 杯', '混合坚果 1 小把', '蜂蜜 + 草莓'], note: '坚果选原味无盐，每天一小把。' },
      { time: '午', name: '金枪鱼全麦意面', dishes: ['全麦意面 80g', '金枪鱼 + 番茄酱', '芝麻菜沙拉'], note: '用橄榄油代替黄油更健康。' },
      { time: '晚', name: '烤蔬菜 · 鹰嘴豆', dishes: ['烤时令蔬菜 1 份', '鹰嘴豆 100g', '橄榄油柠檬汁拌'], note: '蔬菜 200℃ 烤 20 分钟。' }
    ]
  },
  {
    theme: '五谷杂粮日', kcal: '1700 KCAL',
    meals: [
      { time: '晨', name: '杂粮豆浆套餐', dishes: ['五谷豆浆 1 杯', '玉米 1 根', '茶叶蛋 1 个'], note: '五谷提前泡发，豆浆更香浓。' },
      { time: '午', name: '糙米鸡丝拌饭', dishes: ['糙米饭 1 碗', '手撕鸡丝 120g', '焯拌时蔬'], note: '鸡胸煮熟手撕，淋少许芝麻酱。' },
      { time: '晚', name: '红豆薏米粥 · 蒸南瓜', dishes: ['红豆薏米粥 1 碗', '蒸南瓜 1 块', '清炒娃娃菜'], note: '薏米性凉，体质偏寒者少放。' }
    ]
  }
]

// —— 健康科普 ——
const healthTips = [
  { cat: '饮食习惯', title: '先喝汤还是先吃饭？', content: '饭前喝一小碗汤能增加饱腹感、减少正餐摄入，但别喝太油的高汤。胃不好的人建议饭后喝。' },
  { cat: '食物介绍', title: '被低估的“超级食物”西兰花', content: '富含维生素 C、膳食纤维和萝卜硫素，热量却很低。焯水 1 分钟即可，久煮会流失营养。' },
  { cat: '生活习惯', title: '久坐 1 小时，起来动 3 分钟', content: '长时间久坐会减缓代谢、增加腰背负担。每小时起身走动或伸展，比一次性猛练更有效。' },
  { cat: '饮食建议', title: '每天一斤蔬菜、半斤水果', content: '深色蔬菜应占一半以上。水果别用果汁代替，完整果肉里的膳食纤维能延缓血糖上升。' },
  { cat: '食物介绍', title: '鸡蛋到底能不能多吃？', content: '健康人群每天 1 个鸡蛋完全没问题。蛋黄含优质蛋白和卵磷脂，别轻易丢掉。' },
  { cat: '生活习惯', title: '睡前 1 小时远离手机', content: '屏幕蓝光会抑制褪黑素分泌，让人更难入睡。把手机放远，换成纸质书或轻音乐。' },
  { cat: '饮食建议', title: '喝水要“少量多次”', content: '不要等口渴才喝，成人每天约 1500–1700ml。晨起一杯温水，能帮助唤醒肠胃。' },
  { cat: '食物介绍', title: '燕麦：控糖好帮手', content: '燕麦富含 β-葡聚糖，能延缓餐后血糖上升。选“纯燕麦片”而非加糖麦片，效果更好。' },
  { cat: '生活习惯', title: '晒太阳 15 分钟，补足维生素 D', content: '上午 10 点前或下午 4 点后晒 15 分钟手臂，有助合成维生素 D，促进钙吸收。' },
  { cat: '饮食建议', title: '少盐：每天不超过 5 克', content: '高盐饮食会增加血压负担。用葱姜蒜、柠檬、香草代替部分盐，味道一样足。' },
  { cat: '食物介绍', title: '深色浆果：抗氧化小能手', content: '蓝莓、黑莓富含花青素，有助对抗自由基。冷冻浆果营养流失很少，性价比高。' },
  { cat: '生活习惯', title: '细嚼慢咽，每餐 20 分钟', content: '大脑接收“饱”的信号约需 20 分钟。吃得太快容易过量，细嚼能帮助控制食量。' },
  { cat: '饮食建议', title: '主食别全换成粗粮', content: '粗粮占主食的 1/3 即可。全部换成粗粮可能增加肠胃负担，粗细搭配最稳妥。' },
  { cat: '食物介绍', title: '酸奶要挑“无糖”的', content: '很多风味酸奶含糖量惊人。选配料表只有“生牛乳 + 菌种”的无糖酸奶，再自己加水果调味。' }
]

// —— 励志话语 ——
const quotes = [
  '健康不是一切，但失去健康就失去了一切。',
  '每天进步一点点，身体会给你诚实的回报。',
  '你吃下的每一餐，都在塑造未来的自己。',
  '运动是最好的投资，回报是更好的你。',
  '早睡一小时，是给明天最好的礼物。',
  '善待身体，它会陪你走更远的路。',
  '坚持打卡的意义，是看见自己一点点变好。',
  '水是生命之源，别忘了今天多喝几杯水。',
  '慢下来，听一听身体真实的声音。',
  '健康的生活方式，就是最好的医美。',
  '好好吃饭，好好睡觉，好好爱自己。',
  '今天的自律，是明天从容的底气。'
]

const seed = ref(daySeed())
const todayMeal = computed(() => mealPlans[seed.value % mealPlans.length])
const todayTip = computed(() => healthTips[seed.value % healthTips.length])
const todayQuote = computed(() => quotes[seed.value % quotes.length])

/* ---------- 打卡记录（纯前端 localStorage） ---------- */
const STORE_KEY = 'kangyuan_checkin_records'
const records = ref([])
const todayKey = dateKey()

function dateKey(d = new Date()) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function loadRecords() {
  try {
    const raw = localStorage.getItem(STORE_KEY)
    records.value = raw ? JSON.parse(raw) : []
    if (!Array.isArray(records.value)) records.value = []
  } catch {
    records.value = []
  }
}
function saveRecords() {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify(records.value))
  } catch {
    /* 忽略隐私模式等写入失败 */
  }
}

const checkedToday = computed(() => records.value.includes(todayKey))

function toggleCheckin() {
  if (checkedToday.value) {
    records.value = records.value.filter((r) => r !== todayKey)
  } else {
    records.value.push(todayKey)
  }
  saveRecords()
}

const streak = computed(() => {
  let count = 0
  const d = new Date()
  if (!records.value.includes(dateKey(d))) d.setDate(d.getDate() - 1)
  while (records.value.includes(dateKey(d))) {
    count++
    d.setDate(d.getDate() - 1)
  }
  return count
})

const weekDays = computed(() => {
  const labels = ['日', '一', '二', '三', '四', '五', '六']
  const now = new Date()
  const idx = now.getDay() === 0 ? 6 : now.getDay() - 1
  const monday = new Date(now)
  monday.setDate(now.getDate() - idx)
  const arr = []
  for (let i = 0; i < 7; i++) {
    const d = new Date(monday)
    d.setDate(monday.getDate() + i)
    const k = dateKey(d)
    arr.push({ label: labels[d.getDay()], num: d.getDate(), done: records.value.includes(k), today: k === todayKey })
  }
  return arr
})

const monthCount = computed(() => {
  const prefix = todayKey.slice(0, 7)
  return records.value.filter((r) => r.startsWith(prefix)).length
})

/* 本周完成、累计天数、最长连续、周目标进度 */
const weekDone = computed(() => weekDays.value.filter((d) => d.done).length)
const totalCount = computed(() => records.value.length)
const weekGoal = 7
const weekPct = computed(() => Math.round((weekDone.value / weekGoal) * 100))

const bestStreak = computed(() => {
  const days = [...new Set(records.value)].sort()
  let best = 0
  let run = 0
  let prev = null
  for (const k of days) {
    const d = new Date(k)
    run = prev && d - prev === 86400000 ? run + 1 : 1
    prev = d
    if (run > best) best = run
  }
  return best
})

const dateLabel = computed(() => {
  const d = new Date()
  const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()]
  return `${d.getFullYear()}/${String(d.getMonth() + 1).padStart(2, '0')}/${String(d.getDate()).padStart(2, '0')} · ${week}`
})

/* ---------- 跨天自动刷新 ---------- */
let dayTimer = null
function syncDay() {
  seed.value = daySeed()
}
function onVisible() {
  if (document.visibilityState === 'visible') syncDay()
}

onMounted(() => {
  loadRecords()
  syncDay()
  dayTimer = setInterval(syncDay, 60 * 1000)
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  if (dayTimer) clearInterval(dayTimer)
  document.removeEventListener('visibilitychange', onVisible)
})
</script>

<template>
  <div class="ed">
    <div class="page">
      <!-- ============ Masthead 报头 ============ -->
      <header class="masthead">
        <div class="brand">
          <span class="brand-mark">K</span>
          <span class="brand-name">康源 <i>AI</i></span>
          <span class="brand-sub">健康管理志</span>
        </div>
        <div class="mast-right">
          <span class="issue">{{ dateLabel }}</span>
        </div>
      </header>

      <!-- ============ 主区：左（Hero + 服务）/ 右（三餐 + 打卡）============ -->
      <main class="main">
        <!-- 左列 -->
        <section class="col-left">
          <div class="hero">
            <div class="kicker hero-kicker">The Wellness Edit &nbsp;·&nbsp; Vol. 01</div>
            <h1 class="headline">
              好好吃饭，<br />是最温柔的<span class="ital">自律</span>。
            </h1>
            <div class="hero-stat">
              <span class="stat-line"></span>
              <span>连续打卡 <b class="tnum">{{ streak }}</b> 天</span>
              <span class="stat-dot">·</span>
              <span>本月 <b class="tnum">{{ monthCount }}</b> 天</span>
            </div>
          </div>

          <!-- 服务 -->
          <div class="services">
            <div class="sec-head">
              <span class="sec-no">01</span>
              <h2 class="sec-title">开始使用</h2>
              <span class="sec-rule"></span>
            </div>
            <div class="svc-list">
              <div
                v-for="app in apps"
                :key="app.key"
                class="svc"
                @click="enterApp(app.key)"
              >
                <span class="svc-no">{{ app.no }}</span>
                <div class="svc-main">
                  <div class="svc-meta">{{ app.sub }}</div>
                  <h3 class="svc-title">{{ app.title }}</h3>
                  <div class="svc-tags">
                    <span v-for="t in app.tags" :key="t" class="tag">{{ t }}</span>
                  </div>
                </div>
                <span class="svc-go">→</span>
              </div>
            </div>
          </div>
        </section>

        <!-- 右列 -->
        <section class="col-right">
          <!-- 今日三餐 -->
          <div class="meal">
            <div class="sec-head">
              <span class="sec-no">02</span>
              <h2 class="sec-title">今日三餐</h2>
              <span class="sec-rule"></span>
              <span class="sec-tail">{{ todayMeal.theme }}</span>
            </div>
            <div class="menu">
              <article v-for="(m, i) in todayMeal.meals" :key="m.time" class="menu-row">
                <span class="menu-idx">{{ m.time }}</span>
                <div class="menu-body">
                  <div class="menu-top">
                    <h4 class="menu-name">{{ m.name }}</h4>
                    <span class="menu-no tnum">0{{ i + 1 }}</span>
                  </div>
                  <p class="menu-dishes">{{ m.dishes.join(' · ') }}</p>
                </div>
              </article>
            </div>
          </div>

          <!-- 打卡票券 -->
          <aside class="checkin">
            <div class="ck-head">
              <span class="kicker">Daily Check-in</span>
              <span class="ck-month">本月 <b class="tnum">{{ monthCount }}</b> 天</span>
            </div>
            <div class="ck-row">
              <div class="ck-big">
                <span class="ck-streak tnum">{{ streak }}</span>
                <span class="ck-unit">天连续</span>
              </div>
              <div class="week">
                <div
                  v-for="d in weekDays"
                  :key="d.label + d.num"
                  class="day"
                  :class="{ done: d.done, today: d.today }"
                >
                  <span class="lb">{{ d.label }}</span>
                  <span class="num tnum">{{ d.num }}</span>
                  <span class="bar"></span>
                </div>
              </div>
            </div>

            <div class="ck-stats">
              <div class="ck-stat">
                <span class="k">本周</span>
                <span class="v tnum">{{ weekDone }}<i>/ 7</i></span>
              </div>
              <div class="ck-stat">
                <span class="k">累计</span>
                <span class="v tnum">{{ totalCount }}<i>天</i></span>
              </div>
              <div class="ck-stat">
                <span class="k">最长连续</span>
                <span class="v tnum">{{ bestStreak }}<i>天</i></span>
              </div>
            </div>

            <div class="ck-goal">
              <div class="ck-goal-head">
                <span>本周目标 · 天天打卡</span>
                <span class="tnum">{{ weekDone }} / {{ weekGoal }}</span>
              </div>
              <div class="ck-track">
                <span class="ck-fill" :style="{ width: weekPct + '%' }"></span>
              </div>
            </div>

            <p class="ck-note">
              {{ checkedToday ? '今天的记录已经收好，明天同一时间来。' : '不必一次做很多，先把今天这一格点亮。' }}
            </p>

            <button class="ck-btn" :class="{ done: checkedToday }" @click="toggleCheckin">
              {{ checkedToday ? '今日已完成 ✓' : '立即打卡' }}
            </button>
          </aside>
        </section>
      </main>

      <!-- ============ 底部：科普 + 引文 ============ -->
      <section class="footlight">
        <div class="tip">
          <span class="kicker">健康一读 · {{ todayTip.cat }}</span>
          <h3 class="tip-title">{{ todayTip.title }}</h3>
          <p class="tip-body">{{ todayTip.content }}</p>
        </div>
        <div class="quote">
          <span class="q-mark">“</span>
          <p class="q-text">{{ todayQuote }}</p>
          <span class="q-by">— 每日一句</span>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.ed {
  position: relative;
  height: 100vh;
  overflow: hidden;
  padding: clamp(14px, 1.8vh, 26px) clamp(18px, 2.2vw, 44px);
  background:
    radial-gradient(circle at 90% 4%, oklch(92% 0.055 132 / 0.6) 0%, transparent 30%),
    radial-gradient(circle at 2% 96%, oklch(93% 0.045 110 / 0.55) 0%, transparent 28%),
    var(--paper);
}
/* ---------- 插画背景层 ---------- */
.ed::before {
  content: '';
  position: absolute;
  inset: 0;
  background: url('/images/health-desk.jpg') center 44% / cover no-repeat;
  opacity: 0.62;
  filter: saturate(0.92) contrast(0.98);
  mix-blend-mode: multiply;
  pointer-events: none;
}
/* 纸面雾化层：正文压在插画上仍然清晰 */
.ed::after {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(115% 92% at 38% 32%,
      oklch(98.4% 0.012 92 / 0.62) 0%,
      oklch(98.4% 0.012 92 / 0.38) 48%,
      oklch(98.4% 0.012 92 / 0.24) 100%),
    linear-gradient(180deg, oklch(98.4% 0.012 92 / 0.3) 0%, transparent 24%, transparent 68%, oklch(98.4% 0.012 92 / 0.72) 100%);
  pointer-events: none;
}
.page {
  position: relative;
  z-index: 1;
  height: 100%;
  /* 只在超宽屏收口，常规 1920 及以下铺满整屏 */
  max-width: 1860px;
  margin: 0 auto;
  display: grid;
  grid-template-rows: auto 1fr auto;
  gap: clamp(12px, 1.8vh, 24px);
  color: var(--ink);
}

/* ---------- Masthead ---------- */
.masthead {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: clamp(10px, 1.4vh, 16px);
  border-bottom: 2px solid var(--ink);
}
.brand { display: flex; align-items: center; gap: 11px; }
.brand-mark {
  width: 38px; height: 38px;
  display: grid; place-items: center;
  font-family: var(--font-display);
  font-size: 23px; font-weight: 800;
  color: var(--paper); background: var(--forest);
  border-radius: 4px;
}
.brand-name { font-family: var(--font-display); font-size: 22px; font-weight: 700; letter-spacing: -0.02em; }
.brand-name i { font-style: italic; color: var(--leaf); font-weight: 500; }
.brand-sub { font-size: 13px; letter-spacing: 0.12em; color: var(--ink-3); padding-left: 11px; border-left: 1px solid var(--line-strong); }
.mast-right { display: flex; align-items: center; gap: 20px; }
.issue { font-family: var(--font-mono); font-size: 12.5px; color: var(--ink-3); }

/* ---------- Main grid ---------- */
.main {
  min-height: 0;
  display: grid;
  grid-template-columns: 1.28fr 1fr;
  gap: clamp(28px, 3.4vw, 64px);
}

/* 左列 */
.col-left { min-height: 0; display: flex; flex-direction: column; justify-content: flex-start; gap: clamp(18px, 2.6vh, 34px); }
.hero { padding-top: clamp(4px, 1vh, 14px); }
.hero-kicker { color: var(--leaf); margin-bottom: clamp(10px, 1.8vh, 22px); }
.headline {
  font-size: clamp(38px, min(5vw, 9.4vh), 92px);
  line-height: 1.03;
  letter-spacing: -0.04em;
  font-weight: 600;
}
.headline .ital { font-style: italic; font-weight: 500; color: var(--forest); }
.hero-stat {
  display: flex; align-items: center; gap: 10px;
  margin-top: clamp(18px, 3vh, 34px);
  font-size: 14.5px; color: var(--ink-3);
}
.hero-stat b { color: var(--forest); font-size: 18px; font-weight: 700; }
.stat-line { width: 30px; height: 2px; background: var(--lime); }
.stat-dot { color: var(--line-strong); }

/* 区块小标题 */
.sec-head { display: flex; align-items: baseline; gap: 12px; margin-bottom: clamp(10px, 1.4vh, 16px); }
.sec-no { font-family: var(--font-mono); font-size: 12.5px; color: var(--leaf); }
.sec-title { font-size: clamp(20px, 1.55vw, 25px); font-weight: 600; letter-spacing: -0.02em; }
.sec-rule { flex: 1; height: 1px; background: var(--line); }
.sec-tail { font-size: 13px; color: var(--ink-3); white-space: nowrap; }

/* 服务：入口卡随可用高度伸缩 */
.services { flex: 1; min-height: 0; display: flex; flex-direction: column; }
.svc-list { flex: 1; min-height: 0; display: grid; grid-template-columns: 1fr 1fr; gap: clamp(12px, 1.4vw, 20px); }
/* 入口卡：薄玻璃，插画直接透上来 */
.svc {
  display: flex; align-items: center; gap: 14px;
  padding: clamp(16px, 2.2vh, 28px) clamp(18px, 2.2vh, 30px);
  border: 1px solid oklch(80% 0.025 140 / 0.58);
  border-radius: var(--r-md);
  background: oklch(100% 0 0 / 0.38);
  -webkit-backdrop-filter: blur(2.5px) saturate(1.04);
  backdrop-filter: blur(2.5px) saturate(1.04);
  cursor: pointer;
  transition: border-color var(--d-2), transform var(--d-2) var(--ease-out), background var(--d-2);
}
.svc:hover { border-color: var(--forest); transform: translateY(-3px); background: oklch(98.5% 0.02 135 / 0.62); }
.svc-no { font-family: var(--font-display); font-size: 38px; font-weight: 600; line-height: 1; color: oklch(77% 0.03 148); flex: none; transition: color var(--d-2); }
.svc:hover .svc-no { color: var(--forest); }
.svc-main { flex: 1; min-width: 0; }
.svc-meta { font-size: 12.5px; font-weight: 700; letter-spacing: 0.14em; color: var(--leaf); }
.svc-title { font-size: clamp(24px, 2vw, 32px); margin: 7px 0 0; letter-spacing: -0.02em; }
.svc-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: clamp(12px, 1.8vh, 18px); }
.tag {
  font-size: 13.5px; font-weight: 600; color: var(--ink-2);
  padding: 5px 13px; border: 1px solid var(--line-strong); border-radius: var(--r-pill);
}
.svc-go { flex: none; align-self: center; font-size: 20px; color: var(--leaf); transition: transform var(--d-2) var(--ease-out); }
.svc:hover .svc-go { transform: translateX(5px); color: var(--forest); }

/* 右列 */
.col-right { min-height: 0; display: flex; flex-direction: column; justify-content: space-between; gap: clamp(16px, 2.6vh, 30px); }
.meal { flex: none; display: flex; flex-direction: column; position: relative; padding: 0 clamp(10px, 1vw, 16px); }
/* 今日三餐：极淡玻璃衬底，只做视觉容器，不占排版尺寸（左右与打卡卡对齐） */
.meal::before {
  content: '';
  position: absolute;
  inset: -10px 0 -12px 0;
  background: oklch(99.5% 0.004 92 / 0.34);
  border: 1px solid oklch(84% 0.02 140 / 0.45);
  border-radius: var(--r-md);
  -webkit-backdrop-filter: blur(5px) saturate(1.06);
  backdrop-filter: blur(5px) saturate(1.06);
  z-index: -1;
  pointer-events: none;
}
.menu { display: flex; flex-direction: column; border-top: 1px solid var(--line); }
.menu-row {
  display: flex; align-items: center; gap: clamp(14px, 1.6vw, 22px);
  padding: clamp(9px, 2.45vh, 28px) 0;
  border-bottom: 1px solid var(--line);
}
.menu-idx {
  flex: none; width: 37px; height: 37px;
  display: grid; place-items: center;
  font-family: var(--font-display); font-size: 17.5px; font-weight: 600;
  color: var(--forest); background: var(--lime-soft);
  border-radius: 50%;
}
.menu-body { flex: 1; min-width: 0; }
.menu-top { display: flex; align-items: baseline; justify-content: space-between; gap: 10px; }
.menu-name { font-size: clamp(19px, 1.55vw, 24px); font-weight: 600; letter-spacing: -0.01em; }
.menu-no { font-family: var(--font-mono); font-size: 12px; color: var(--ink-3); flex: none; }
.menu-dishes {
  font-size: 14.5px; color: var(--ink-3); margin-top: 6px; line-height: 1.5;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}

/* 打卡票券 —— 浅鼠尾草面板，纵向撑满右列剩余高度 */
.checkin {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: clamp(8px, 1.05vh, 14px);
  background: oklch(95.5% 0.036 146 / 0.66);
  border: 1px solid oklch(86% 0.055 146 / 0.6);
  -webkit-backdrop-filter: blur(9px) saturate(1.05);
  backdrop-filter: blur(9px) saturate(1.05);
  color: var(--ink);
  padding: clamp(16px, 2.2vh, 26px);
  border-radius: var(--r-md);
  position: relative;
  overflow: hidden;
}
.checkin::after {
  content: ''; position: absolute; right: -54px; bottom: -86px;
  width: 180px; height: 180px; border-radius: 50%;
  background: radial-gradient(circle, oklch(90% 0.085 132 / 0.65), transparent 68%);
  pointer-events: none;
}
.ck-head { display: flex; align-items: center; justify-content: space-between; position: relative; z-index: 1; }
.ck-head .kicker { color: var(--forest); }
.ck-month { font-size: 12px; color: var(--ink-2); }
.ck-month b { color: var(--forest); font-size: 15px; }
.ck-row { display: flex; align-items: center; justify-content: space-between; gap: 18px; margin: clamp(10px, 1.6vh, 18px) 0; position: relative; z-index: 1; }
.ck-big { display: flex; align-items: baseline; gap: 6px; flex: none; }
.ck-streak { font-family: var(--font-display); font-size: clamp(36px, 3.2vw, 54px); font-weight: 600; line-height: 0.9; color: var(--forest); letter-spacing: -0.03em; }
.ck-unit { font-size: 12.5px; color: var(--ink-2); }
.week { display: flex; justify-content: space-between; gap: 4px; flex: 1; }
.day { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 4px; }
.day .lb { font-size: 11.5px; font-weight: 600; color: var(--ink-2); letter-spacing: 0.02em; line-height: 1; }
.day .num {
  font-family: var(--font-display); font-size: clamp(19px, 1.55vw, 24px);
  font-weight: 600; line-height: 1; color: var(--ink-2);
  transition: color var(--d-2);
}
.day .bar {
  width: 18px; height: 2px; margin-top: 4px;
  border-radius: 2px; background: transparent;
  transition: background var(--d-2), width var(--d-2);
}
.day.today .num { color: var(--forest); font-weight: 800; }
.day.today .bar { background: var(--lime); width: 22px; height: 3px; }
.day.done .num { color: var(--forest); }
.day.done .bar { background: var(--forest); width: 22px; height: 3px; }

/* 打卡卡内的三项指标 */
.ck-stats {
  display: grid; grid-template-columns: repeat(3, 1fr);
  position: relative; z-index: 1;
  padding-top: clamp(6px, 0.9vh, 11px);
  border-top: 1px solid oklch(88.5% 0.05 146);
}
.ck-stat {
  display: flex; flex-direction: column; gap: 4px;
  padding-left: clamp(10px, 1.2vw, 18px);
  border-left: 1px solid oklch(88.5% 0.05 146);
}
.ck-stat:first-child { padding-left: 0; border-left: none; }
.ck-stat .k { font-size: 10.5px; font-weight: 700; letter-spacing: 0.1em; color: var(--ink-3); }
.ck-stat .v {
  font-family: var(--font-display); font-size: clamp(18px, 1.4vw, 23px);
  font-weight: 600; line-height: 1; color: var(--forest); letter-spacing: -0.02em;
}
.ck-stat .v i {
  font-family: var(--font-body); font-style: normal; font-size: 11.5px;
  color: var(--ink-3); margin-left: 4px; letter-spacing: 0;
}

/* 本周目标进度 */
.ck-goal { position: relative; z-index: 1; }
.ck-goal-head {
  display: flex; align-items: baseline; justify-content: space-between; gap: 10px;
  font-size: 11px; color: var(--ink-2); margin-bottom: 5px;
}
.ck-goal-head span:last-child { font-weight: 700; color: var(--forest); }
.ck-track { height: 5px; border-radius: 3px; background: oklch(87.5% 0.06 146); overflow: hidden; }
.ck-fill {
  display: block; height: 100%; border-radius: 3px;
  background: linear-gradient(90deg, var(--leaf), var(--forest));
  transition: width var(--d-2) var(--ease-out);
}

.ck-note {
  position: relative; z-index: 1;
  display: none;
  font-size: 12.5px; line-height: 1.55; color: var(--ink-2);
  max-width: 34ch;
}
/* 高屏才放得下这句提示，矮屏收起避免挤压 */
@media (min-height: 1000px) and (min-width: 1001px) {
  .ck-note { display: block; }
}
/* 矮屏：只保留核心信息，指标与进度条收起；剩余高度均匀分布，不留一处空洞 */
@media (max-height: 900px) {
  .ck-stats, .ck-goal { display: none; }
  .checkin { justify-content: space-between; }
  .ck-btn { margin-top: 0; }
}
/* 1080p 带浏览器工具栏的窗口（内容区 ~950–1000px）：收紧留白，保证按钮完整可见 */
@media (max-height: 1020px) {
  .checkin { gap: clamp(5px, 0.7vh, 12px); }
  .ck-row { margin: clamp(8px, 1.1vh, 14px) 0; }
  .ck-streak { font-size: clamp(34px, 3vw, 48px); }
}
.ck-btn {
  position: relative;
  margin-top: auto;
  width: 100%; padding: 10px; border-radius: 9px;
  font-size: 14px; font-weight: 700; color: var(--forest-deep);
  background: var(--lime);
  transition: transform var(--d-1) var(--ease-out), filter var(--d-1), background var(--d-1);
}
.ck-btn:hover { filter: brightness(1.05); transform: translateY(-2px); }
.ck-btn.done { background: oklch(90% 0.045 146); color: var(--forest); }

/* ---------- Footlight ---------- */
.footlight {
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: clamp(24px, 3vw, 48px);
  padding-top: clamp(16px, 2.6vh, 30px);
  border-top: 2px solid var(--ink);
}
.tip .kicker { color: var(--leaf); }
.tip-title { font-size: clamp(20px, 1.7vw, 26px); margin: 8px 0 8px; letter-spacing: -0.015em; }
.tip-body { font-size: clamp(14px, 1.1vw, 16.5px); line-height: 1.65; color: var(--ink-2); max-width: 56ch; }
.quote { position: relative; padding-left: 34px; border-left: 1px solid var(--line); display: flex; flex-direction: column; justify-content: center; }
.q-mark { position: absolute; left: 6px; top: -18px; font-family: var(--font-display); font-size: 62px; line-height: 1; color: var(--lime); }
.q-text { font-family: var(--font-display); font-size: clamp(18px, 1.5vw, 23px); font-style: italic; line-height: 1.45; color: var(--forest); }
.q-by { font-size: 12.5px; color: var(--ink-3); margin-top: 8px; letter-spacing: 0.05em; }

/* ---------- 矮屏：入口卡保持自然高度，避免被拉空 ---------- */
@media (max-height: 839px) {
  .col-left { justify-content: space-between; }
  .services { flex: none; }
  .svc { min-height: clamp(150px, 24vh, 200px); }
}

/* ---------- 高屏（≥840px）：内容精简后，两个入口竖排，读起来更像目录 ---------- */
@media (min-height: 840px) and (min-width: 1001px) {
  .svc-list { grid-template-columns: 1fr; gap: clamp(12px, 1.6vh, 20px); }
  .svc-tags { margin-top: clamp(8px, 1.4vh, 14px); }
  .menu-row { padding: clamp(11px, 1.8vh, 26px) 0; }
}

@media (min-height: 950px) and (min-width: 1001px) {
  .headline { font-size: clamp(84px, min(5.6vw, 9.4vh), 100px); }
  .hero-kicker { margin-bottom: clamp(14px, 2.2vh, 26px); }
  .hero-stat { margin-top: clamp(22px, 4vh, 46px); }
  .sec-head { margin-bottom: clamp(14px, 2vh, 24px); }
  .menu-row { padding: clamp(14px, 2.7vh, 38px) 0; }
  .checkin { padding: clamp(22px, 3vh, 32px); }
  .footlight { padding-top: clamp(20px, 2.8vh, 32px); }
}

/* ---------- 矮屏 / 窄屏：退回可滚动，避免内容被裁 ---------- */
@media (max-width: 1000px), (max-height: 700px) {
  .ed { height: auto; min-height: 100vh; overflow: visible; }
  .ed::before { background-attachment: fixed; opacity: 0.22; }
  .page { height: auto; grid-template-rows: auto; }
  .main { grid-template-columns: 1fr; }
  .col-left { gap: 24px; }
  .svc-list { grid-template-columns: 1fr; }
  .footlight { grid-template-columns: 1fr; }
  .quote { border-left: none; padding-left: 0; padding-top: 16px; border-top: 1px solid var(--line); }
}
</style>
