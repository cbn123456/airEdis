<template>
  <div class="db">
    <!-- ====== ROW 0: Hero KPI ====== -->
    <div class="hero-row">
      <div class="hero-card brake" ref="heroBrake">
        <div class="hero-label">刹车温度</div>
        <div ref="waterBall" style="width:180px;height:180px"></div>
        <div class="hero-sub">阈值 {{ thresholdVal }}°C</div>
      </div>
      <div class="hero-stats">
        <div class="mini-card" v-for="m in miniStats" :key="m.label">
          <div class="mini-icon">{{ m.icon }}</div>
          <div class="mini-body">
            <div class="mini-label">{{ m.label }}</div>
            <div class="mini-val" :style="{color:m.color}">{{ m.val }}</div>
            <div class="mini-unit">{{ m.unit }}</div>
          </div>
        </div>
      </div>
    </div>

    <!-- ====== ROW 1: Radar + Gauge cluster ====== -->
    <div class="row-2">
      <div class="panel"><div class="p-hd"><span class="dot blue"></span> 传感器综合雷达</div><div ref="cRadar" style="height:340px"></div></div>
      <div class="panel"><div class="p-hd"><span class="dot green"></span> 环境监测仪表盘</div><div ref="cGauges" style="height:340px"></div></div>
    </div>

    <!-- ====== ROW 2: Temp trend + EffectScatter ====== -->
    <div class="row-2">
      <div class="panel wide"><div class="p-hd"><span class="dot red"></span> 温度 & 湿度趋势 (60秒窗口)</div><div ref="cTrend" style="height:300px"></div></div>
      <div class="panel"><div class="p-hd"><span class="dot yellow"></span> 实时数据脉冲</div><div ref="cScatter" style="height:300px"></div></div>
    </div>

    <!-- ====== ROW 3: Binary status + Bar comparison ====== -->
    <div class="row-2">
      <div class="panel"><div class="p-hd"><span class="dot red"></span> 安防 & 机械状态</div><div ref="cAlarm" style="height:280px"></div></div>
      <div class="panel"><div class="p-hd"><span class="dot violet"></span> 传感器读数对比</div><div ref="cBar" style="height:280px"></div></div>
    </div>

    <!-- ====== ROW 4: Donut + Heatmap ====== -->
    <div class="row-2">
      <div class="panel"><div class="p-hd"><span class="dot aqua"></span> 放行检测通过率</div><div ref="cDonut" style="height:260px"></div></div>
      <div class="panel"><div class="p-hd"><span class="dot yellow"></span> 告警时段分布</div><div ref="cHeat" style="height:260px"></div></div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import api from '../api/index.js'

// ---- Refs ----
const waterBall = ref(null)
const cRadar = ref(null)
const cGauges = ref(null)
const cTrend = ref(null)
const cScatter = ref(null)
const cAlarm = ref(null)
const cBar = ref(null)
const cDonut = ref(null)
const cHeat = ref(null)

const thresholdVal = ref('80.0')

const miniStats = ref([
  { icon:'🌡️', label:'环境温度', val:'--', unit:'°C', color:'#7fc7ff' },
  { icon:'💧', label:'环境湿度', val:'--', unit:'%RH', color:'#bcd6ff' },
  { icon:'📊', label:'场面气压', val:'--', unit:'hPa', color:'#f0c060' },
  { icon:'☀️', label:'能见度', val:'--', unit:'ADC', color:'#c5a3ff' },
  { icon:'🌧️', label:'降雨量', val:'--', unit:'ADC', color:'#6cd4ff' },
  { icon:'🌡️', label:'W601温度', val:'--', unit:'°C', color:'#ff9f43' },
  { icon:'💧', label:'W601湿度', val:'--', unit:'%RH', color:'#54a0ff' },
])

// ---- Instances + History ----
const MAX = 40
const hist = { t:Array(MAX).fill(''), brake:Array(MAX).fill(null), amb:Array(MAX).fill(null), hum:Array(MAX).fill(null), press:Array(MAX).fill(null) }
let ins = {}, timer, rh

