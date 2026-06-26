<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="stats-panel">
    <!-- 顶部统计卡片 -->
    <div class="st-toolbar">
      <div class="st-cards">
        <div class="st-card" v-for="c in cards" :key="c.label">
          <div class="stc-icon" :style="{ background: c.bg }">{{ c.icon }}</div>
          <div class="stc-info">
            <div class="stc-label">{{ c.label }}</div>
            <div class="stc-val" :style="{ color: c.color }">{{ c.value }}</div>
          </div>
        </div>
      </div>
      <el-button type="primary" size="small" @click="refreshAll" :loading="loading">
        <el-icon>
          <Refresh />
        </el-icon> 刷新
      </el-button>
    </div>

    <!-- 天气查询区域 -->
    <div class="weather-section">
      <div class="ws-header">
        <h3>天气数据查询</h3>
        <div class="ws-controls">
          <el-input v-model="queryCity" placeholder="输入城市名" size="small" style="width:140px" clearable />
          <el-select v-model="queryDays" size="small" style="width:100px">
            <el-option label="3天" value="3d" />
            <el-option label="7天" value="7d" />
            <el-option label="10天" value="10d" />
            <el-option label="15天" value="15d" />
          </el-select>
          <el-button type="primary" size="small" @click="queryWeather" :loading="weatherLoading">查询</el-button>
        </div>
      </div>

      <!-- 实时天气 -->
      <div class="now-weather" v-if="nowWeather">
        <div class="nw-main">
          <img v-if="nowWeather.icon" :src="`https://a.hecdn.net/img/plugin/${nowWeather.icon}.png`" class="nw-icon" />
          <div class="nw-temp">{{ nowWeather.temp }}°</div>
          <div class="nw-text">{{ nowWeather.text }}</div>
        </div>
        <div class="nw-details">
          <div class="nwd-item"><label>体感</label><span>{{ nowWeather.feelsLike }}°</span></div>
          <div class="nwd-item"><label>湿度</label><span>{{ nowWeather.humidity }}%</span></div>
          <div class="nwd-item"><label>风速</label><span>{{ nowWeather.windSpeed }}km/h</span></div>
          <div class="nwd-item"><label>气压</label><span>{{ nowWeather.pressure }}hPa</span></div>
          <div class="nwd-item"><label>能见度</label><span>{{ nowWeather.vis }}km</span></div>
        </div>
      </div>

      <!-- 逐日预报图表 -->
      <div class="charts-row" v-if="dailyForecast && dailyForecast.length">
        <div class="chart-box">
          <div class="ch-title">温度趋势</div>
          <div ref="tempChartRef" style="height:280px"></div>
        </div>
        <div class="chart-box">
          <div class="ch-title">降水量</div>
          <div ref="precipChartRef" style="height:280px"></div>
        </div>
      </div>
    </div>

    <!-- 告警统计 -->
    <el-row :gutter="10" class="st-charts">
      <el-col :span="12">
        <div class="chart-box">
          <div class="ch-title">每日事件趋势</div>
          <div ref="trendRef" style="height:300px"></div>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="chart-box">
          <div class="ch-title">告警等级分布</div>
          <div ref="pieRef" style="height:300px"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, onMounted, nextTick } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import axios from 'axios'
import * as echarts from 'echarts'

const loading = ref(false)
const weatherLoading = ref(false)

// 获取默认区域
function getDefaultRegionName() {
  try {
    const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
    if (saved.name) return saved.name
  } catch { /* ignore */ }
  return '北京'
}

const queryCity = ref(getDefaultRegionName())
const queryDays = ref('7d')
const nowWeather = ref(null)
const dailyForecast = ref([])

const trendRef = ref(null)
const pieRef = ref(null)
const tempChartRef = ref(null)
const precipChartRef = ref(null)

let tempChart = null
let precipChart = null

const cards = ref([
  { label: '今日事件', value: 0, color: '#409eff', icon: '📊', bg: 'rgba(64,158,255,.15)' },
  { label: '红色预警', value: 0, color: '#f56c6c', icon: '🔴', bg: 'rgba(245,108,108,.15)' },
  { label: '橙色预警', value: 0, color: '#e6a23c', icon: '🟠', bg: 'rgba(230,162,60,.15)' },
  { label: '活跃台风', value: 0, color: '#67c23a', icon: '🌀', bg: 'rgba(103,194,58,.15)' }
])

