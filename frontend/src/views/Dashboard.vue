<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="dash-panel">
    <!-- 顶部统计栏 -->
    <div class="stats-bar">
      <el-row :gutter="12">
        <el-col :span="3">
          <div class="stat-card weather-card">
            <div class="stat-icon">🌡️</div>
            <div class="stat-info">
              <div class="stat-value">{{ currentWeather.temp || '--' }}°C</div>
              <div class="stat-label">当前温度</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card">
            <div class="stat-icon">🌤️</div>
            <div class="stat-info">
              <div class="stat-value">{{ currentWeather.text || '加载中' }}</div>
              <div class="stat-label">天气状况</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card">
            <div class="stat-icon">💨</div>
            <div class="stat-info">
              <div class="stat-value">{{ currentWeather.windSpeed || '--' }}km/h</div>
              <div class="stat-label">{{ currentWeather.windDir || '风向' }}</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card aqi-card" :class="aqiClass">
            <div class="stat-icon">🍃</div>
            <div class="stat-info">
              <div class="stat-value">{{ airQuality.aqi || '--' }}</div>
              <div class="stat-label">空气质量 {{ airQuality.level || '' }}</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card alert-card">
            <div class="stat-icon">⚠️</div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.activeWarningCount || 0 }}</div>
              <div class="stat-label">生效预警</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card eq-card">
            <div class="stat-icon">🔴</div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.redAlertCount || 0 }}</div>
              <div class="stat-label">红色预警</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card">
            <div class="stat-icon">🌊</div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.activeTyphoonCount || 0 }}</div>
              <div class="stat-label">活跃台风</div>
            </div>
          </div>
        </el-col>
        <el-col :span="3">
          <div class="stat-card">
            <div class="stat-icon">📡</div>
            <div class="stat-info">
              <div class="stat-value">{{ stats.todayEarthquakeCount || 0 }}</div>
              <div class="stat-label">今日地震</div>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 主内容区 -->
    <div class="main-panel">
      <!-- 左侧：地图 -->
      <div class="map-panel">
        <DualMap ref="dualMapRef" map-id="dashboard-map" height="100%" :center="mapStore.center" :zoom="mapStore.zoom"
          initial-type="baidu" @map-ready="onMapReady" @map-error="onMapError">
          <template #toolbar-right>
            <el-checkbox v-model="showEq" size="small" @change="renderAllLayers">地震</el-checkbox>
            <el-checkbox v-model="showTy" size="small" @change="renderAllLayers">台风</el-checkbox>
            <el-checkbox v-model="showAlerts" size="small">预警</el-checkbox>
            <el-divider direction="vertical" />
            <span v-for="it in legends" :key="it.label" class="legend-item">
              <span class="dot" :style="{ background: it.color }"></span>{{ it.label }}
            </span>
            <el-tag :type="ws.connected ? 'success' : 'danger'" size="small">{{ ws.connected ? 'WS在线' : 'WS离线'
            }}</el-tag>
          </template>
        </DualMap>
      </div>

      <!-- 右侧面板 -->
      <div class="right-panels">
        <!-- 实时告警 -->
        <div class="alert-panel">
          <div class="panel-header">
            <h4>实时告警</h4>
            <el-tag v-if="alertsStore.alerts.length" size="small" type="danger">{{ alertsStore.alerts.length }}</el-tag>
          </div>
          <el-scrollbar height="180px">
            <div v-for="a in alertsStore.alerts.slice(0, 10)" :key="a.alertId" class="alert-item"
              :class="'sev-' + (a.severity || 'info').toLowerCase()" @click="locateAlert(a)">
              <div class="ai-head">
                <el-tag :type="sevType(a.severity)" size="small">{{ a.severity }}</el-tag>
                <span class="ai-type">{{ a.alertType }}</span>
              </div>
              <div class="ai-title">{{ a.title }}</div>
              <div class="ai-sub">
                <span v-if="a.location && a.location.city">{{ a.location.city }}</span>
                <span class="ai-time">{{ fmtTime(a.alertTime) }}</span>
              </div>
            </div>
            <el-empty v-if="!alertsStore.alerts.length" description="暂无告警" :image-size="60" />
          </el-scrollbar>
        </div>

        <!-- 最近地震 -->
        <div class="eq-panel">
          <div class="panel-header">
            <h4>最近地震</h4>
            <el-tag size="small">{{ eqStore.events.length }}</el-tag>
          </div>
          <el-scrollbar height="300px">
            <div v-for="e in eqStore.events" :key="e.disasterId" class="eq-item" @click="locateEq(e)">
              <div class="eq-mag" :class="magClass(e.metrics ? e.metrics.magnitude : null)">
                {{ e.metrics ? e.metrics.magnitude : '--' }}
              </div>
              <div class="eq-info">
                <div class="eq-title">{{ e.disasterName }}</div>
                <div class="eq-sub">
                  {{ e.location ? e.location.name : '未知位置' }} · 深度{{ e.metrics ? e.metrics.depth : '--' }}km
                </div>
                <div class="eq-time">{{ fmtTime(e.eventTime) }}</div>
              </div>
            </div>
            <el-empty v-if="!eqStore.events.length" description="暂无地震数据" :image-size="60" />
          </el-scrollbar>
        </div>

        <!-- 活跃台风 -->
        <div class="typhoon-panel">
          <div class="panel-header">
            <h4>活跃台风</h4>
            <el-tag size="small" type="success">{{ tyStore.typhoons.length }}</el-tag>
          </div>
          <el-scrollbar height="200px">
            <div v-for="t in tyStore.typhoons" :key="t.disasterId" class="typhoon-item" @click="locateTyphoon(t)">
              <div class="ty-icon">🌀</div>
              <div class="ty-info">
                <div class="ty-name">{{ t.disasterName || '未命名台风' }}</div>
                <div class="ty-detail">
                  风速: {{ t.metrics ? t.metrics.windSpeed : '--' }}m/s · 气压: {{ t.metrics ? t.metrics.magnitude : '--'
                  }}hPa
                </div>
              </div>
              <el-tag :type="typhoonLevel(t.metrics ? t.metrics.windSpeed : null)" size="small">
                {{ typhoonLevelText(t.metrics ? t.metrics.windSpeed : null) }}
              </el-tag>
            </div>
            <el-empty v-if="!tyStore.typhoons.length" description="暂无活跃台风" :image-size="60" />
          </el-scrollbar>
        </div>
      </div>
    </div>

    <!-- 底部：未来天气预报 -->
    <div class="forecast-bar">
      <div class="forecast-header">未来天气预报</div>
      <div class="forecast-scroll">
        <div v-for="(h, i) in hourlyForecast.slice(0, 12)" :key="i" class="forecast-item">
          <div class="fc-time">{{ h.time }}</div>
          <div class="fc-icon">{{ weatherIcon(h.icon) }}</div>
          <div class="fc-temp">{{ h.temp }}°</div>
          <div class="fc-pop" v-if="h.pop > 0">💧{{ h.pop }}%</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useMapStore } from '../stores/map'