// ====== WATER BALL (custom renderItem) ======
function initWaterBall() {
  const el = waterBall.value
  if (!el) return
  ins.wb = echarts.init(el)
  function makeOption(value) {
    const v = Math.min(100, Math.max(0, Number(value) || 25))
    const c = v > 80 ? '#d03b3b' : v > 60 ? '#ec835a' : v > 40 ? '#fab219' : '#0ca30c'
    return {
      series: [{
        type: 'custom', coordinateSystem: 'none',
        renderItem(params, api) {
          const cx = api.getWidth() / 2, cy = api.getHeight() / 2 + 10
          const R = Math.min(cx, cy) - 8
          const level = v / 100
          const y0 = cy + R - level * 2 * R
          const children = []
          // Background circle
          children.push({ type:'circle', shape:{cx,cy,r:R}, style:{fill:'rgba(255,255,255,0.04)',stroke:'rgba(255,255,255,0.08)',lineWidth:2} })
          // Water body (clipped)
          const waveH = 8, waveW = 50
          const pts = []
          for (let x = cx - R; x <= cx + R; x += 2) {
            const dx = x - cx
            const maxY = Math.sqrt(Math.max(0, R*R - dx*dx))
            const waveY = Math.sin((x + (Date.now()/400)%(waveW*2)) / waveW * Math.PI * 2) * waveH
            const y = cy - (level * 2 * R - R) + waveY
            pts.push([x, Math.min(cy + maxY, Math.max(cy - maxY, y))])
          }
          children.push({ type:'polygon', shape:{points:pts}, style:{fill:c,opacity:0.75} })
          // Glossy highlight
          children.push({ type:'ellipse', shape:{cx:cx-R*0.3,cy:cy-R*0.35,rx:R*0.35,ry:R*0.12}, style:{fill:'rgba(255,255,255,0.18)'} })
          // Center text
          return { type:'group', children }
        },
        data: [{ value: v }]
      }],
      graphic: [
        { type:'text', left:'center', top:'42%', style:{text:`${v.toFixed(1)}°C`,font:'bold 28px system-ui',fill:'#fff',textAlign:'center'} },
        { type:'text', left:'center', top:'56%', style:{text:'刹车温度',font:'13px system-ui',fill:'#9fb7dd',textAlign:'center'} },
      ]
    }
  }
  ins.wb.setOption(makeOption(25))
  ins._wbOpt = makeOption
}

// ====== RADAR ======
function initRadar() {
  ins.rd = echarts.init(cRadar.value)
  ins.rd.setOption({
    tooltip:{},
    legend:{bottom:0,textStyle:{color:'#898781',fontSize:10},data:['实时值','告警线']},
    radar:{
      center:['50%','48%'],radius:'62%',
      indicator:[
        {name:'刹车温度\n/120°C',max:120},{name:'环境温度\n/60°C',max:60},
        {name:'湿度\n/100%',max:100},{name:'气压\n/110KPa',max:120},
        {name:'能见度\n/4095',max:5},{name:'降雨量\n/4095',max:5},
      ],
      axisName:{color:'#9fb7dd',fontSize:10,borderRadius:3,padding:[2,5],backgroundColor:'rgba(0,0,0,0.3)'},
      splitArea:{areaStyle:{color:['rgba(255,255,255,0.01)','rgba(255,255,255,0.03)']}},
      splitLine:{lineStyle:{color:'rgba(255,255,255,0.06)'}},
      axisLine:{lineStyle:{color:'rgba(255,255,255,0.06)'}},
    },
    series:[{type:'radar',symbol:'circle',symbolSize:5,lineStyle:{width:2,shadowBlur:8,shadowColor:'rgba(57,135,229,0.4)'},
      areaStyle:{color:'rgba(57,135,229,0.12)'},
      data:[{value:[25,28,55,101,3.5,0.8],name:'实时值',lineStyle:{color:'#3987e5'},itemStyle:{color:'#3987e5'}},
            {value:[80,50,95,110,4.1,1.0],name:'告警线',lineStyle:{color:'#e66767',type:'dashed',width:1},symbol:'none',areaStyle:{opacity:0}}]
    }]
  })
}

