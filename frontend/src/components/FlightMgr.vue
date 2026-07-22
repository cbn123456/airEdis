<template>
  <div class="fm">
    <div class="section-label">航班管理</div>
    <div class="section-sub">添加新航班或查看现有航班</div>

    <!-- 添加表单 -->
    <div class="form-card">
      <div class="card-hd">添加航班</div>
      <div class="form-row">
        <label>航班号</label>
        <input v-model="form.flightNum" placeholder="如 CA1234" />
      </div>
      <div class="form-row">
        <label>飞机</label>
        <select v-model="form.aircraftId">
          <option v-for="a in aircrafts" :key="a.id" :value="a.id">{{ a.registration }} ({{ a.model }})</option>
        </select>
      </div>
      <div class="form-row">
        <label>起飞机场</label>
        <select v-model="form.dep">
          <option v-for="a in airports" :key="a.code" :value="a.code">{{ a.name }}</option>
        </select>
      </div>
      <div class="form-row">
        <label>到达机场</label>
        <select v-model="form.arr">
          <option v-for="a in airports" :key="a.code" :value="a.code">{{ a.name }}</option>
        </select>
      </div>
      <div class="form-row">
        <label>计划起飞时间</label>
        <input v-model="form.scheduledTime" type="text" placeholder="2026-07-10 20:00" />
      </div>
      <button class="btn primary" @click="addFlight">添加航班</button>
      <span class="msg" :class="msgOk ? 'ok' : 'err'" v-if="msg">{{ msg }}</span>
    </div>

    <!-- 现有航班列表 -->
    <div class="table-card" v-if="flights.length">
      <div class="card-hd">现有航班 ({{ flights.length }})</div>
      <div class="row head">
        <span>航班号</span><span>飞机</span><span>起降</span><span>时间</span><span>状态</span>
      </div>
      <div class="row" v-for="f in flights" :key="f.id">
        <span>{{ f.flight }}</span><span>{{ f.tail }}</span><span>{{ f.route }}</span><span>{{ f.plan }}</span><span>{{ f.status }}</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../api/index.js'

const form = ref({ flightNum: '', aircraftId: 1, dep: 'ZBAA', arr: 'ZSSS', scheduledTime: '' })
const aircrafts = ref([])
const flights = ref([])
const msg = ref('')
const msgOk = ref(false)

const airports = [
  { code: 'ZBAA', name: '北京首都' }, { code: 'ZBAD', name: '北京大兴' },
  { code: 'ZSSS', name: '上海虹桥' }, { code: 'ZSPD', name: '上海浦东' },
  { code: 'ZGGG', name: '广州白云' }, { code: 'ZGSZ', name: '深圳宝安' },
  { code: 'ZUUU', name: '成都双流' }, { code: 'ZUCK', name: '重庆江北' },
  { code: 'ZLXY', name: '西安咸阳' }, { code: 'ZJSY', name: '三亚凤凰' },
]

onMounted(async () => {
  const [a, f] = await Promise.all([api.getAircrafts(), api.getFlights()])
  if (a.success) aircrafts.value = a.aircrafts
  if (f.success) flights.value = f.flights || []
})

async function addFlight() {
  msg.value = ''
  if (!form.value.flightNum || !form.value.scheduledTime) {
    msg.value = '请填写航班号和时间'; msgOk.value = false; return
  }
  const res = await api.addFlight({...form.value})
  msg.value = res.message || (res.success ? '添加成功' : '添加失败')
  msgOk.value = res.success
  if (res.success) {
    form.value.flightNum = ''; form.value.scheduledTime = ''
    const f = await api.getFlights()
    if (f.success) flights.value = f.flights || []
  }
}
</script>

<style scoped>
.fm { display: flex; flex-direction: column; gap: 20px; }
.section-label { font-size: 20px; font-weight: 700; color: #f8fbff; }
.section-sub { color: #a9c3ff; font-size: 14px; }

.form-card, .table-card {
  background: rgba(255,255,255,0.05); border: 1px solid rgba(255,255,255,0.08);
  border-radius: 12px; padding: 20px;
}
.card-hd { color: #7fc7ff; font-size: 15px; font-weight: 600; margin-bottom: 16px; }
.form-row { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.form-row label { width: 100px; color: #bcd6ff; text-align: right; flex-shrink: 0; }
.form-row input, .form-row select {
  flex: 1; background: rgba(255,255,255,0.08); border: 1px solid rgba(255,255,255,0.14);
  color: #fff; padding: 8px 12px; border-radius: 6px; max-width: 320px;
}
.form-row select option {
  background: #1a2540; color: #fff;
}

.row { display: grid; grid-template-columns: 1fr 1fr 2fr 1.3fr 1fr; gap: 12px; padding: 10px 12px; border-radius: 8px; }
.row.head { color: #9fb7dd; font-size: 12px; text-transform: uppercase; border-bottom: 1px solid rgba(255,255,255,0.08); }

.btn { border: 1px solid rgba(255,255,255,0.16); background: rgba(255,255,255,0.04); color: #e8f2ff; border-radius: 999px; padding: 10px 24px; margin-top: 8px; }
.btn.primary { background: #3f7cff; border-color: #3f7cff; }

.msg { margin-left: 16px; } .msg.ok { color: #9be37c; } .msg.err { color: #ff6b6b; }
</style>