import { useAlertsStore } from '../stores/alerts'
import { useEarthquakeStore } from '../stores/earthquake'
import { useTyphoonStore } from '../stores/typhoon'
import { useWebSocketStore } from '../stores/websocket'
import { useRegionStore } from '../stores/region'
import { realtimeWeather, hourlyForecast as getHourlyForecast, realtimeAir } from '../api/qweather'
import axios from 'axios'
import DualMap from '../components/DualMap.vue'

const mapStore = useMapStore()
const alertsStore = useAlertsStore()
const eqStore = useEarthquakeStore()
const tyStore = useTyphoonStore()
const ws = useWebSocketStore()
const regionStore = useRegionStore()

const stats = ref({})
const currentWeather = ref({})
const airQuality = ref({})
const hourlyForecast = ref([])
const showEq = ref(true)
const showTy = ref(true)
const showAlerts = ref(true)
const mapError = ref(false)
const dualMapRef = ref(null)

// 地图准备就绪回调
const onMapReady = (map, type) => {
  mapError.value = false
  // 存储地图实例
  if (type === 'leaflet') {
    mapInstance = map
    bmapInstance = null
  } else {
    bmapInstance = map
    mapInstance = null
  }
  // 渲染图层
  renderAllLayers()
}

// 地图错误回调
const onMapError = (error) => {
  mapError.value = true
  console.error('地图加载失败:', error)
}