// ====== 4× GAUGE cluster ======
function initGauges() {
  ins.gg = echarts.init(cGauges.value)
  const G = (i, name, max, unit, colorStops, val) => ({
    type:'gauge', center:[(i%2===0?25:75)+'%', (i<2?32:74)+'%'], radius:'38%',
    startAngle:200, endAngle:-20, min:0, max,
    axisLine:{lineStyle:{width:14,color:colorStops}},
    pointer:{length:'55%',width:3,itemStyle:{color:'#e8f2ff'}},
    axisTick:{show:false}, splitLine:{show:false},
    axisLabel:{show:false},
    detail:{fontSize:16,color:'#fff',offsetCenter:[0,'60%'],formatter:`{value}${unit}`},
    title:{offsetCenter:[0,'85%'],fontSize:11,color:'#9fb7dd'},
    data:[{value:val,name}]
  })
  ins.gg.setOption({
    series:[
      G(0,'湿度',100,'%',[[0.3,'#d03b3b'],[0.5,'#fab219'],[0.7,'#9be37c'],[1,'#0ca30c']],55),
      G(1,'气压',1200,'',[[0.2,'#d03b3b'],[0.5,'#fab219'],[0.7,'#9be37c'],[1,'#0ca30c']],1013),
      G(2,'能见度',4100,'',[[0.1,'#d03b3b'],[0.3,'#ec835a'],[0.5,'#fab219'],[1,'#0ca30c']],2000),
      G(3,'降雨量',4100,'',[[0.1,'#0ca30c'],[0.3,'#fab219'],[0.6,'#ec835a'],[1,'#d03b3b']],3000),
    ]
  })
}

// ====== TREND (3-axis area line) ======
function initTrend() {
  ins.td = echarts.init(cTrend.value)
  ins.td.setOption({
    tooltip:{trigger:'axis'},
    legend:{data:['刹车温度','环境温度','环境湿度'],bottom:0,textStyle:{color:'#898781',fontSize:10}},
    grid:{top:12,left:50,right:55,bottom:34},
    xAxis:{type:'category',data:hist.t,axisLabel:{color:'#898781',fontSize:9,interval:5},axisLine:{lineStyle:{color:'rgba(255,255,255,0.08)'}}},
    yAxis:[
      {type:'value',name:'°C',nameTextStyle:{color:'#898781',fontSize:9},axisLabel:{color:'#898781',fontSize:9},splitLine:{lineStyle:{color:'rgba(255,255,255,0.04)'}}},
      {type:'value',name:'%RH',nameTextStyle:{color:'#898781',fontSize:9},axisLabel:{color:'#898781',fontSize:9},splitLine:{show:false}},
    ],
    series:[
      {name:'刹车温度',type:'line',smooth:true,data:Array(MAX).fill(null),symbol:'none',
        lineStyle:{color:'#e66767',width:2.5,shadowBlur:6,shadowColor:'rgba(230,103,103,0.3)'},
        areaStyle:{color:new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:'#e6676740'},{offset:1,color:'#e6676700'}])}},
      {name:'环境温度',type:'line',smooth:true,data:Array(MAX).fill(null),symbol:'none',
        lineStyle:{color:'#3987e5',width:2.5,shadowBlur:6,shadowColor:'rgba(57,135,229,0.3)'},
        areaStyle:{color:new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:'#3987e540'},{offset:1,color:'#3987e500'}])}},
      {name:'环境湿度',type:'line',smooth:true,yAxisIndex:1,data:Array(MAX).fill(null),symbol:'none',
        lineStyle:{color:'#199e70',width:2.5,shadowBlur:6,shadowColor:'rgba(25,158,112,0.3)'},
        areaStyle:{color:new echarts.graphic.LinearGradient(0,0,0,1,[{offset:0,color:'#199e7040'},{offset:1,color:'#199e7000'}])}},
    ]
  })
}

