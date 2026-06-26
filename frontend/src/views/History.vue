<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="hist-panel">
    <el-scrollbar height="100%">
      <div class="hist-sections">
        <!-- 告警记录 -->
        <div class="hist-card">
          <div class="hist-card-header">
            <h4>📋 告警记录</h4>
            <div class="ht-filters">
              <el-date-picker v-model="dateRange" type="daterange" range-separator="~" start-placeholder="开始"
                end-placeholder="结束" size="small" value-format="YYYY-MM-DD" style="width:240px" />
              <el-button type="primary" size="small" @click="loadAlerts" :loading="loading">查询</el-button>
            </div>
          </div>
          <el-table :data="alerts" stripe size="small" max-height="300" style="background:transparent">
            <el-table-column prop="alertType" label="类型" width="120" />
            <el-table-column label="等级" width="70"><template #default="{ row }"><el-tag :type="sevT(row.severity)"
                  size="small">{{ row.severity }}</el-tag></template></el-table-column>
            <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
            <el-table-column prop="message" label="内容" min-width="200" show-overflow-tooltip />
            <el-table-column label="状态" width="80"><template #default="{ row }"><el-tag
                  :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">{{ row.status
                  }}</el-tag></template></el-table-column>
            <el-table-column prop="alertTime" label="时间" width="140" />
            <el-table-column label="操作" width="70"><template #default="{ row }"><el-button v-if="row.status === 'ACTIVE'"
                  type="warning" size="small" @click="ack(row.alertId)">确认</el-button></template></el-table-column>
          </el-table>
          <div class="hist-pagination">
            <el-pagination :current-page="page" :page-size="size" layout="prev,pager,next" small :total="total"
              @current-change="handlePageChange" background />
          </div>
        </div>

        <!-- 天气时光机 -->
        <div class="hist-card">
          <div class="hist-card-header">
            <h4>🌤️ 天气时光机</h4>
            <div class="ht-filters">
              <el-input v-model="weatherCity" placeholder="输入城市名" size="small" style="width:140px" clearable />
              <el-date-picker v-model="weatherDate" type="date" placeholder="选择日期" size="small" value-format="YYYYMMDD"
                :disabled-date="disableFutureDate" style="width:140px" />
              <el-button type="primary" size="small" @click="loadHistoryWeather"
                :loading="weatherLoading">查询</el-button>
            </div>
          </div>
          <div v-loading="weatherLoading" class="hist-content">
            <template v-if="weatherData">
              <div class="hw-summary">
                <div class="hws-item"><label>日期</label><span>{{ weatherData.fxDate }}</span></div>
                <div class="hws-item"><label>天气</label><span>{{ weatherData.textDay }} / {{ weatherData.textNight
                    }}</span></div>
                <div class="hws-item"><label>温度</label><span class="temp">{{ weatherData.tempMax }}° / {{
                    weatherData.tempMin }}°</span></div>
                <div class="hws-item"><label>风向</label><span>{{ weatherData.windDirDay }} {{ weatherData.windScaleDay
                    }}级</span></div>
                <div class="hws-item"><label>湿度</label><span>{{ weatherData.humidity }}%</span></div>
                <div class="hws-item"><label>降水</label><span>{{ weatherData.precip }} mm</span></div>
              </div>
            </template>
            <el-empty v-else-if="!weatherLoading" description="输入城市和日期查询" :image-size="60" />
          </div>
        </div>

        <!-- 空气质量时光机 -->
        <div class="hist-card">
          <div class="hist-card-header">
            <h4>🍃 空气质量时光机</h4>
            <div class="ht-filters">
              <el-input v-model="airCity" placeholder="输入城市名" size="small" style="width:140px" clearable />
              <el-date-picker v-model="airDate" type="date" placeholder="选择日期" size="small" value-format="YYYYMMDD"
                :disabled-date="disableFutureDate" style="width:140px" />
              <el-button type="primary" size="small" @click="loadHistoryAir" :loading="airLoading">查询</el-button>
            </div>
          </div>
          <div v-loading="airLoading" class="hist-content">
            <template v-if="airData">
              <div class="air-summary">
                <div class="air-main">
                  <span class="aqi-value" :style="{ color: aqiColor(airData.aqi) }">{{ airData.aqi || '-' }}</span>
                  <span class="aqi-label">{{ airData.category || '-' }}</span>
                </div>
                <div class="air-details">
                  <div class="air-item" v-for="(val, key) in airData.pollutants" :key="key">
                    <label>{{ key }}</label>
                    <span>{{ val }}</span>
                  </div>
                </div>
              </div>
            </template>
            <el-empty v-else-if="!airLoading" description="输入城市和日期查询" :image-size="60" />
          </div>
        </div>
      </div>
    </el-scrollbar>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, onMounted } from 'vue'