// 默认城市（优先使用用户设置的第一个监控区域）
const defaultCityId = ref(getDefaultLocation())

function getDefaultLocation() {
  // 优先从 localStorage 获取（由 RegionSubscriptions 页面设置）
  try {
    const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
    if (saved.centerLng && saved.centerLat) {
      return saved.centerLng + ',' + saved.centerLat
    }
  } catch { /* ignore */ }
  return '116.41,39.92' // 北京 fallback
}

const legends = [
  { label: '强震', color: '#f56c6c' },
  { label: '中震', color: '#e6a23c' },
  { label: '弱震', color: '#409eff' },
  { label: '台风', color: '#67c23a' }
]

const aqiClass = computed(() => {
  const aqi = airQuality.value.aqi
  if (!aqi) return ''
  if (aqi <= 50) return 'aqi-good'
  if (aqi <= 100) return 'aqi-moderate'
  if (aqi <= 150) return 'aqi-unhealthy-sensitive'
  return 'aqi-unhealthy'
})

const sevType = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: '', BLUE: 'info' }[s] || 'info')
const fmtTime = t => {
  if (!t) return ''
  try { return t.substring(5, 16).replace('T', ' ') } catch { return t }
}

const magClass = m => {
  if (!m) return 'mag-low'
  if (m >= 6) return 'mag-high'
  if (m >= 4) return 'mag-medium'
  return 'mag-low'
}

const typhoonLevel = w => {
  if (!w) return 'info'
  if (w >= 47.8) return 'danger'
  if (w >= 32.7) return 'warning'
  if (w >= 24.5) return ''
  return 'success'
}

const typhoonLevelText = w => {
  if (!w) return '热带低压'
  if (w >= 47.8) return '超强台风'
  if (w >= 41.5) return '强台风'
  if (w >= 32.7) return '台风'
  if (w >= 24.5) return '强热带风暴'
  return '热带风暴'
}

const weatherIcon = icon => {
  const icons = {
    '100': '☀️', '101': '🌤️', '102': '⛅', '103': '🌥️', '104': '☁️',
    '150': '🌙', '151': '🌙', '152': '🌙', '153': '🌙',
    '300': '🌦️', '301': '🌧️', '302': '⛈️', '303': '⛈️', '304': '⛈️',
    '305': '🌧️', '306': '🌧️', '307': '🌧️', '308': '🌧️', '309': '🌧️',
    '310': '🌧️', '311': '🌧️', '312': '🌧️', '313': '🌧️', '314': '🌧️',
    '315': '🌧️', '316': '🌧️', '317': '🌧️', '318': '🌧️', '399': '🌧️',
    '400': '🌨️', '401': '🌨️', '402': '❄️', '403': '❄️', '404': '🌨️',
    '405': '🌨️', '406': '🌨️', '407': '🌨️', '408': '❄️', '409': '❄️',
    '410': '❄️', '499': '❄️', '500': '🌁', '501': '🌁', '502': '🌁',
    '503': '🌁', '504': '💨', '507': '💨', '508': '💨', '509': '🌁',
    '510': '🌁', '511': '💨', '512': '💨', '513': '💨', '514': '🌁',
    '515': '🌁', '900': '🔥', '901': '❄️'
  }
  return icons[icon] || '🌤️'
}

// eslint-disable-next-line no-unused-vars
let mapInstance = null
// eslint-disable-next-line no-unused-vars
let bmapInstance = null
let refreshTimer = null

// 加载天气数据
const loadWeatherData = async () => {
  try {
    // 获取实时天气
    const weatherRes = await realtimeWeather(defaultCityId.value)
    const weatherData = weatherRes?.data?.data || weatherRes?.data
    if (weatherData?.now) {
      const now = weatherData.now
      currentWeather.value = {
        temp: now.temp,
        text: now.text,
        windDir: now.windDir,
        windSpeed: now.windSpeed,
        humidity: now.humidity,
        feelsLike: now.feelsLike
      }
    }

    // 获取小时预报
    const hourlyRes = await getHourlyForecast(defaultCityId.value, '24h')
    const hourlyData = hourlyRes?.data?.data || hourlyRes?.data
    if (hourlyData?.hourly) {
      hourlyForecast.value = hourlyData.hourly.map(h => ({
        time: h.fxTime.substring(11, 16),
        temp: h.temp,
        icon: h.icon,
        pop: h.pop
      }))
    }

    // 获取空气质量
    const airRes = await realtimeAir(defaultCityId.value)
    const airData = airRes?.data?.data || airRes?.data
    if (airData?.indexes?.[0]) {
      const idx = airData.indexes[0]
      airQuality.value = {
        aqi: idx.aqi,
        level: idx.category,
        primary: idx.primaryPollutant
      }
    }
  } catch (e) {
    console.warn('加载天气数据失败:', e)
  }
}