// ====== EFFECT SCATTER ======
function initScatter() {
  ins.sc = echarts.init(cScatter.value)
  ins.sc.setOption({
    grid:{top:20,left:50,right:20,bottom:30},
    xAxis:{type:'value',min:-1,max:11,axisLabel:{show:false},splitLine:{show:false},axisLine:{show:false},axisTick:{show:false}},
    yAxis:{type:'value',min:0,max:100,axisLabel:{color:'#898781',fontSize:9},splitLine:{lineStyle:{color:'rgba(255,255,255,0.04)'}}},
    series:[
      {type:'effectScatter',symbol:'circle',symbolSize:18,data:[[0,50]],label:{show:true,formatter:'刹车温度',position:'right',color:'#e66767',fontSize:11},
        rippleEffect:{brushType:'stroke',scale:3,period:3,color:'#e66767'},itemStyle:{color:'#e66767'}},
      {type:'effectScatter',symbol:'circle',symbolSize:16,data:[[2,50]],label:{show:true,formatter:'环境温度',position:'right',color:'#3987e5',fontSize:11},
        rippleEffect:{brushType:'stroke',scale:3,period:3.5,color:'#3987e5'},itemStyle:{color:'#3987e5'}},
      {type:'effectScatter',symbol:'circle',symbolSize:14,data:[[4,50]],label:{show:true,formatter:'湿度',position:'right',color:'#199e70',fontSize:11},
        rippleEffect:{brushType:'stroke',scale:3,period:4,color:'#199e70'},itemStyle:{color:'#199e70'}},
      {type:'effectScatter',symbol:'circle',symbolSize:12,data:[[6,50]],label:{show:true,formatter:'气压',position:'right',color:'#c98500',fontSize:11},
        rippleEffect:{brushType:'stroke',scale:3,period:3.2,color:'#c98500'},itemStyle:{color:'#c98500'}},
      {type:'effectScatter',symbol:'circle',symbolSize:10,data:[[8,50]],label:{show:true,formatter:'能见度',position:'right',color:'#9085e9',fontSize:11},
        rippleEffect:{brushType:'stroke',scale:3,period:4.2,color:'#9085e9'},itemStyle:{color:'#9085e9'}},
    ]
  })
}

// ====== ALARM BAR (custom rounded bar with glow) ======
function initAlarm() {
  ins.al = echarts.init(cAlarm.value)
  ins.al.setOption({
    tooltip:{trigger:'axis'},
    grid:{left:80,right:40,top:10,bottom:20},
    xAxis:{type:'value',min:0,max:1,axisLabel:{color:'#898781',fontSize:10},splitLine:{lineStyle:{color:'rgba(255,255,255,0.04)'}}},
    yAxis:{type:'category',data:['火焰','烟雾','振动','倾斜','门锁'],axisLabel:{color:'#e8f2ff',fontSize:12},axisLine:{lineStyle:{color:'rgba(255,255,255,0.08)'}},axisTick:{show:false}},
    series:[{
      type:'bar',barWidth:20,itemStyle:{borderRadius:[0,6,6,0]},
      data:[
        {value:0,itemStyle:{color:'#0ca30c'}},
        {value:0,itemStyle:{color:'#0ca30c'}},
        {value:0,itemStyle:{color:'#0ca30c'}},
        {value:0,itemStyle:{color:'#0ca30c'}},
        {value:0,itemStyle:{color:'#0ca30c'}},
      ],
      label:{show:true,position:'right',fontSize:13,fontWeight:'bold',formatter:p=>p.value===1?'⚠️ 异常':'✅ 正常',color:'#c3c2b7'},
      emphasis:{itemStyle:{shadowBlur:10,shadowColor:'rgba(255,255,255,0.3)'}},
    }]
  })
}

