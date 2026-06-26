<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="warn-panel">
    <div class="warn-toolbar">
      <div class="warn-filters">
        <el-input v-model="searchCity" placeholder="搜索城市..." size="small" style="width:160px"
          @keyup.enter="searchLocation" clearable />
        <el-select v-model="filterSev" placeholder="等级" clearable size="small" style="width:100px">
          <el-option v-for="s in sevs" :key="s" :label="sevLabel(s)" :value="s" />
        </el-select>
        <span style="font-size:12px;color:rgba(255,255,255,.4)">共 {{ filtered.length }} 条预警</span>
      </div>
      <el-button size="small" @click="refresh" :loading="loading">
        <el-icon>
          <Refresh />
        </el-icon> 刷新
      </el-button>
    </div>

    <div class="warn-content">
      <!-- 左侧预警列表 -->
      <div class="warn-list">
        <el-scrollbar height="100%">
          <div v-for="w in filtered" :key="w.id" class="warn-card"
            :class="['sev-' + (w.severity || 'unknown').toLowerCase(), { active: selectedId === w.id }]"
            @click="selectWarning(w)">
            <div class="wc-header">
              <el-tag :type="sevType(w.severity)" size="small" effect="dark">{{ sevLabel(w.severity) }}</el-tag>
              <span class="wc-type">{{ getWarningType(w) }}</span>
            </div>
            <div class="wc-title">{{ w.title || w.headline }}</div>
            <div class="wc-location" v-if="getWarningArea(w)">
              <el-icon>
                <Location />
              </el-icon>
              {{ getWarningArea(w) }}
            </div>
            <div class="wc-time">{{ fmtTime(w.pubDate || w.sendTime) }}</div>
          </div>
          <el-empty v-if="!loading && !filtered.length" description="暂无生效预警" />
        </el-scrollbar>
      </div>

      <!-- 右侧详情 -->
      <div class="warn-detail" v-if="selectedWarning">
        <div class="wd-header" :class="'sev-' + (selectedWarning.severity || 'unknown').toLowerCase()">
          <el-tag :type="sevType(selectedWarning.severity)" size="small" effect="dark">
            {{ sevLabel(selectedWarning.severity) }}
          </el-tag>
          <h3>{{ selectedWarning.title || selectedWarning.headline }}</h3>
        </div>
        <el-scrollbar height="calc(100% - 60px)">
          <div class="wd-body">
            <div class="wd-info-row">
              <label>发布时间</label>
              <span>{{ fmtTimeFull(selectedWarning.pubDate || selectedWarning.sendTime) }}</span>
            </div>
            <div class="wd-info-row" v-if="getDetailArea(selectedWarning)">
              <label>影响区域</label>
              <span>{{ getDetailArea(selectedWarning) }}</span>
            </div>
            <div class="wd-info-row" v-if="getDetailType(selectedWarning)">
              <label>预警类型</label>
              <span>{{ getDetailType(selectedWarning) }}</span>
            </div>
            <el-divider />
            <div class="wd-section">
              <h4>预警详情</h4>
              <p class="wd-text">{{ selectedWarning.description || selectedWarning.text || '暂无详细信息' }}</p>
            </div>
            <div class="wd-section" v-if="selectedWarning.instruction || selectedWarning.note">
              <h4>防御指南</h4>
              <p class="wd-text">{{ selectedWarning.instruction || selectedWarning.note }}</p>
            </div>
          </div>
        </el-scrollbar>
      </div>
      <div class="warn-detail empty" v-else>
        <el-empty description="选择一条预警查看详情" />
      </div>
    </div>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { Refresh, Location } from '@element-plus/icons-vue'
import axios from 'axios'

// 获取默认区域位置
function getDefaultLat() {
  try {
    const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
    if (saved.centerLat) return saved.centerLat
  } catch { /* ignore */ }
  return 39.92
}
function getDefaultLng() {
  try {
    const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
    if (saved.centerLng) return saved.centerLng
  } catch { /* ignore */ }
  return 116.46
}

const warnings = ref([])
const loading = ref(false)
const searchCity = ref('')
const filterSev = ref('BLUE') // 默认显示蓝色预警
const selectedId = ref(null)
const selectedWarning = ref(null)
let refreshTimer = null

const sevs = ['RED', 'ORANGE', 'YELLOW', 'BLUE']

const sevType = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: 'warning', BLUE: '' }[s] || 'info')
const sevLabel = s => ({ RED: '红色', ORANGE: '橙色', YELLOW: '黄色', BLUE: '蓝色' }[s] || s || '未知')

const getWarningType = (w) => {
  if (w.typeName) return w.typeName
  if (w.eventType && w.eventType.name) return w.eventType.name
  return '预警'
}

const getWarningArea = (w) => {
  if (w.areaName) return w.areaName
  if (w.areas && w.areas.length) return w.areas.map(a => a.name).join(', ')
  return ''
}

