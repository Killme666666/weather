<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="we-panel">
    <!-- 顶部工具栏 -->
    <div class="we-toolbar">
      <div class="we-left">
        <el-input v-model="cityQuery" placeholder="搜索城市..." size="small" style="width:160px" @keyup.enter="searchCity"
          clearable>
          <template #append>
            <el-button @click="searchCity" :loading="searchLoading">
              <el-icon>
                <Search />
              </el-icon>
            </el-button>
          </template>
        </el-input>
      </div>
      <div class="we-right">
        <el-tag v-if="selectedCity" type="success" size="small">{{ selectedCity }}</el-tag>
        <el-button size="small" @click="refreshAll" :loading="loading">刷新</el-button>
      </div>
    </div>

    <!-- 内容区域 -->
    <div class="we-content" v-loading="loading">
      <el-scrollbar height="100%">
        <div class="we-sections">
          <!-- 实时天气卡片 -->
          <div class="we-card we-weather" v-if="nowData">
            <div class="we-weather-main">
              <div class="we-weather-info">
                <h3 class="we-city">{{ selectedCity || '--' }}</h3>
                <div class="we-temp-row">
                  <span class="we-temp">{{ nowData.temp || '--' }}°</span>
                  <span v-if="nowData.icon" class="we-icon-emoji">{{ weatherIcon(nowData.icon) }}</span>
                </div>
                <p class="we-text">{{ nowData.text || '--' }} | 体感 {{ nowData.feelsLike || '--' }}°</p>
              </div>
              <div class="we-weather-detail">
                <div class="we-detail-item">
                  <span class="we-detail-label">💨 风速</span>
                  <span class="we-detail-value">{{ nowData.windSpeed || '--' }} km/h</span>
                </div>
                <div class="we-detail-item">
                  <span class="we-detail-label">🌬 风向</span>
                  <span class="we-detail-value">{{ nowData.windDir || '--' }}</span>
                </div>
                <div class="we-detail-item">
                  <span class="we-detail-label">💧 湿度</span>
                  <span class="we-detail-value">{{ nowData.humidity || '--' }}%</span>
                </div>
                <div class="we-detail-item">
                  <span class="we-detail-label">🌡 气压</span>
                  <span class="we-detail-value">{{ nowData.pressure || '--' }} hPa</span>
                </div>
                <div class="we-detail-item">
                  <span class="we-detail-label">👁 能见度</span>
                  <span class="we-detail-value">{{ nowData.vis || '--' }} km</span>
                </div>
                <div class="we-detail-item">
                  <span class="we-detail-label">🌧 降水</span>
                  <span class="we-detail-value">{{ nowData.precip || '--' }} mm</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 预警信息 -->
          <div class="we-card we-alerts" v-if="alerts && alerts.length">
            <h4 class="we-card-title">⚠️ 预警信息</h4>
            <div class="we-alert-list">
              <div v-for="a in alerts" :key="a.id" class="we-alert-item"
                :class="'sev-' + (a.severity || 'blue').toLowerCase()">
                <el-tag :type="sevType(a.severity)" size="small">{{ a.severity }}</el-tag>
                <span class="we-alert-title">{{ a.headline || a.title }}</span>
                <p class="we-alert-desc">{{ a.description }}</p>
              </div>
            </div>
          </div>

          <!-- 空气质量 -->
          <div class="we-card we-aqi" v-if="aqiData">
            <h4 class="we-card-title">🍃 空气质量</h4>
            <div class="we-aqi-content">
              <div class="we-aqi-main">
                <span class="we-aqi-value" :style="{ color: aqiColor }">{{ aqiValue }}</span>
                <span class="we-aqi-level">{{ aqiLevel }}</span>
              </div>
              <div class="we-aqi-items">
                <div v-for="p in (aqiData.pollutants || [])" :key="p.code" class="we-aqi-item">
                  <span class="we-aqi-name">{{ p.shortName || p.code }}</span>
                  <span class="we-aqi-num">{{ p.concentration && p.concentration.value ? p.concentration.value : '-'
                  }}</span>
                  <span class="we-aqi-unit">{{ p.concentration && p.concentration.unit ? p.concentration.unit : ''
                  }}</span>
                </div>
              </div>
            </div>
          </div>

          <!-- 逐日预报 -->
          <div class="we-card we-daily" v-if="dailyData && dailyData.length">
            <h4 class="we-card-title">📅 逐日预报 (7天)</h4>
            <div class="we-daily-list">
              <div v-for="d in dailyData" :key="d.fxDate" class="we-daily-item">
                <span class="we-daily-date">{{ formatDate(d.fxDate) }}</span>
                <span v-if="d.iconDay" class="we-daily-icon">{{ weatherIcon(d.iconDay) }}</span>
                <span class="we-daily-text">{{ d.textDay }}</span>
                <span class="we-daily-temp">
                  <b class="temp-max">{{ d.tempMax }}°</b>
                  <span class="temp-sep">/</span>
                  <span class="temp-min">{{ d.tempMin }}°</span>
                </span>
                <span class="we-daily-wind">{{ d.windDirDay }} {{ d.windScaleDay }}级</span>
                <span class="we-daily-precip">💧{{ d.humidity }}%</span>
              </div>
            </div>
          </div>

          <!-- 逐时预报 -->
          <div class="we-card we-hourly" v-if="hourlyData && hourlyData.length">
            <h4 class="we-card-title">⏰ 逐时预报 (24小时)</h4>
            <div class="we-hourly-scroll">
              <div v-for="h in hourlyData.slice(0, 24)" :key="h.fxTime" class="we-hourly-item">
                <span class="we-hourly-time">{{ formatHour(h.fxTime) }}</span>
                <span v-if="h.icon" class="we-hourly-icon">{{ weatherIcon(h.icon) }}</span>
                <span class="we-hourly-temp">{{ h.temp }}°</span>
                <span class="we-hourly-text">{{ h.text }}</span>
              </div>
            </div>
          </div>

          <!-- 生活指数 -->
          <div class="we-card we-indices" v-if="indicesData && indicesData.length">
            <h4 class="we-card-title">🌤 生活指数</h4>
            <div class="we-indices-grid">
              <div v-for="idx in indicesData" :key="idx.type" class="we-index-item">
                <span class="we-index-name">{{ idx.name }}</span>
                <el-tag :type="indexTagType(idx.category)" size="small">{{ idx.category }}</el-tag>
                <p class="we-index-text">{{ idx.text }}</p>
              </div>
            </div>
          </div>

          <!-- 天文信息 -->
          <div class="we-card we-astro" v-if="sunData || moonData">
            <h4 class="we-card-title">🌙 天文信息</h4>
            <div class="we-astro-grid">
              <div class="we-astro-item" v-if="sunData">
                <h5>☀️ 日出日落</h5>
                <div class="we-astro-row">
                  <span>日出: {{ sunData.sunrise || '--' }}</span>
                  <span>日落: {{ sunData.sunset || '--' }}</span>
                </div>
              </div>
              <div class="we-astro-item" v-if="moonData">
                <h5>🌙 月出月落</h5>
                <div class="we-astro-row">
                  <span>月出: {{ moonData.moonrise || '--' }}</span>
                  <span>月落: {{ moonData.moonset || '--' }}</span>
                </div>
                <p v-if="moonData.moonPhase && moonData.moonPhase.length > 0" class="we-moon-phase">
                  月相: {{ moonData.moonPhase[0].name }} (亮度 {{ moonData.moonPhase[0].illumination }}%)
                </p>
              </div>
            </div>
          </div>

          <!-- 历史数据 -->
          <div class="we-card we-history">
            <h4 class="we-card-title">📊 历史数据</h4>
            <div class="we-history-ctl">
              <el-date-picker v-model="historyDate" type="date" value-format="YYYYMMDD" placeholder="选择日期" size="small"
                :disabled-date="disableFutureDate" style="width:150px" />
              <el-button size="small" @click="loadHistory" :loading="historyLoading">查询</el-button>
            </div>
            <div v-if="historyData" class="we-history-result">
              <div v-if="historyData.weatherDaily && historyData.weatherDaily.length" class="we-history-summary">
                <span>最高 {{ historyData.weatherDaily[0].tempMax }}°</span>
                <span>最低 {{ historyData.weatherDaily[0].tempMin }}°</span>
                <span>{{ historyData.weatherDaily[0].textDay }}</span>
              </div>
            </div>
          </div>

          <!-- 空状态 -->
          <el-empty v-if="!loading && !nowData" description="请选择地区查看天气" />
        </div>
      </el-scrollbar>
    </div>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import axios from 'axios'
