<template>
  <div class="rec">
    <div class="section-label">放行记录</div>
    <div class="section-sub">点击记录查看检测详情 · 共 {{ records.length }} 条</div>

    <div class="table-card" v-if="records.length">
      <div class="row head">
        <span>#</span><span>航班号</span><span>飞机</span><span>机务</span><span>刹车温度</span><span>结果</span><span>时间</span>
      </div>
      <div class="row" v-for="r in records" :key="r.dispatchId" @click="showDetail(r.dispatchId)" style="cursor:pointer">
        <span class="id-col">{{ r.dispatchId }}</span>
        <span>{{ r.flightNum || '-' }}</span>
        <span>{{ r.aircraftReg || '-' }}</span>
        <span>{{ r.engineerName || r.opName || '-' }}</span>
        <span>{{ r.brakeTempAtRelease != null ? r.brakeTempAtRelease.toFixed(1)+'°C' : '-' }}</span>
        <span><span :class="statusClass(r.releaseStatus)">{{ statusLabel(r.releaseStatus) }}</span></span>
        <span class="time-col">{{ formatTime(r.confirmedAt || r.createdAt) }}</span>
      </div>
    </div>

    <div class="empty" v-else><p>暂无放行记录</p><button class="btn" @click="load">刷新</button></div>

    <!-- 详情弹窗 -->
    <div class="modal-cover" v-if="detail" @click.self="detail=null">
      <div class="modal">
        <div class="modal-hd">放行详情 #{{ detail.dispatchId }}</div>
        <div class="detail-grid">
          <div class="d-item"><span class="d-label">刹车温度</span><span class="d-val">{{ detail.wheelTemp }}°C</span></div>
          <div class="d-item"><span class="d-label">环境温度</span><span class="d-val">{{ detail.temp }}°C</span></div>
          <div class="d-item"><span class="d-label">环境湿度</span><span class="d-val">{{ detail.hum }}%RH</span></div>
          <div class="d-item"><span class="d-label">场面气压</span><span class="d-val">{{ detail.baroPressure }} Pa</span></div>
          <div class="d-item"><span class="d-label">降雨量</span><span class="d-val">{{ detail.rainfall }} ADC</span></div>
          <div class="d-item"><span class="d-label">能见度</span><span class="d-val">{{ detail.vis }} ADC</span></div>
          <div class="d-item"><span class="d-label">振动</span><span class="d-val" :class="detail.vib?'alarm':'ok'">{{ detail.vib ? '⚠异常' : '✅正常' }}</span></div>
          <div class="d-item"><span class="d-label">倾斜</span><span class="d-val" :class="detail.tilt?'alarm':'ok'">{{ detail.tilt ? '⚠倾斜' : '✅水平' }}</span></div>
          <div class="d-item"><span class="d-label">门锁</span><span class="d-val" :class="detail.magnetClose?'alarm':'ok'">{{ detail.magnetClose ? '⚠未闭合' : '✅已闭合' }}</span></div>
          <div class="d-item"><span class="d-label">烟雾</span><span class="d-val" :class="detail.smoke?'alarm':'ok'">{{ detail.smoke ? '⚠有烟' : '✅无烟' }}</span></div>
          <div class="d-item"><span class="d-label">火焰</span><span class="d-val" :class="detail.flame?'alarm':'ok'">{{ detail.flame ? '⚠有火' : '✅无火' }}</span></div>
        </div>
        <button class="btn" @click="detail=null" style="margin-top:16px">关闭</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../api/index.js'

const records = ref([])
const detail = ref(null)

onMounted(() => load())

async function load() {
  const res = await api.getRecords(50)
  if (res.success) records.value = res.records || []
}

async function showDetail(dispatchId) {
  const res = await api.getDispatchDetail(dispatchId)
  if (res.success) detail.value = { dispatchId, ...res.data }
}

function statusClass(s) {
  if (s === 'PASS' || s === 'CONFIRMED') return 'tag-ok'
  if (s === 'FAIL') return 'tag-no'
  return 'tag-pending'
}
function statusLabel(s) {
  if (s === 'PASS') return '✅ 通过'
  if (s === 'CONFIRMED') return '🛫 已放行'
  if (s === 'FAIL') return '❌ 不通过'
  return s || '-'
}
function formatTime(t) {
  if (!t) return '-'
  return t.replace('T',' ').substring(0, 19)
}
</script>

<style scoped>
.rec { display: flex; flex-direction: column; gap: 16px; }
.section-label { font-size: 20px; font-weight: 700; color: #f8fbff; }
.section-sub { color: #a9c3ff; font-size: 14px; }

.table-card { background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08); border-radius: 12px; padding: 16px; }
.row { display: grid; grid-template-columns: 0.3fr 0.7fr 0.7fr 0.7fr 0.7fr 0.7fr 1fr; gap: 8px; padding: 10px 8px; border-radius: 8px; align-items: center; font-size: 13px; }
.row.head { color: #9fb7dd; font-size: 11px; text-transform: uppercase; letter-spacing: 0.04em; border-bottom: 1px solid rgba(255,255,255,0.08); }
.row:not(.head):hover { background: rgba(63,124,255,0.08); }
.row:not(.head) { color: #d8e8ff; }
.id-col { color: #6b8099; font-family: monospace; }
.time-col { font-size: 12px; color: #9fb7dd; font-family: monospace; }
.tag-ok { color: #9be37c; font-weight: 600; }
.tag-no { color: #ff6b6b; font-weight: 600; }
.tag-pending { color: #f0c060; }

.modal-cover { position: fixed; inset: 0; background: rgba(0,0,0,0.6); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #142040; border: 1px solid rgba(255,255,255,0.1); border-radius: 14px; padding: 28px; width: 480px; max-width: 90vw; max-height: 80vh; overflow-y: auto; }
.modal-hd { color: #7fc7ff; font-size: 16px; font-weight: 700; margin-bottom: 20px; }
.detail-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.d-item { display: flex; justify-content: space-between; align-items: center; padding: 8px 12px; background: rgba(255,255,255,0.03); border-radius: 6px; }
.d-label { color: #9fb7dd; font-size: 13px; }
.d-val { color: #e8f2ff; font-weight: 600; font-size: 13px; }
.d-val.ok { color: #9be37c; }
.d-val.alarm { color: #ff6b6b; }

.empty { text-align: center; padding: 40px; color: #9fb7dd; }
.btn { border: 1px solid rgba(255,255,255,0.16); background: rgba(255,255,255,0.04); color: #e8f2ff; border-radius: 999px; padding: 8px 20px; cursor: pointer; margin-top: 12px; }
.btn:hover { background: rgba(255,255,255,0.08); }
</style>