const getDetailArea = (w) => {
  if (w.areaName) return w.areaName
  if (w.areas && w.areas.length) return w.areas.map(a => a.name).join('、')
  return ''
}

const getDetailType = (w) => {
  if (w.typeName) return w.typeName
  if (w.eventType && w.eventType.name) return w.eventType.name
  return ''
}

const fmtTime = t => {
  if (!t) return ''
  try {
    return t.substring(5, 16).replace('T', ' ')
  } catch { return t }
}

const fmtTimeFull = t => {
  if (!t) return ''
  try {
    return t.substring(0, 19).replace('T', ' ')
  } catch { return t }
}

const filtered = computed(() => {
  let list = warnings.value
  if (filterSev.value) list = list.filter(w => w.severity === filterSev.value)
  return list
})

const selectWarning = (w) => {
  selectedId.value = w.id
  selectedWarning.value = w
}

const searchLocation = async () => {
  if (!searchCity.value.trim()) return
  loading.value = true
  try {
    const geoRes = await axios.get('/api/v1/weather/geo/city', { params: { location: searchCity.value, number: 1 } })
    if (geoRes.data && geoRes.data.data && geoRes.data.data.location && geoRes.data.data.location[0]) {
      const loc = geoRes.data.data.location[0]
      await loadAlerts(loc.lat, loc.lon)
    }
  } catch { /* ignore */ }
  finally { loading.value = false }
}

const loadAlerts = async (lat, lng) => {
  try {
    const res = await axios.get('/api/v1/weather/alert', { params: { lat, lng } })
    const data = res.data && res.data.data
    warnings.value = (data && data.warning) || []
    if (warnings.value.length) {
      selectWarning(warnings.value[0])
    }
  } catch {
    warnings.value = []
  }
}

const refresh = async () => {
  loading.value = true
  try {
    await loadAlerts(getDefaultLat(), getDefaultLng())
  } catch { /* ignore */ }
  finally { loading.value = false }
}

onMounted(() => {
  refresh()
  refreshTimer = setInterval(refresh, 300000)
})

onUnmounted(() => {
  if (refreshTimer) clearInterval(refreshTimer)
})
</script>

<style scoped>
.warn-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 12px;
}

.warn-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  flex-shrink: 0;
}

.warn-filters {
  display: flex;
  align-items: center;
  gap: 10px;
}

.warn-content {
  display: flex;
  gap: 12px;
  flex: 1;
  overflow: hidden;
}

.warn-list {
  width: 320px;
  flex-shrink: 0;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.03));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  overflow: hidden;
}

.warn-card {
  padding: 12px;
  border-left: 3px solid transparent;
  cursor: pointer;
  transition: all 0.25s;
}

.warn-card:hover {
  background: rgba(255, 255, 255, .06);
  transform: translateX(2px);
}

.warn-card.active {
  background: rgba(var(--theme-accent-rgb), .1);
}

.warn-card.sev-red {
  border-left-color: #f56c6c;
}

.warn-card.sev-orange {
  border-left-color: #e6a23c;
}

.warn-card.sev-yellow {
  border-left-color: #f0ad4e;
}

.warn-card.sev-blue {
  border-left-color: var(--theme-accent, #409eff);
}

.warn-card.sev-unknown {
  border-left-color: #909399;
}

.wc-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.wc-type {
  font-size: 11px;
  color: rgba(255, 255, 255, .5);
}

.wc-title {
  font-size: 13px;
  font-weight: 500;
  color: rgba(255, 255, 255, .85);
  margin-bottom: 6px;
  line-height: 1.4;
}

.wc-location {
  font-size: 11px;
  color: rgba(255, 255, 255, .4);
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 4px;
}

.wc-time {
  font-size: 11px;
  color: rgba(255, 255, 255, .3);
}

.warn-detail {
  flex: 1;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.03));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-md, 10px);
  overflow: hidden;
}

.warn-detail.empty {
  display: flex;
  align-items: center;
  justify-content: center;
}

.wd-header {
  padding: 12px 16px;
  border-bottom: 1px solid rgba(255, 255, 255, .06);
  display: flex;
  align-items: center;
  gap: 10px;
}

.wd-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, .9);
}

.wd-body {
  padding: 16px;
}

.wd-info-row {
  display: flex;
  margin-bottom: 10px;
  font-size: 13px;
}

.wd-info-row label {
  width: 80px;
  color: rgba(255, 255, 255, .4);
  flex-shrink: 0;
}

.wd-info-row span {
  color: rgba(255, 255, 255, .7);
}

.wd-section {
  margin-top: 16px;
}

.wd-section h4 {
  font-size: 14px;
  color: rgba(255, 255, 255, .7);
  margin: 0 0 8px;
}

.wd-text {
  font-size: 13px;
  color: rgba(255, 255, 255, .6);
  line-height: 1.8;
  white-space: pre-wrap;
}
</style>
