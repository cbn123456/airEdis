<template>
  <div class="rel">

    <!-- ========== 页面1: 航班列表 ========== -->
    <template v-if="!selFlight">
      <div class="page-header">
        <div class="section-label">放行管理</div>
        <div class="section-sub">选择需要检测的航班，执行放行检测。</div>
      </div>

      <!-- 登录状态 (已通过登录页面认证) -->
      <div class="auth-bar authed">
        <div class="auth-info">
          🔓 已登录: {{ operator?.realName || '未知' }} ({{ operator?.role === 'ENGINEER' ? '机务' : '签派员' }}) — 执照号: {{ operator?.engineerId || '-' }}
        </div>
        <div class="auth-actions">
          <span style="color:#6b8099;font-size:12px">已通过账号密码认证，可直接操作</span>
        </div>
      </div>

      <!-- 航班列表 -->
      <div class="card">
        <div class="card-hd">航班列表 (按计划起飞时间排序，已放行的置灰)</div>
        <div class="flight-row head">
          <span>航班号</span><span>机号 / 机型</span><span>起降</span><span>计划时间</span><span>状态</span>
        </div>
        <div
          class="flight-row" v-for="f in sortedFlights" :key="f.id"
          :class="{ released: isReleased(f) }"
          @click="!isReleased(f) && selectFlight(f)"
          :title="isReleased(f) ? '该航班已放行，不可重复操作' : '点击选择航班'"
        >
          <span>{{ f.flight }}</span><span>{{ f.tail }} / {{ f.type }}</span>
          <span>{{ f.route }}</span><span>{{ f.plan }}</span>
          <span :class="isReleased(f) ? 'tag-done' : ''">{{ f.status }}</span>
        </div>
        <div class="empty-hint" v-if="!sortedFlights.length">暂无航班，请先在「航班管理」中添加</div>
      </div>
    </template>

    <!-- ========== 页面2: 执行检测 ========== -->
    <template v-else>
      <!-- 航班信息卡片 -->
      <div class="card">
        <div class="card-hd">当前航班</div>
        <div class="f-row">
          <div class="f-item">航班号 <b>{{ selFlight.flight }}</b></div>
          <div class="f-item">机号 <b>{{ selFlight.tail }}</b></div>
          <div class="f-item">机型 <b>{{ selFlight.type }}</b></div>
          <div class="f-item">起降 <b>{{ selFlight.route }}</b></div>
          <div class="f-item">计划 <b>{{ selFlight.plan }}</b></div>
        </div>
        <div class="f-act">
          <span class="f-status">状态: {{ selFlight.status }}</span>
          <div class="f-btns">
            <button class="btn" @click="backToList">← 返回</button>
            <button class="btn primary" @click="startCheck">
              🔍 开始检测
            </button>
          </div>
        </div>
      </div>

      <!-- 传感器实时状态概览 -->
      <div class="section-label" v-if="!checkDone">传感器实时数据 (等待检测)</div>
      <div class="live-stats" v-if="!checkDone">
        <div class="live-card" v-for="s in liveSensors" :key="s.name">
          <div class="live-name">{{ s.name }}</div>
          <div class="live-val" :style="{color: s.color}">{{ s.val }}</div>
          <div class="live-unit">{{ s.unit }}</div>
        </div>
      </div>

      <!-- 检测结果 -->
      <template v-if="checkDone">
        <div class="section-label">检测结果 — 逐项比对</div>

        <div class="sensor-grid">
          <div class="sensor-card" v-for="g in groupedItems" :key="g.name">
            <div class="sc-title" :class="g.allPass ? 'pass' : 'fail'">
              {{ g.allPass ? '✅' : '❌' }} {{ g.name }}
            </div>
            <div class="sc-row" v-for="it in g.items" :key="it.metric">
              <span class="sc-name">{{ it.name }}</span>
              <span class="sc-val">{{ formatVal(it) }}</span>
              <span :class="it.status === 'PASS' ? 'tag-ok' : 'tag-no'">
                {{ it.status === 'PASS' ? '✅' : '❌' }}
              </span>
            </div>
          </div>
        </div>

        <!-- 建议 -->
        <div class="suggest" :class="checkPass ? 'ok' : 'no'">
          {{ checkPass ? '✅ 系统建议：可以放行' : '❌ 系统建议：不放行 — ' + failReasons.join('、') }}
        </div>

        <div class="btn-row">
          <button class="btn" @click="startCheck">🔄 重新检测</button>
          <button class="btn primary" :disabled="!checkPass" @click="confirmRelease">✅ 确认放行</button>
          <button class="btn" @click="backToList">← 返回列表</button>
        </div>
      </template>

      <!-- 放行结果 -->
      <div class="card result-ok" v-if="confirmed">
        <div class="card-hd">放行结果</div>
        <div class="res-title">✅ 放行通过！</div>
        <div class="res-detail">
          <div>航班 <b>{{ selFlight?.flight }}</b>（{{ selFlight?.tail }}）已获准放行</div>
          <div>操作人: {{ resultOp }} · 时间: {{ resultTime }}</div>
          <div>检查项: {{ passCount }}/{{ totalCount }} 通过 · 风险: GREEN</div>
          <div class="res-servo">🛫 舵机已打开 90°，闸门开启 (10秒后自动关闭)</div>
        </div>
        <button class="btn secondary" @click="backToList">← 返回列表</button>
      </div>

      <div class="card result-fail" v-if="checkDone && !checkPass && !confirmed">
        <div class="card-hd">放行结果</div>
        <div class="res-title fail">❌ 放行不通过</div>
        <div class="res-detail">
          <div>不通过原因: <b>{{ failReasons.join('、') }}</b></div>
          <div>操作人: {{ resultOp }} · 时间: {{ resultTime }}</div>
          <div>检查项: {{ passCount }}/{{ totalCount }} 通过</div>
          <div class="res-hint">请排查故障后重新检测</div>
        </div>
      </div>
    </template>

  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import api from '../api/index.js'