import { useRegionStore } from '../stores/region'

const regionStore = useRegionStore()

// 状态
const loading = ref(false)
const searchLoading = ref(false)
const cityQuery = ref('')
const selectedCity = ref('')
const selectedLocId = ref('')
const selectedLat = ref(0)
const selectedLng = ref(0)
const historyDate = ref('')
const historyLoading = ref(false)

// 数据
const nowData = ref(null)
const dailyData = ref(null)
const hourlyData = ref(null)
const aqiData = ref(null)
const alerts = ref(null)
const indicesData = ref(null)
const sunData = ref(null)
const moonData = ref(null)
const historyData = ref(null)

// 计算属性
const aqiValue = computed(() => {
  return aqiData.value?.indexes?.[0]?.aqi || '-'
})

const aqiLevel = computed(() => {
  return aqiData.value?.indexes?.[0]?.category || '-'
})

const aqiColor = computed(() => {
  const v = aqiData.value?.indexes?.[0]?.aqi || 0
  if (v <= 50) return '#67c23a'
  if (v <= 100) return '#e6a23c'
  if (v <= 150) return '#f56c6c'
  return '#ff4757'
})

// 工具函数
const sevType = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: 'warning', BLUE: 'info' }[s] || 'info')
const disableFutureDate = d => d.getTime() > Date.now()