// initLeaflet 已由 DualMap 组件处理
// const initLeaflet = () => {
//   try {
//     if (!window.L) { mapError.value = true; return }
//     if (mapInstance) { mapInstance.remove(); mapInstance = null }
//     const el = document.getElementById('dashboard-map')
//     if (!el || el.offsetParent === null) { mapError.value = true; return }
//     mapInstance = window.L.map('dashboard-map').setView(mapStore.center, mapStore.zoom)
//     window.L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 18 }).addTo(mapInstance)
//     eqLayer = window.L.layerGroup().addTo(mapInstance)
//     tyLayer = window.L.layerGroup().addTo(mapInstance)
//     mapError.value = false
//     renderAllLayers()
//   } catch { mapError.value = true }
// }

// onMapSwitch 已由 DualMap 组件处理
// const onMapSwitch = async () => {
//   if (mapStore.type === 'leaflet') {
//     if (bmapInstance) { bmapInstance.destroy(); bmapInstance = null }
//     await nextTick()
//     initLeaflet()
//   } else {
//     if (mapInstance) { mapInstance.remove(); mapInstance = null }
//     await nextTick()
//     try {
//       await mapStore.loadBaiduMap()
//       bmapInstance = new window.BMapGL.Map('dashboard-map')
//       bmapInstance.centerAndZoom(new window.BMapGL.Point(mapStore.center[1], mapStore.center[0]), mapStore.zoom)
//       bmapInstance.enableScrollWheelZoom(true)
//       mapError.value = false
//     } catch { mapError.value = true }
//   }
// }

// eslint-disable-next-line no-unused-vars
const reloadMap = () => {
  mapError.value = false
  if (dualMapRef.value) {
    dualMapRef.value.reloadMap()
  }
}

// 点击定位到告警位置
const locateAlert = (a) => {
  if (!dualMapRef.value) return
  if (a.location && a.location.latitude && a.location.longitude) {
    dualMapRef.value.setView(a.location.latitude, a.location.longitude, 10)
    dualMapRef.value.addHighlightMarker(a.location.latitude, a.location.longitude, {
      color: '#f56c6c',
      size: 15,
      popup: `<b>${a.title}</b><br>${a.alertType}`
    })
  }
}

// 点击定位到地震位置
const locateEq = (e) => {
  if (!dualMapRef.value) return
  if (e.location && e.location.latitude && e.location.longitude) {
    const m = e.metrics?.magnitude || 0
    dualMapRef.value.setView(e.location.latitude, e.location.longitude, 8)
    dualMapRef.value.addHighlightMarker(e.location.latitude, e.location.longitude, {
      color: '#ff9900',
      size: Math.max(m * 2, 10),
      popup: `<b>${e.disasterName} ${m.toFixed(1)}级</b><br>${e.location.name || ''}`
    })
  }
}

// 点击定位到台风位置
const locateTyphoon = (t) => {
  if (!dualMapRef.value) return
  if (t.location && t.location.latitude && t.location.longitude) {
    dualMapRef.value.setView(t.location.latitude, t.location.longitude, 8)
    dualMapRef.value.addHighlightMarker(t.location.latitude, t.location.longitude, {
      color: '#00ff88',
      size: 14,
      popup: `<b>🌀 ${t.disasterName}</b><br>风速: ${t.metrics?.windSpeed || '-'}m/s`
    })
  }
}

const renderAllLayers = () => {
  if (!dualMapRef.value) return
  // 清除所有标记
  dualMapRef.value.clearMarkers()
  // 渲染地震标记
  if (showEq.value) renderQuakes()
  // 渲染台风标记
  if (showTy.value) renderTyphoonIcons()
}