import { useAlertsStore } from '../stores/alerts'
import { ElMessage } from 'element-plus'
import axios from 'axios'

const alertsStore = useAlertsStore()

// 获取默认区域
function getDefaultCity() {
  try {
    const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
    if (saved.name) return saved.name
  } catch { /* ignore */ }
  return '北京'
}

// 告警记录
const alerts = ref([])
const loading = ref(false)
const dateRange = ref([])
const page = ref(1)
const size = ref(20)
const total = ref(0)
const sevT = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: '', BLUE: 'info' }[s] || 'info')

// 天气时光机
const weatherCity = ref(getDefaultCity())
const weatherDate = ref('')
const weatherLoading = ref(false)
const weatherData = ref(null)

// 空气质量时光机
const airCity = ref(getDefaultCity())
const airDate = ref('')
const airLoading = ref(false)
const airData = ref(null)

const disableFutureDate = (date) => {
  return date > new Date()
}

const aqiColor = (aqi) => {
  if (!aqi) return '#909399'
  if (aqi <= 50) return '#67c23a'
  if (aqi <= 100) return '#e6a23c'
  if (aqi <= 150) return '#f56c6c'
  if (aqi <= 200) return '#f56c6c'
  return '#7b0000'
}

const handlePageChange = (p) => {
  page.value = p
  loadAlerts()
}

const loadAlerts = async () => {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (dateRange.value && dateRange.value.length === 2) {
      params.startTime = dateRange.value[0] + 'T00:00:00+08:00'
      params.endTime = dateRange.value[1] + 'T23:59:59+08:00'
    }
    alerts.value = await alertsStore.fetchHistory(params)
    total.value = alerts.value.length
  } finally { loading.value = false }
}

const ack = async id => {
  const r = await alertsStore.acknowledge(id)
  if (r.code === 200) {
    ElMessage.success('已确认')
    const idx = alerts.value.findIndex(h => h.alertId === id)
    if (idx >= 0) alerts.value[idx].status = 'ACKNOWLEDGED'
  }
}

const searchCityLocation = async (cityName) => {
  try {
    const res = await axios.get('/api/v1/weather/geo/city', { params: { location: cityName, number: 1 } })
    if (res.data && res.data.data && res.data.data.location && res.data.data.location[0]) {
      return res.data.data.location[0]
    }
  } catch { /* ignore */ }
  return null
}

const loadHistoryWeather = async () => {
  if (!weatherCity.value) { ElMessage.warning('请输入城市名'); return }
  if (!weatherDate.value) { ElMessage.warning('请选择日期'); return }

  weatherLoading.value = true
  weatherData.value = null

  try {
    const loc = await searchCityLocation(weatherCity.value)
    if (!loc) { ElMessage.warning('未找到城市'); return }

    const res = await axios.get('/api/v1/weather/historical/weather', {
      params: { location: loc.id, date: weatherDate.value }
    })

    if (res.data && res.data.code === 200 && res.data.data) {
      const data = res.data.data
      if (data.weatherDaily && data.weatherDaily.length) {
        weatherData.value = data.weatherDaily[0]
        weatherData.value.fxDate = weatherDate.value
      }
    } else {
      ElMessage.warning('查询失败或无数据')
    }
  } catch {
    ElMessage.error('查询失败')
  } finally {
    weatherLoading.value = false
  }
}