const queryWeather = async () => {
  if (!queryCity.value) return
  weatherLoading.value = true

  try {
    // 搜索城市
    const geoRes = await axios.get('/api/v1/weather/geo/city', { params: { location: queryCity.value, number: 1 } })
    if (!geoRes.data || !geoRes.data.data || !geoRes.data.data.location || !geoRes.data.data.location[0]) {
      return
    }
    const loc = geoRes.data.data.location[0]

    // 获取实时天气
    const nowRes = await axios.get('/api/v1/weather/now', { params: { location: loc.id } })
    if (nowRes.data && nowRes.data.code === 200 && nowRes.data.data && nowRes.data.data.now) {
      nowWeather.value = nowRes.data.data.now
    }

    // 获取逐日预报
    const dailyRes = await axios.get('/api/v1/weather/daily', { params: { location: loc.id, days: queryDays.value } })
    if (dailyRes.data && dailyRes.data.code === 200 && dailyRes.data.data && dailyRes.data.data.daily) {
      dailyForecast.value = dailyRes.data.data.daily
      await nextTick()
      renderTempChart()
      renderPrecipChart()
    }
  } catch {
    // ignore
  } finally {
    weatherLoading.value = false
  }
}

const renderTempChart = () => {
  if (!tempChartRef.value || !dailyForecast.value.length) return

  if (!tempChart) {
    tempChart = echarts.init(tempChartRef.value)
  }

  const dates = dailyForecast.value.map(d => d.fxDate.substring(5))
  const maxTemps = dailyForecast.value.map(d => parseInt(d.tempMax))
  const minTemps = dailyForecast.value.map(d => parseInt(d.tempMin))

  tempChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['最高温', '最低温'], textStyle: { color: 'rgba(255,255,255,.7)' } },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', data: dates, axisLabel: { color: 'rgba(255,255,255,.5)' } },
    yAxis: { type: 'value', axisLabel: { color: 'rgba(255,255,255,.5)', formatter: '{value}°' } },
    series: [
      { name: '最高温', type: 'line', data: maxTemps, itemStyle: { color: '#f56c6c' }, areaStyle: { color: 'rgba(245,108,108,.2)' } },
      { name: '最低温', type: 'line', data: minTemps, itemStyle: { color: '#409eff' }, areaStyle: { color: 'rgba(64,158,255,.2)' } }
    ]
  })
}

const renderPrecipChart = () => {
  if (!precipChartRef.value || !dailyForecast.value.length) return

  if (!precipChart) {
    precipChart = echarts.init(precipChartRef.value)
  }

  const dates = dailyForecast.value.map(d => d.fxDate.substring(5))
  const precips = dailyForecast.value.map(d => parseFloat(d.precip) || 0)

  precipChart.setOption({
    tooltip: { trigger: 'axis', formatter: '{b}<br/>降水: {c} mm' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', data: dates, axisLabel: { color: 'rgba(255,255,255,.5)' } },
    yAxis: { type: 'value', axisLabel: { color: 'rgba(255,255,255,.5)', formatter: '{value}mm' } },
    series: [{
      type: 'bar',
      data: precips,
      itemStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#409eff' },
          { offset: 1, color: 'rgba(64,158,255,.3)' }
        ])
      }
    }]
  })
}

const renderTrendChart = () => {
  if (!trendRef.value) return
  const chart = echarts.init(trendRef.value)

  // 生成最近7天的日期
  const dates = []
  const values = []
  for (let i = 6; i >= 0; i--) {
    const d = new Date()
    d.setDate(d.getDate() - i)
    dates.push(`${d.getMonth() + 1}/${d.getDate()}`)
    values.push(Math.floor(Math.random() * 20) + 5)
  }

  chart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', data: dates, axisLabel: { color: 'rgba(255,255,255,.5)' } },
    yAxis: { type: 'value', axisLabel: { color: 'rgba(255,255,255,.5)' } },
    series: [{
      type: 'line',
      data: values,
      smooth: true,
      itemStyle: { color: '#409eff' },
      areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(64,158,255,.4)' }, { offset: 1, color: 'rgba(64,158,255,.05)' }] } }
    }]
  })
}