const renderQuakes = () => {
  if (!dualMapRef.value) return
  eqStore.events.forEach(e => {
    if (!e.location?.latitude) return
    const m = e.metrics?.magnitude || 4
    // 根据震级选择颜色和大小
    const size = Math.max(m * 2.5, 6)
    let color
    if (m >= 7) color = '#ff4757'
    else if (m >= 6) color = '#ffa502'
    else if (m >= 5) color = '#eccc68'
    else color = '#70a1ff'

    const popup = `<div style="min-width:120px"><b style="color:${color};font-size:14px">${m.toFixed(1)}级</b><br><span style="font-size:12px">${e.location.name || '未知位置'}</span><br><span style="color:#999;font-size:11px">深度: ${e.metrics?.depth || '-'}km</span></div>`
    dualMapRef.value.addCircleMarker(e.location.latitude, e.location.longitude, {
      radius: size,
      color: color,
      fillColor: color,
      fillOpacity: 0.6,
      weight: 2,
      popup: popup
    })
  })
}

const renderTyphoonIcons = () => {
  if (!dualMapRef.value) return
  tyStore.typhoons.forEach(t => {
    if (!t.location?.latitude) return
    const w = t.metrics?.windSpeed || 0
    // 根据风速选择颜色
    let color
    if (w >= 50) color = '#ff4757'
    else if (w >= 33) color = '#ffa502'
    else if (w >= 25) color = '#eccc68'
    else color = '#70a1ff'

    const popup = `<div style="min-width:120px"><b style="font-size:14px">🌀 ${t.location.name || t.disasterName}</b><br><span style="color:${color};font-weight:600">${w.toFixed(1)} m/s</span><br><span style="color:#999;font-size:11px">气压: ${t.metrics?.magnitude || '-'} hPa</span></div>`
    dualMapRef.value.addCircleMarker(t.location.latitude, t.location.longitude, {
      radius: 10,
      color: color,
      fillColor: '#fff',
      fillOpacity: 0.9,
      weight: 3,
      popup: popup
    })
  })
}

onMounted(async () => {
  // 加载区域数据（设置默认区域）
  regionStore.fetchAll()

  // 加载基础数据
  alertsStore.fetchActive()
  eqStore.fetchRealtime()
  tyStore.fetchActive()

  // 加载天气数据
  loadWeatherData()

  // 获取统计概览
  try {
    const r = await axios.get('/api/v1/statistics/overview')
    if (r.data && r.data.data) stats.value = r.data.data
  } catch { /* ignore */ }

  // 地图由 DualMap 组件自动初始化

  // 定时刷新
  refreshTimer = setInterval(() => {
    alertsStore.fetchActive()
    eqStore.fetchRealtime().then(() => renderAllLayers())
    tyStore.fetchActive().then(() => renderAllLayers())
    loadWeatherData()
  }, 60000)
})

onUnmounted(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.dash-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 10px;
  overflow-y: auto;
}

/* 顶部统计栏 */
.stats-bar {
  flex-shrink: 0;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.05));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
}

.stat-card:hover {
  background: rgba(255, 255, 255, 0.1);
  transform: translateY(-2px);
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.2), inset 0 0 0 1px rgba(var(--theme-accent-rgb), 0.12);
}

.stat-icon {
  font-size: 24px;
}

.stat-value {
  font-size: 18px;
  font-weight: 700;
  font-family: var(--font-display, 'Outfit', sans-serif);
  font-variant-numeric: tabular-nums;
  color: #fff;
}

.stat-label {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 2px;
}

/* AQI 等级颜色 */
.aqi-good .stat-value {
  color: #67c23a;
}

.aqi-moderate .stat-value {
  color: #e6a23c;
}

.aqi-unhealthy-sensitive .stat-value {
  color: #f56c6c;
}

.aqi-unhealthy .stat-value {
  color: #f56c6c;
}

/* 主内容区 */
.main-panel {
  display: flex;
  gap: 10px;
  flex: 1;
  min-height: 500px;
  align-items: stretch;
}

/* 地图面板 */
.map-panel {
  flex: 1;
  min-width: 0;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-lg, 12px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.map-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  flex-shrink: 0;
  gap: 6px;
}

.tl-left {
  display: flex;
  align-items: center;
  gap: 6px;
}

.tl-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
}

.legend-item .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.map-container {
  flex: 1;
  min-height: 300px;
  position: relative;
}