const props = defineProps({ operator: Object })

const flights = ref([])
const selFlight = ref(null)
const checkDone = ref(false)
const checkPass = ref(false)
const confirmed = ref(false)
const checkItems = ref([])
const passCount = ref(0)
const failReasons = ref([])
const totalCount = ref(10)
const resultOp = ref('')
const resultTime = ref('')
const dispatchId = ref(0)

// 传感器实时数据
const liveSensors = ref([
  { name: '刹车温度', val: '--', unit: '°C', color: '#9be37c' },
  { name: '环境温度', val: '--', unit: '°C', color: '#7fc7ff' },
  { name: '环境湿度', val: '--', unit: '%RH', color: '#bcd6ff' },
  { name: '场面气压', val: '--', unit: 'Pa', color: '#f0c060' },
  { name: '能见度', val: '--', unit: 'ADC', color: '#c5a3ff' },
  { name: '降雨量', val: '--', unit: 'ADC', color: '#6cd4ff' },
  { name: '振动', val: '--', unit: '', color: '#9be37c' },
  { name: '倾斜', val: '--', unit: '', color: '#9be37c' },
  { name: '门锁', val: '--', unit: '', color: '#9be37c' },
  { name: '烟雾', val: '--', unit: '', color: '#9be37c' },
  { name: '火焰', val: '--', unit: '', color: '#9be37c' },
  { name: 'W601温度', val: '--', unit: '°C', color: '#ff9f43' },
  { name: 'W601湿度', val: '--', unit: '%RH', color: '#54a0ff' },
])

let refreshTimer = null

onMounted(async () => {
  const res = await api.getFlights()
  if (res.success) flights.value = res.flights.map(f => ({...f, status: f.status || '等待放行'}))
  refreshTimer = setInterval(pollStatus, 5000)
  await pollStatus()
})

onUnmounted(() => { if (refreshTimer) clearInterval(refreshTimer) })