// ====== BAR comparison ======
function initBar() {
  ins.br = echarts.init(cBar.value)
  ins.br.setOption({
    tooltip:{trigger:'axis'},
    legend:{bottom:0,textStyle:{color:'#898781',fontSize:10},data:['当前值','正常上限']},
    grid:{left:90,right:30,top:10,bottom:34},
    xAxis:{type:'value',axisLabel:{color:'#898781',fontSize:9},splitLine:{lineStyle:{color:'rgba(255,255,255,0.04)'}}},
    yAxis:{type:'category',data:['烟雾ADC','光照','雨量','气压KPa','湿度%','环境°C','刹车°C'],axisLabel:{color:'#e8f2ff',fontSize:11},axisTick:{show:false},axisLine:{lineStyle:{color:'rgba(255,255,255,0.08)'}}},
    series:[
      {name:'当前值',type:'bar',barWidth:12,itemStyle:{borderRadius:[0,6,6,0],color:new echarts.graphic.LinearGradient(0,0,1,0,[{offset:0,color:'#3987e5'},{offset:1,color:'#86b6ef'}])},
        data:Array(7).fill(0),label:{show:true,position:'right',fontSize:10,color:'#c3c2b7'}},
      {name:'正常上限',type:'bar',barWidth:12,itemStyle:{borderRadius:[0,6,6,0],color:'rgba(230,103,103,0.3)',borderColor:'#e66767',borderWidth:1,borderType:'dashed'},
        data:Array(7).fill(0)},
    ]
  })
}

// ====== DONUT ======
function initDonut() {
  ins.dn = echarts.init(cDonut.value)
  ins.dn.setOption({
    tooltip:{},
    legend:{bottom:0,textStyle:{color:'#898781',fontSize:10}},
    series:[{
      type:'pie',radius:['55%','78%'],center:['50%','46%'],avoidLabelOverlap:false,
      itemStyle:{borderColor:'rgba(15,23,42,1)',borderWidth:4,borderRadius:4},
      label:{show:true,position:'outside',color:'#c3c2b7',fontSize:11},
      emphasis:{label:{fontSize:16,fontWeight:'bold'},shadowBlur:14,shadowColor:'rgba(0,0,0,0.5)'},
      data:[
        {value:80,name:'✅ 检测通过',itemStyle:{color:'#0ca30c'}},
        {value:15,name:'⚠️ 检测失败',itemStyle:{color:'#ec835a'}},
        {value:5,name:'⏳ 待检测',itemStyle:{color:'#fab219'}},
      ]
    }]
  })
}

// ====== HEATMAP calendar ======
function initHeat() {
  ins.ht = echarts.init(cHeat.value)
  // Generate 24 hours × 7 days dummy alert data
  const hours = ['00:00','02:00','04:00','06:00','08:00','10:00','12:00','14:00','16:00','18:00','20:00','22:00']
  const days = ['周一','周二','周三','周四','周五','周六','周日']
  const data = []
  for (let hi = 0; hi < hours.length; hi++)
    for (let di = 0; di < days.length; di++)
      data.push([hi, di, 0])
  ins.ht.setOption({
    tooltip:{},
    grid:{left:60,right:30,top:10,bottom:24},
    xAxis:{type:'category',data:hours,axisLabel:{color:'#898781',fontSize:9},axisLine:{lineStyle:{color:'rgba(255,255,255,0.08)'}}},
    yAxis:{type:'category',data:days,axisLabel:{color:'#898781',fontSize:10},axisLine:{lineStyle:{color:'rgba(255,255,255,0.08)'}}},
    visualMap:{min:0,max:5,calculable:true,orient:'vertical',right:2,bottom:20,textStyle:{color:'#898781'},inRange:{color:['rgba(255,255,255,0.03)','#fab219','#ec835a','#d03b3b']}},
    series:[{type:'heatmap',data,label:{show:false},emphasis:{itemStyle:{shadowBlur:8,shadowColor:'rgba(0,0,0,0.5)'}}}]
  })
}

// ====== ALL INIT ======
function initAll() {
  initWaterBall()
  initRadar()
  initGauges()
  initTrend()
  initScatter()
  initAlarm()
  initBar()
  initDonut()
  initHeat()
}