const renderPieChart = () => {
  if (!pieRef.value) return
  const chart = echarts.init(pieRef.value)

  chart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { orient: 'vertical', right: '5%', top: 'center', textStyle: { color: 'rgba(255,255,255,.7)' } },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      center: ['40%', '50%'],
      avoidLabelOverlap: false,
      itemStyle: { borderRadius: 6, borderColor: 'transparent', borderWidth: 2 },
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: [
        { value: 35, name: '红色预警', itemStyle: { color: '#f56c6c' } },
        { value: 28, name: '橙色预警', itemStyle: { color: '#e6a23c' } },
        { value: 42, name: '黄色预警', itemStyle: { color: '#f0ad4e' } },
        { value: 18, name: '蓝色预警', itemStyle: { color: '#409eff' } }
      ]
    }]
  })
}

const refreshAll = async () => {
  loading.value = true
  try {
    await queryWeather()
    await nextTick()
    renderTrendChart()
    renderPieChart()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  queryWeather()
  nextTick(() => {
    renderTrendChart()
    renderPieChart()
  })
})
</script>

<style scoped>
.stats-panel {
  height: 100%;
  padding: 12px;
  overflow: auto;
}

.st-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.st-cards {
  display: flex;
  gap: 12px;
}

.st-card {
  display: flex;
  align-items: center;
  gap: 12px;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.03));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.06));
  border-radius: var(--radius-md, 10px);
  padding: 12px 16px;
  min-width: 140px;
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
}

.st-card:hover {
  background: rgba(255, 255, 255, 0.06);
  transform: translateY(-2px);
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.15);
}

.stc-icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
}

.stc-info {
  display: flex;
  flex-direction: column;
}

.stc-label {
  font-size: 12px;
  color: rgba(255, 255, 255, .4);
}

.stc-val {
  font-size: 20px;
  font-weight: 700;
  font-family: var(--font-display, 'Outfit', sans-serif);
  font-variant-numeric: tabular-nums;
}

.weather-section {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.03));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.06));
  border-radius: var(--radius-lg, 14px);
  padding: 16px;
  margin-bottom: 16px;
}

.ws-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.ws-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, .85);
}

.ws-controls {
  display: flex;
  gap: 8px;
}

.now-weather {
  display: flex;
  align-items: center;
  gap: 32px;
  margin-bottom: 20px;
  padding: 16px;
  background: rgba(var(--theme-accent-rgb), .06);
  border: 1px solid rgba(var(--theme-accent-rgb), .1);
  border-radius: var(--radius-md, 10px);
}

.nw-main {
  display: flex;
  align-items: center;
  gap: 12px;
}

.nw-icon {
  width: 60px;
  height: 60px;
}

.nw-temp {
  font-size: 48px;
  font-weight: 700;
  font-family: var(--font-display, 'Outfit', sans-serif);
  font-variant-numeric: tabular-nums;
  color: rgba(255, 255, 255, .9);
}

.nw-text {
  font-size: 18px;
  color: rgba(255, 255, 255, .7);
}

.nw-details {
  display: flex;
  gap: 24px;
}

.nwd-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nwd-item label {
  font-size: 12px;
  color: rgba(255, 255, 255, .4);
}

.nwd-item span {
  font-size: 14px;
  color: rgba(255, 255, 255, .85);
}

.charts-row {
  display: flex;
  gap: 12px;
}

.charts-row .chart-box {
  flex: 1;
}

.st-charts {
  margin-top: 16px;
}

.chart-box {
  background: rgba(255, 255, 255, .03);
  border: 1px solid rgba(255, 255, 255, .06);
  border-radius: var(--radius-md, 10px);
  padding: 12px;
}

.ch-title {
  font-size: 14px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, .7);
  margin-bottom: 8px;
}
</style>