async function pollStatus() {
  const r = await api.getLatestStatus(1)
  if (r.success && r.sensors) {
    const s = r.sensors
    const colorOk = '#9be37c'; const colorWarn = '#ff6b6b'
    liveSensors.value = [
      { name: '刹车温度', val: s.brakeTemp != null ? s.brakeTemp.toFixed(1) : '--', unit: '°C', color: (s.brakeTemp > 70) ? colorWarn : colorOk },
      { name: '环境温度', val: s.ambientTemp != null ? s.ambientTemp.toFixed(1) : '--', unit: '°C', color: '#7fc7ff' },
      { name: '环境湿度', val: s.ambientHumidity != null ? s.ambientHumidity.toFixed(1) : '--', unit: '%RH', color: '#bcd6ff' },
      { name: '场面气压', val: s.baroPressure != null ? s.baroPressure : '--', unit: 'Pa', color: '#f0c060' },
      { name: '能见度', val: s.visibility != null ? s.visibility : '--', unit: 'ADC', color: '#c5a3ff' },
      { name: '降雨量', val: s.rainfall != null ? s.rainfall : '--', unit: 'ADC', color: '#6cd4ff' },
      { name: '振动', val: s.vibration === 1 ? '异常⚠️' : '正常', unit: '', color: s.vibration === 1 ? colorWarn : colorOk },
      { name: '倾斜', val: s.tilt === 1 ? '倾斜⚠️' : '水平', unit: '', color: s.tilt === 1 ? colorWarn : colorOk },
      { name: '门锁', val: s.magnetClose === 1 ? '未闭合⚠️' : '已闭合', unit: '', color: s.magnetClose === 1 ? colorWarn : colorOk },
      { name: '烟雾', val: s.smoke === 1 ? '有烟⚠️' : '无烟', unit: '', color: s.smoke === 1 ? colorWarn : colorOk },
      { name: '火焰', val: s.flame === 1 ? '有火🔥' : '无火', unit: '', color: s.flame === 1 ? colorWarn : colorOk },
      { name: 'W601温度', val: (s.w601_temp??0).toFixed(1), unit: '°C', color: s.w601_temp>40 ? colorWarn : '#ff9f43' },
      { name: 'W601湿度', val: (s.w601_hum??0).toFixed(1), unit: '%RH', color: s.w601_hum>90 ? colorWarn : '#54a0ff' },
    ]
  }
}

const sortedFlights = computed(() => flights.value)  // 后端已排好序

function isReleased(f) {
  return f.status === '已放行' || f.status === 'CONFIRMED'
}

function selectFlight(f) {
  selFlight.value = f
  checkDone.value = false
  confirmed.value = false
}

async function startCheck() {
  if (!selFlight.value) return alert('请先选择航班')
  const engId = props.operator?.userId || 1
  const res = await api.startDispatch({
    deviceId: 1, flightId: selFlight.value.id,
    aircraftId: selFlight.value.aircraftId || 1, opId: engId
  })
  checkDone.value = true
  confirmed.value = false
  checkItems.value = res.checkItems || []
  passCount.value = res.passCount || 0
  failReasons.value = res.failReasons || []
  totalCount.value = res.totalCount || 10
  checkPass.value = res.success
  resultOp.value = res.operator || '未知'
  resultTime.value = res.time || ''
  dispatchId.value = res.dispatchId || 0
}

async function confirmRelease() {
  if (!dispatchId.value) return
  const res = await api.confirmDispatch(dispatchId.value)
  if (res.success) { confirmed.value = true; selFlight.value.status = '已放行' }
}

function backToList() { selFlight.value = null; checkDone.value = false; confirmed.value = false }

const groupedItems = computed(() => {
  const groups = { '环境组': [], '机械组': [], '安防组': [] }
  for (const it of checkItems.value) {
    const g = it.group || '其他'
    if (!groups[g]) groups[g] = []
    groups[g].push(it)
  }
  return Object.entries(groups).filter(([_, items]) => items.length).map(([name, items]) => ({
    name, items, allPass: items.every(i => i.status === 'PASS')
  }))
})

function formatVal(it) {
  const v = it.value
  if (v == null) return 'N/A'
  if (['vibration','tilt','magnet_close','smoke'].includes(it.metric)) {
    return v === 0 ? '正常' : (v === 1 ? '异常' : v)
  }
  if (it.metric === 'baro_pressure') return Math.round(v) + ' Pa'
  if (it.metric === 'rainfall' || it.metric === 'visibility') return v + ' ADC'
  return (typeof v === 'number' ? v.toFixed(1) : v) + (it.metric.includes('temp') ? '°C' : it.metric.includes('hum') ? '%RH' : '')
}
</script>

<style scoped>
.rel { display: flex; flex-direction: column; gap: 20px; }