const loadHistoryAir = async () => {
  if (!airCity.value) { ElMessage.warning('请输入城市名'); return }
  if (!airDate.value) { ElMessage.warning('请选择日期'); return }

  airLoading.value = true
  airData.value = null

  try {
    const loc = await searchCityLocation(airCity.value)
    if (!loc) { ElMessage.warning('未找到城市'); return }

    const res = await axios.get('/api/v1/weather/historical/air', {
      params: { location: loc.id, date: airDate.value }
    })

    if (res.data && res.data.code === 200 && res.data.data) {
      airData.value = res.data.data
    } else {
      ElMessage.warning('查询失败或无数据')
    }
  } catch {
    ElMessage.error('查询失败')
  } finally {
    airLoading.value = false
  }
}

// 设置默认日期为昨天
const yesterday = new Date()
yesterday.setDate(yesterday.getDate() - 1)
weatherDate.value = yesterday.toISOString().slice(0, 10).replace(/-/g, '')
airDate.value = yesterday.toISOString().slice(0, 10).replace(/-/g, '')

// 默认加载告警记录
onMounted(loadAlerts)
</script>

<style scoped>
.hist-panel {
  height: 100%;
  padding: 12px;
}

.hist-sections {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.hist-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-lg, 14px);
  padding: 16px;
}

.hist-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  flex-wrap: wrap;
  gap: 8px;
}

.hist-card-header h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, 0.9);
}

.ht-filters {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.hist-pagination {
  display: flex;
  justify-content: center;
  padding-top: 12px;
}

.hist-content {
  min-height: 100px;
}

/* 天气时光机样式 */
.hw-summary {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
}

.hws-item {
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: var(--radius-sm, 8px);
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
  transition: background 0.2s;
}

.hws-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.hws-item label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.4);
}

.hws-item span {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.85);
}

.hws-item .temp {
  font-size: 18px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  color: var(--theme-accent, #409eff);
}

/* 空气质量时光机样式 */
.air-summary {
  display: flex;
  gap: 24px;
  align-items: flex-start;
  flex-wrap: wrap;
}

.air-main {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  min-width: 100px;
}

.aqi-value {
  font-size: 48px;
  font-weight: 700;
}

.aqi-label {
  font-size: 16px;
  color: rgba(255, 255, 255, 0.7);
}

.air-details {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(100px, 1fr));
  gap: 12px;
  flex: 1;
}

.air-item {
  background: rgba(255, 255, 255, 0.03);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: var(--radius-sm, 6px);
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  transition: background 0.2s;
}

.air-item:hover {
  background: rgba(255, 255, 255, 0.06);
}

.air-item label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.4);
}

.air-item span {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.85);
}

:deep(.el-table) {
  --el-table-bg-color: transparent;
  --el-table-tr-bg-color: transparent;
  --el-table-header-bg-color: rgba(255, 255, 255, 0.06);
  --el-table-border-color: rgba(255, 255, 255, 0.06);
  --el-table-text-color: rgba(255, 255, 255, 0.8);
  --el-table-header-text-color: rgba(255, 255, 255, 0.7);
}

:deep(.el-table th.el-table__cell) {
  background: rgba(255, 255, 255, 0.06);
  border-color: rgba(255, 255, 255, 0.08);
}

:deep(.el-table td.el-table__cell) {
  border-color: rgba(255, 255, 255, 0.04);
}

:deep(.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(255, 255, 255, 0.03);
}

:deep(.el-table__body tr:hover > td.el-table__cell) {
  background: rgba(var(--theme-accent-rgb), 0.08) !important;
}
</style>