// ====== REFRESH ======
async function refresh() {
  const r = await api.getLatestStatus(1)
  if (!r.success || !r.sensors) return
  const s = r.sensors, d = r.data || {}
  const brake = s.brake_temp ?? 25, amb = s.amb_temp ?? 28
  const hum = s.hum ?? 55, press = s.baro_pressure ?? 101325
  const vis = s.vis ?? 0, rain = s.rainfall ?? 0
  thresholdVal.value = (d.threshold || 80).toFixed(1)

  // Mini stats
  miniStats.value = [
    { icon:'🌡️', label:'环境温度', val:amb.toFixed(1), unit:'°C', color:amb>45?'#ec835a':'#7fc7ff' },
    { icon:'💧', label:'环境湿度', val:hum.toFixed(1), unit:'%RH', color:hum>90?'#fab219':'#bcd6ff' },
    { icon:'📊', label:'场面气压', val:(press/10).toFixed(0), unit:'hPa', color:'#f0c060' },
    { icon:'☀️', label:'能见度', val:vis, unit:'ADC', color:vis<200?'#ec835a':'#c5a3ff' },
    { icon:'🌧️', label:'降雨量', val:rain, unit:'ADC', color:rain<500?'#ec835a':'#6cd4ff' },
    { icon:'🌡️', label:'W601温度', val:(s.w601_temp??0).toFixed(1), unit:'°C', color:s.w601_temp>40?'#ec835a':'#ff9f43' },
    { icon:'💧', label:'W601湿度', val:(s.w601_hum??0).toFixed(1), unit:'%RH', color:s.w601_hum>90?'#fab219':'#54a0ff' },
  ]

  // History
  const now = new Date().toLocaleTimeString('zh-CN',{hour12:false})
  hist.t.shift(); hist.t.push(now.slice(0,5))
  hist.brake.shift(); hist.brake.push(brake)
  hist.amb.shift(); hist.amb.push(amb)
  hist.hum.shift(); hist.hum.push(hum)
  hist.press.shift(); hist.press.push(press/10)

  // Water ball
  if (ins.wb) ins.wb.setOption(ins._wbOpt(brake))

  // Radar
  ins.rd?.setOption({series:[{data:[
    {value:[brake,amb,hum,press/1000,vis/1000,rain/1000],name:'实时值',lineStyle:{color:'#3987e5',width:2},itemStyle:{color:'#3987e5'},areaStyle:{color:'rgba(57,135,229,0.12)'}},
    {value:[80,50,95,110,4.1,1.0],name:'告警线',lineStyle:{color:'#e66767',type:'dashed',width:1},symbol:'none',areaStyle:{opacity:0}},
  ]}]})

  // Gauges
  ins.gg?.setOption({series:[
    {data:[{value:hum,name:'湿度'}]},{data:[{value:+(press/100).toFixed(0),name:'气压'}]},
    {data:[{value:vis,name:'能见度'}]},{data:[{value:rain,name:'降雨量'}]},
  ]})

  // Trend
  ins.td?.setOption({xAxis:{data:hist.t},series:[{data:[...hist.brake]},{data:[...hist.amb]},{data:[...hist.hum]}]})

  // Scatter — update positions based on values
  const scData = [
    [0, Math.min(95, brake/120*100)],
    [2, Math.min(95, amb/60*100)],
    [4, Math.min(95, hum)],
    [6, Math.min(95, press/110000*100)],
    [8, Math.min(95, vis/4095*100)],
  ]
  ins.sc?.setOption({series:scData.map((d,i)=> ({data:[d]}))})

  // Alarm bar
  ins.al?.setOption({series:[{data:[
    {value:s.flame===1?1:0,itemStyle:{color:s.flame===1?'#d03b3b':'#0ca30c'}},
    {value:s.smoke===1?1:0,itemStyle:{color:s.smoke===1?'#d03b3b':'#0ca30c'}},
    {value:s.vib===1?1:0,itemStyle:{color:s.vib===1?'#d03b3b':'#0ca30c'}},
    {value:s.tilt===1?1:0,itemStyle:{color:s.tilt===1?'#d03b3b':'#0ca30c'}},
    {value:s.magnet_close===1?1:0,itemStyle:{color:s.magnet_close===1?'#d03b3b':'#0ca30c'}},
  ]}]})

  // Bar comparison (normalized)
  ins.br?.setOption({series:[
    {data:[s.smoke||0, vis, rain, press/1000, hum, amb, brake]},
    {data:[1, 4095, 4095, 110, 95, 50, 80]},
  ]})

  // Heatmap — accumulate alert count for current hour/day
  const dd = new Date()
  const hi = Math.floor(dd.getHours() / 2)
  const di = (dd.getDay() + 6) % 7
  if (ins.ht) {
    const opt = ins.ht.getOption()
    const hd = opt.series[0].data
    const idx = hd.findIndex(v => v[0]===hi && v[1]===di)
    if (idx >= 0) hd[idx][2] = Math.min(5, (hd[idx][2]||0) + (s.vib||s.smoke||s.flame||s.tilt||(s.magnet_close) ? 1 : 0))
    ins.ht.setOption({series:[{data:hd}]})
  }
  // Donut — real dispatch stats
  try {
    const ds = await api.getDispatchStats()
    if (ds.success) {
      ins.dn?.setOption({series:[{data:[
        {value:ds.pass||0, name:'检测通过', itemStyle:{color:'#0ca30c'}},
        {value:ds.fail||0, name:'检测失败', itemStyle:{color:'#ec835a'}},
        {value:ds.pending||0, name:'待检测航班', itemStyle:{color:'#fab219'}},
      ]}]})
    }
  } catch(e) {}
}