.page-header { margin-bottom: 4px; }
.section-label { font-size: 20px; font-weight: 700; color: #f8fbff; }
.section-sub { color: #a9c3ff; font-size: 14px; margin-top: 4px; }

/* 认证状态条 */
.auth-bar { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 14px 18px; border-radius: 10px; flex-wrap: wrap; }
.auth-bar.authed { background: rgba(50,200,80,0.12); border: 1px solid rgba(50,200,80,0.25); }
.auth-bar.noauth { background: rgba(63,124,255,0.08); border: 1px solid rgba(63,124,255,0.18); }
.auth-info { color: #e8f2ff; font-weight: 500; }
.auth-bar.authed .auth-info { color: #9be37c; }
.auth-actions { display: flex; gap: 8px; align-items: center; }
.auth-input { width: 150px; padding: 5px 10px; border-radius: 6px; border: 1px solid rgba(255,255,255,0.2); background: rgba(255,255,255,0.08); color: #fff; font-size: 13px; }

/* 卡片 */
.card { background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08); border-radius: 12px; padding: 20px; }
.card-hd { color: #7fc7ff; font-size: 15px; font-weight: 600; margin-bottom: 14px; }

/* 航班列表行 */
.flight-row { display: grid; grid-template-columns: 1fr 1.4fr 2fr 1.2fr 1fr; gap: 12px; padding: 12px; border-radius: 10px; align-items: center; }
.flight-row.head { color: #9fb7dd; font-size: 12px; text-transform: uppercase; letter-spacing: 0.05em; border-bottom: 1px solid rgba(255,255,255,0.08); }
.flight-row:not(.head) { cursor: pointer; transition: background 0.2s; }
.flight-row:not(.head):hover { background: rgba(255,255,255,0.04); }
.flight-row.released { opacity: 0.45; cursor: not-allowed; }
.flight-row.released:hover { background: transparent; }
.tag-done { color: #6b8099; }
.empty-hint { text-align: center; padding: 30px; color: #6b8099; }

/* 航班详情 */
.f-row { display: flex; flex-wrap: wrap; gap: 20px; margin-bottom: 6px; }
.f-item { color: #d8e8ff; }
.f-item b { color: #fff; }
.f-act { display: flex; align-items: center; justify-content: space-between; padding-top: 14px; border-top: 1px solid rgba(255,255,255,0.08); margin-top: 10px; }
.f-status { font-weight: 600; color: #a2d96c; }
.f-btns { display: flex; gap: 10px; }

/* 实时传感器 */
.live-stats { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; }
.live-card { background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08); border-radius: 10px; padding: 14px; text-align: center; }
.live-name { color: #9fb7dd; font-size: 11px; margin-bottom: 4px; }
.live-val { font-size: 22px; font-weight: 700; }
.live-unit { color: #6b8099; font-size: 11px; margin-top: 2px; }

/* 检测结果 */
.sensor-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
.sensor-card { background: rgba(255,255,255,0.04); border: 1px solid rgba(255,255,255,0.08); border-radius: 12px; padding: 18px; }
.sc-title { font-weight: 700; margin-bottom: 14px; font-size: 16px; }
.sc-title.pass { color: #9be37c; } .sc-title.fail { color: #ff8888; }
.sc-row { display: flex; align-items: center; gap: 10px; line-height: 2.2; }
.sc-name { flex: 0 0 80px; color: #bcd6ff; }
.sc-val { flex: 1; color: #e8f2ff; }
.tag-ok { color: #9be37c; } .tag-no { color: #ff6b6b; }

.suggest { padding: 14px 18px; border-radius: 10px; font-weight: 600; }
.suggest.ok { background: rgba(50,200,80,0.12); color: #9be37c; border: 1px solid rgba(50,200,80,0.2); }
.suggest.no { background: rgba(255,80,80,0.12); color: #ff8888; border: 1px solid rgba(255,80,80,0.2); }

.btn-row { display: flex; gap: 14px; flex-wrap: wrap; }

/* 按钮 */
.btn { min-width: 90px; border: 1px solid rgba(255,255,255,0.16); background: rgba(255,255,255,0.04); color: #e8f2ff; border-radius: 999px; padding: 10px 18px; transition: all 0.2s; white-space: nowrap; cursor: pointer; font-size: 14px; }
.btn:hover { background: rgba(255,255,255,0.08); }
.btn.primary { background: #3f7cff; border-color: #3f7cff; color: #fff; }
.btn.primary:disabled { background: #555; border-color: #555; cursor: not-allowed; opacity: 0.5; }
.btn.secondary { background: rgba(255,255,255,0.08); color: #cbd6ff; }
.btn.small { padding: 5px 14px; font-size: 12px; min-width: auto; }

/* 结果卡片 */
.result-ok { border-color: rgba(50,200,80,0.3); }
.result-fail { border-color: rgba(255,100,100,0.3); }
.res-title { font-size: 22px; font-weight: 700; margin: 8px 0 14px; color: #9be37c; }
.res-title.fail { color: #ff6b6b; }
.res-detail { line-height: 2.1; color: #d8e8ff; }
.res-detail b { color: #fff; }
.res-servo { color: #9be37c; margin-top: 4px; }
.res-hint { color: #9fb7dd; margin-top: 6px; }
</style>