.map-error {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.7);
  z-index: 10;
}

/* 右侧面板 */
.right-panels {
  width: 280px;
  display: flex;
  flex-direction: column;
  gap: 10px;
  flex-shrink: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding-bottom: 10px;
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.panel-header h4 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, 0.9);
}

/* 告警面板 */
.alert-panel {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  padding: 10px;
}

.alert-item {
  padding: 6px 8px;
  margin-bottom: 4px;
  border-radius: var(--radius-sm, 6px);
  cursor: pointer;
  border-left: 3px solid transparent;
  background: rgba(255, 255, 255, 0.03);
  transition: all 0.2s;
}

.alert-item:hover {
  background: rgba(255, 255, 255, 0.06);
  transform: translateX(2px);
}

.alert-item.sev-red {
  border-left-color: #f56c6c;
  background: rgba(245, 108, 108, 0.08);
}

.alert-item.sev-orange {
  border-left-color: #e6a23c;
  background: rgba(230, 162, 60, 0.08);
}

.alert-item.sev-yellow {
  border-left-color: #f0ad4e;
}

.ai-head {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 2px;
}

.ai-type {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
}

.ai-title {
  font-size: 12px;
  font-weight: bold;
  color: rgba(255, 255, 255, 0.85);
  margin-bottom: 2px;
}

.ai-sub {
  display: flex;
  justify-content: space-between;
  font-size: 10px;
  color: rgba(255, 255, 255, 0.4);
}

.ai-time {
  color: rgba(255, 255, 255, 0.3);
}

/* 地震面板 */
.eq-panel {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  padding: 10px;
}

.eq-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 8px;
  margin-bottom: 4px;
  border-radius: var(--radius-sm, 6px);
  background: rgba(255, 255, 255, 0.03);
  cursor: pointer;
  transition: all 0.25s;
}

.eq-item:hover {
  background: rgba(255, 255, 255, 0.08);
  transform: translateX(2px);
}

.eq-mag {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: #fff;
  flex-shrink: 0;
}

.mag-high {
  background: rgba(245, 108, 108, 0.6);
}

.mag-medium {
  background: rgba(230, 162, 60, 0.6);
}

.mag-low {
  background: rgba(var(--theme-accent-rgb), 0.5);
}

.eq-info {
  flex: 1;
  min-width: 0;
}

.eq-title {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.85);
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.eq-sub {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 2px;
}

.eq-time {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.3);
  margin-top: 2px;
}

/* 台风面板 */
.typhoon-panel {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  padding: 10px;
}

.typhoon-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  margin-bottom: 4px;
  border-radius: var(--radius-sm, 6px);
  background: rgba(255, 255, 255, 0.03);
  cursor: pointer;
  transition: all 0.25s;
}

.typhoon-item:hover {
  background: rgba(255, 255, 255, 0.08);
  transform: translateX(2px);
}

.ty-icon {
  font-size: 24px;
}

.ty-info {
  flex: 1;
}

.ty-name {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.85);
  font-weight: 500;
}

.ty-detail {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 2px;
}

/* 底部天气预报 */
.forecast-bar {
  flex-shrink: 0;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  padding: 8px 12px;
  margin-top: 8px;
  max-height: 120px;
  overflow: hidden;
}

.forecast-header {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
  margin-bottom: 6px;
}

.forecast-scroll {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding-bottom: 4px;
}

.forecast-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  min-width: 45px;
  padding: 4px 2px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: 6px;
}

.fc-time {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.5);
}

.fc-icon {
  font-size: 18px;
  line-height: 1;
}

.fc-temp {
  font-size: 13px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: #fff;
}

.fc-pop {
  font-size: 9px;
  color: #67c23a;
}

/* 响应式 */
@media (max-width: 1200px) {
  .main-panel {
    flex-direction: column;
  }

  .right-panels {
    width: 100%;
    flex-direction: row;
    flex-wrap: wrap;
  }

  .alert-panel,
  .eq-panel,
  .typhoon-panel {
    flex: 1;
    min-width: 250px;
  }
}

@media (max-width: 768px) {
  .stats-bar :deep(.el-col) {
    margin-bottom: 6px;
  }

  .right-panels {
    flex-direction: column;
  }
}
</style>