// ====== LIFE CYCLE ======
onMounted(async () => {
  await nextTick()
  initAll()
  await refresh()
  timer = setInterval(refresh, 2000)
  rh = () => Object.values(ins).forEach(i => i?.resize?.())
  window.addEventListener('resize', rh)
})
onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('resize', rh)
  Object.values(ins).forEach(i => i?.dispose?.())
})
</script>

<style scoped>
.db { display:flex; flex-direction:column; gap:12px; font-family:system-ui,-apple-system,"Segoe UI",sans-serif; }

/* Hero row */
.hero-row { display:grid; grid-template-columns:200px 1fr; gap:12px; }
.hero-card.brake { background:linear-gradient(180deg,rgba(255,255,255,0.04),rgba(255,255,255,0.01)); border:1px solid rgba(255,255,255,0.06); border-radius:12px; padding:14px; display:flex; flex-direction:column; align-items:center; }
.hero-label { font-size:14px; font-weight:700; color:#f8fbff; margin-bottom:4px; }
.hero-sub  { font-size:11px; color:#898781; margin-top:4px; }
.hero-stats { display:grid; grid-template-columns:repeat(4,1fr); gap:10px; }
.mini-card { background:rgba(255,255,255,0.03); border:1px solid rgba(255,255,255,0.05); border-radius:10px; padding:14px; display:flex; align-items:center; gap:12px; }
.mini-icon { font-size:24px; }
.mini-body { display:flex; flex-direction:column; }
.mini-label { font-size:11px; color:#898781; }
.mini-val   { font-size:20px; font-weight:700; }
.mini-unit  { font-size:10px; color:#898781; }

/* Chart rows */
.row-2 { display:grid; grid-template-columns:1fr 1fr; gap:12px; }
.panel { background:rgba(255,255,255,0.025); border:1px solid rgba(255,255,255,0.05); border-radius:10px; padding:14px; }
.panel.wide { grid-column:span 1; }
.p-hd { font-size:13px; font-weight:600; color:#c3c2b7; margin-bottom:6px; padding-bottom:8px; border-bottom:1px solid rgba(255,255,255,0.04); display:flex; align-items:center; gap:8px; }
.dot { width:8px; height:8px; border-radius:50%; display:inline-block; }
.dot.blue{background:#3987e5;box-shadow:0 0 6px #3987e5}.dot.green{background:#0ca30c;box-shadow:0 0 6px #0ca30c}
.dot.red{background:#e66767;box-shadow:0 0 6px #e66767}.dot.yellow{background:#fab219;box-shadow:0 0 6px #fab219}
.dot.violet{background:#9085e9;box-shadow:0 0 6px #9085e9}.dot.aqua{background:#199e70;box-shadow:0 0 6px #199e70}
</style>