// 天气图标映射（使用emoji）
const weatherIcon = (icon) => {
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

const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${d.getMonth() + 1}/${d.getDate()} ${weekdays[d.getDay()]}`
}

const formatHour = (timeStr) => {
  if (!timeStr) return ''
  try {
    return timeStr.substring(11, 16)
  } catch {
    return timeStr
  }
}

const indexTagType = (cat) => {
  if (!cat) return ''
  if (cat.includes('优')) return 'success'
  if (cat.includes('良')) return ''
  if (cat.includes('中') || cat.includes('较差')) return 'warning'
  return 'danger'
}

// 搜索城市
const searchCity = async () => {
  if (!cityQuery.value.trim()) return
  searchLoading.value = true
  try {
    const r = await axios.get('/api/v1/weather/geo/city', { params: { location: cityQuery.value } })
    const locs = r.data.data?.location
    if (locs?.length) {
      const c = locs[0]
      selectedCity.value = c.name
      selectedLocId.value = c.id
      selectedLat.value = parseFloat(c.lat)
      selectedLng.value = parseFloat(c.lon)
      refreshAll()
    } else {
      ElMessage.info('未找到匹配城市')
    }
  } catch {
    ElMessage.error('搜索失败')
  } finally {
    searchLoading.value = false
  }
}

// 加载所有数据
const refreshAll = async () => {
  if (!selectedLocId.value && !selectedLat.value) return
  loading.value = true

  const id = selectedLocId.value
  const lat = selectedLat.value
  const lng = selectedLng.value

  try {
    await Promise.all([
      loadNow(id),
      loadDaily(id),
      loadHourly(id),
      loadAqi(lat, lng),
      loadAlerts(lat, lng),
      loadIndices(id),
      loadAstro(id)
    ])
  } catch (e) {
    console.error('加载数据失败:', e)
  } finally {
    loading.value = false
  }
}

// 各接口加载
const loadNow = async (id) => {
  if (!id) return
  try {
    const r = await axios.get('/api/v1/weather/now', { params: { location: id } })
    nowData.value = r.data.data?.now || null
  } catch { /* ignore */ }
}

const loadDaily = async (id) => {
  if (!id) return
  try {
    const r = await axios.get('/api/v1/weather/daily', { params: { location: id, days: '7d' } })
    dailyData.value = r.data.data?.daily || []
  } catch { /* ignore */ }
}

const loadHourly = async (id) => {
  if (!id) return
  try {
    const r = await axios.get('/api/v1/weather/hourly', { params: { location: id, hours: '24h' } })
    hourlyData.value = r.data.data?.hourly || []
  } catch { /* ignore */ }
}

const loadAqi = async (lat, lng) => {
  if (!lat || !lng) return
  try {
    const r = await axios.get('/api/v1/weather/aqi/current', { params: { lat, lng } })
    aqiData.value = r.data.data || null
  } catch { /* ignore */ }
}

const loadAlerts = async (lat, lng) => {
  if (!lat || !lng) return
  try {
    const r = await axios.get('/api/v1/weather/alert', { params: { lat, lng } })
    alerts.value = r.data.data?.alerts || []
  } catch { /* ignore */ }
}

const loadIndices = async (id) => {
  if (!id) return
  try {
    const r = await axios.get('/api/v1/weather/indices', { params: { location: id, days: '1d', type: '1,2,3,5,8,9,14,16' } })
    indicesData.value = r.data.data?.daily || []
  } catch { /* ignore */ }
}

const loadAstro = async (id) => {
  if (!id) return
  const date = new Date().toISOString().slice(0, 10).replace(/-/g, '')
  try {
    const [sr, mr] = await Promise.all([
      axios.get('/api/v1/weather/astronomy/sun', { params: { location: id, date } }),
      axios.get('/api/v1/weather/astronomy/moon', { params: { location: id, date } })
    ])
    sunData.value = sr.data.data || null
    moonData.value = mr.data.data || null
  } catch { /* ignore */ }
}

const loadHistory = async () => {
  if (!selectedLocId.value) {
    ElMessage.warning('请先选择城市')
    return
  }
  historyLoading.value = true
  try {
    const r = await axios.get('/api/v1/weather/historical/weather', {
      params: { location: selectedLocId.value, date: historyDate.value }
    })
    historyData.value = r.data.data || null
  } catch {
    ElMessage.error('获取历史数据失败')
  } finally {
    historyLoading.value = false
  }
}

// 初始化：加载默认区域
onMounted(async () => {
  // 确保区域数据已加载
  if (!regionStore.regions.length) {
    await regionStore.fetchAll()
  }

  // 使用第一个区域
  const defaultRegion = regionStore.regions[0]
  if (defaultRegion) {
    cityQuery.value = defaultRegion.name
    selectedCity.value = defaultRegion.name
    selectedLat.value = defaultRegion.centerLat
    selectedLng.value = defaultRegion.centerLng
    searchCity()
  }
})
</script>

<style scoped>
.we-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.we-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  background: rgba(255, 255, 255, 0.04);
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  flex-shrink: 0;
}

.we-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.we-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.we-content {
  flex: 1;
  min-height: 0;
}

.we-sections {
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* 卡片通用样式 */
.we-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-lg, 14px);
  padding: 16px;
  transition: background 0.3s;
}

.we-card:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-card-title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, 0.85);
}

/* 实时天气 */
.we-weather-main {
  display: flex;
  gap: 32px;
  align-items: flex-start;
  flex-wrap: wrap;
}

.we-weather-info {
  min-width: 200px;
}

.we-city {
  margin: 0 0 8px;
  font-size: 18px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, 0.9);
}

.we-temp-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.we-temp {
  font-size: 56px;
  font-weight: 200;
  font-family: var(--font-display, 'Outfit', sans-serif);
  font-variant-numeric: tabular-nums;
  line-height: 1;
  color: #fff;
}

.we-icon-emoji {
  font-size: 56px;
  line-height: 1;
}

.we-text {
  margin: 8px 0 0;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.6);
}

.we-weather-detail {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  flex: 1;
  min-width: 300px;
}

.we-detail-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-sm, 8px);
  transition: background 0.2s;
}

.we-detail-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-detail-label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.45);
}

.we-detail-value {
  font-size: 14px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.85);
}

/* 预警 */
.we-alert-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.we-alert-item {
  padding: 10px 12px;
  border-radius: 8px;
  border-left: 3px solid transparent;
  background: rgba(255, 255, 255, 0.03);
}

.we-alert-item.sev-red {
  border-left-color: #ff4757;
  background: rgba(255, 71, 87, 0.08);
}

.we-alert-item.sev-orange {
  border-left-color: #ffa502;
  background: rgba(255, 165, 2, 0.08);
}

.we-alert-item.sev-yellow {
  border-left-color: #eccc68;
  background: rgba(236, 204, 104, 0.08);
}

.we-alert-title {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.85);
  margin-left: 8px;
}

.we-alert-desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
}

/* 空气质量 */
.we-aqi-content {
  display: flex;
  gap: 24px;
  align-items: flex-start;
  flex-wrap: wrap;
}

.we-aqi-main {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 100px;
}

.we-aqi-value {
  font-size: 48px;
  font-weight: 200;
  line-height: 1;
}

.we-aqi-level {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.6);
  margin-top: 4px;
}

.we-aqi-items {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(100px, 1fr));
  gap: 8px;
  flex: 1;
}

.we-aqi-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 8px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: 6px;
}

.we-aqi-name {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.45);
}

.we-aqi-num {
  font-size: 16px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.85);
}

.we-aqi-unit {
  font-size: 10px;
  color: rgba(255, 255, 255, 0.35);
}

/* 逐日预报 */
.we-daily-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.we-daily-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-sm, 8px);
  font-size: 13px;
  transition: background 0.2s;
}

.we-daily-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-daily-date {
  min-width: 80px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.7);
}

.we-daily-icon {
  font-size: 24px;
  line-height: 1;
  min-width: 30px;
  text-align: center;
}

.we-daily-text {
  color: rgba(255, 255, 255, 0.5);
  min-width: 50px;
}

.we-daily-temp {
  min-width: 70px;
}

.temp-max {
  color: #ff6b6b;
  font-weight: 600;
}

.temp-sep {
  color: rgba(255, 255, 255, 0.3);
  margin: 0 2px;
}

.temp-min {
  color: #70a1ff;
}

.we-daily-wind {
  color: rgba(255, 255, 255, 0.5);
  font-size: 12px;
}

.we-daily-precip {
  color: rgba(255, 255, 255, 0.5);
  font-size: 12px;
}

/* 逐时预报 */
.we-hourly-scroll {
  display: flex;
  overflow-x: auto;
  gap: 12px;
  padding-bottom: 8px;
}

.we-hourly-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 65px;
  padding: 10px 8px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-sm, 8px);
  transition: background 0.2s;
}

.we-hourly-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-hourly-time {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
}

.we-hourly-icon {
  font-size: 24px;
  line-height: 1;
}

.we-hourly-temp {
  font-size: 14px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--theme-accent, #409eff);
}

.we-hourly-text {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.5);
}

/* 生活指数 */
.we-indices-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 10px;
}

.we-index-item {
  padding: 12px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-sm, 8px);
  display: flex;
  flex-direction: column;
  gap: 6px;
  transition: background 0.2s;
}

.we-index-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-index-name {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.8);
}

.we-index-text {
  margin: 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 天文信息 */
.we-astro-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
  gap: 12px;
}

.we-astro-item {
  padding: 12px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-sm, 8px);
  transition: background 0.2s;
}

.we-astro-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.we-astro-item h5 {
  margin: 0 0 8px;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.7);
}

.we-astro-row {
  display: flex;
  gap: 16px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.6);
}

.we-moon-phase {
  margin: 8px 0 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.4);
}

/* 历史数据 */
.we-history-ctl {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.we-history-result {
  padding: 8px 0;
}

.we-history-summary {
  display: flex;
  gap: 16px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.7);
}

/* 响应式 */
@media (max-width: 768px) {
  .we-weather-main {
    flex-direction: column;
  }

  .we-weather-detail {
    min-width: auto;
  }

  .we-aqi-content {
    flex-direction: column;
  }
}
</style>
