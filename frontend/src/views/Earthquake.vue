<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="eq-panel">
    <!-- 工具栏 -->
    <div class="eq-toolbar">
      <div class="tb-left">
        <span class="tb-label">震级</span>
        <el-input-number v-model="minMag" :min="0" :max="10" :step="0.5" size="small" style="width:100px"
          @change="refresh" />
        <span class="tb-label">深度(km)</span>
        <el-input-number v-model="minDepth" :min="0" :max="700" :step="10" size="small" style="width:100px"
          @change="refresh" />
        <span class="tb-label">时间</span>
        <el-select v-model="timeRange" size="small" style="width:130px" @change="refresh">
          <el-option label="过去24小时" value="1d" />
          <el-option label="过去3天" value="3d" />
          <el-option label="过去7天" value="7d" />
          <el-option label="过去30天" value="30d" />
        </el-select>
        <span class="tb-label">排序</span>
        <el-select v-model="orderBy" size="small" style="width:110px" @change="refresh">
          <el-option label="时间降序" value="time" />
          <el-option label="时间升序" value="time-asc" />
          <el-option label="震级降序" value="magnitude" />
          <el-option label="震级升序" value="magnitude-asc" />
        </el-select>
      </div>
      <div class="tb-right">
        <span class="tb-count">共 {{ eqStore.events.length }} 条</span>
        <span v-if="eqStore.totalCount > 0" class="tb-count total">总计 {{ eqStore.totalCount }}</span>
        <el-button size="small" @click="refresh" :loading="eqStore.loading">刷新</el-button>
      </div>
    </div>

    <!-- 主体内容 -->
    <div class="eq-content">
      <!-- 地图 -->
      <div class="eq-map-box">
        <DualMap ref="dualMapRef" map-id="eq-map" height="100%" :center="[25, 105]" :zoom="4" initial-type="baidu"
          :show-controls="true" @map-ready="onMapReady">
          <template #toolbar-right>
            <span v-for="l in legends" :key="l.label" class="legend-item">
              <span class="dot" :style="{ background: l.color }"></span>{{ l.label }}
            </span>
          </template>
        </DualMap>
      </div>

      <!-- 事件列表 -->
      <div class="eq-list">
        <el-scrollbar :height="listH">
          <div v-for="e in filteredEvents" :key="e.eventId" class="eq-item" :class="{ active: selId === e.eventId }"
            @click="selectQuake(e)">
            <div class="eqi-h">
              <span class="eqi-mag" :style="{ color: magColor(e.metrics ? e.metrics.magnitude : null) }">
                {{ e.metrics && e.metrics.magnitude ? e.metrics.magnitude.toFixed(1) : '?' }}
              </span>
              <span class="eqi-loc">{{ e.location ? e.location.name : e.disasterName }}</span>
            </div>
            <div class="eqi-sub">
              深度 {{ e.metrics ? e.metrics.depth : '-' }}km | {{ fmtTime(e.occurrenceTime) }}
              <el-tag v-if="e.tsunami === 1" type="danger" size="small" effect="dark">海啸</el-tag>
            </div>
          </div>
        </el-scrollbar>
      </div>

      <!-- 详情面板 -->
      <div class="eq-detail" v-if="selectedEvent">
        <div class="ed-head">
          <h5>{{ selectedEvent.disasterName }} {{ selectedEvent.metrics ? selectedEvent.metrics.magnitude.toFixed(1) :
            '' }}级
          </h5>
          <el-button size="small" text @click="selectedEvent = null">✕</el-button>
        </div>
        <el-scrollbar :height="detailH">
          <div class="ed-section">
            <h6>基本信息</h6>
            <p>位置: {{ selectedEvent.location ? selectedEvent.location.name : '' }}</p>
            <p>经纬度: {{ selectedEvent.location ? selectedEvent.location.longitude.toFixed(4) : '' }}, {{
              selectedEvent.location
                ? selectedEvent.location.latitude.toFixed(4) : '' }}
            </p>
            <p>深度: {{ selectedEvent.metrics ? selectedEvent.metrics.depth : '' }} km</p>
            <p>震级类型: {{ selectedEvent.metrics ? selectedEvent.metrics.magType : '-' }}</p>
            <p>时间: {{ fmtTime(selectedEvent.occurrenceTime) }}</p>
            <p>CDI: {{ selectedEvent.metrics ? selectedEvent.metrics.cdi : '-' }}</p>
            <p>MMI: {{ selectedEvent.metrics ? selectedEvent.metrics.mmi : '-' }}</p>
            <p>SIG: {{ selectedEvent.metrics ? selectedEvent.metrics.sig : '-' }}</p>
            <p v-if="selectedEvent.metrics && selectedEvent.metrics.nst">台站数: {{ selectedEvent.metrics.nst }}</p>
            <p>状态: {{ selectedEvent.status || '-' }}</p>
            <p>海啸风险: {{ selectedEvent.tsunami ? '是' : '否' }}</p>
            <p>警报: {{ selectedEvent.alert || '无' }}</p>
            <p v-if="selectedEvent.detail">
              <a :href="selectedEvent.detail" target="_blank" style="color:var(--theme-accent, #409eff)">USGS详情页</a>
            </p>
          </div>
          <div class="ed-section" v-if="selectedEvent.location && selectedEvent.location.latitude">
            <h6>附近地点 (GeoServe)</h6>
            <el-button size="small" @click="loadGeoserve" :loading="geoLoading">加载</el-button>
            <div v-if="eqStore.geoservePlaces.length" style="margin-top:6px">
              <p v-for="(p, i) in eqStore.geoservePlaces" :key="i" style="font-size:12px;margin:2px 0">
                {{ p.properties ? p.properties.name : p.name }} ({{ p.properties ? p.properties.admin1_name : '' }})
              </p>
            </div>
          </div>
          <div class="ed-section" v-if="selectedEvent.location && selectedEvent.location.latitude">
            <h6>地震危害 (NSHMP)</h6>
            <el-button size="small" @click="loadHazard" :loading="hazardLoading">加载</el-button>
            <div v-if="eqStore.hazardData && eqStore.hazardData.response" style="margin-top:6px;font-size:11px">
              <pre style="color:rgba(255,255,255,.6);white-space:pre-wrap;max-height:200px;overflow:auto">{{
                formatHazard(eqStore.hazardData) }}</pre>
            </div>
          </div>
        </el-scrollbar>
      </div>
    </div>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useEarthquakeStore } from '../stores/earthquake'
import DualMap from '../components/DualMap.vue'

const eqStore = useEarthquakeStore()
const minMag = ref(4.0)
const minDepth = ref(0)
const timeRange = ref('7d')
const orderBy = ref('time')
const selId = ref(null)
const listH = ref('calc(100% - 10px)')
const detailH = ref('calc(100% - 40px)')
const selectedEvent = ref(null)
const geoLoading = ref(false)
const hazardLoading = ref(false)
const dualMapRef = ref(null)

const legends = [
  { label: 'M>=7.0 RED', color: '#f56c6c' },
  { label: 'M 6.0-6.9', color: '#e6a23c' },
  { label: 'M 4.0-5.9', color: '#409eff' },
  { label: 'M<4.0', color: '#909399' }
]

const magColor = m => (m || 0) >= 7 ? '#f56c6c' : (m || 0) >= 6 ? '#e6a23c' : (m || 0) >= 4 ? '#409eff' : '#909399'
const fmtTime = t => { if (!t) return ''; try { return t.substring(5, 16).replace('T', ' ') } catch { return t } }

const filteredEvents = computed(() =>
  eqStore.events.filter(e => (e.metrics?.magnitude || 0) >= minMag.value && (e.metrics?.depth || 0) >= minDepth.value)
)

// eslint-disable-next-line no-unused-vars
let mapInstance = null

const onMapReady = (map) => {
  mapInstance = map
  renderMarkers()
}

const getTimeParams = () => {
  const now = new Date()
  const end = now.toISOString().slice(0, 10)
  const days = { '1d': 1, '3d': 3, '7d': 7, '30d': 30 }
  const start = new Date(now.getTime() - (days[timeRange.value] || 7) * 86400000).toISOString().slice(0, 10)
  return { starttime: start, endtime: end }
}

const renderMarkers = () => {
  if (!dualMapRef.value) return
  dualMapRef.value.clearMarkers()
  filteredEvents.value.forEach(e => {
    if (!e.location || !e.location.latitude) return
    const m = (e.metrics && e.metrics.magnitude) || 4
    const depth = (e.metrics && e.metrics.depth) || '-'
    // 根据震级选择颜色和大小
    const size = Math.max(m * 2.5, 6)
    let color
    if (m >= 7) color = '#ff4757'
    else if (m >= 6) color = '#ffa502'
    else if (m >= 5) color = '#eccc68'
    else color = '#70a1ff'

    const popup = `<div style="min-width:140px"><b style="color:${color};font-size:15px">${m.toFixed(1)}级</b><br><span style="font-size:13px">${e.location.name || '未知位置'}</span><br><span style="color:#aaa;font-size:11px">深度: ${depth}km</span><br><span style="color:#888;font-size:10px">${fmtTime(e.occurrenceTime)}</span></div>`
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

const selectQuake = (e) => {
  selId.value = e.eventId
  selectedEvent.value = e
  eqStore.geoservePlaces = []
  eqStore.hazardData = null
  if (dualMapRef.value && e.location && e.location.latitude) {
    const m = e.metrics?.magnitude || 0
    dualMapRef.value.setView(e.location.latitude, e.location.longitude, 8)
    dualMapRef.value.addHighlightMarker(e.location.latitude, e.location.longitude, {
      color: '#ff6b6b',
      size: Math.max(m * 2, 10),
      popup: `<b>${e.disasterName} ${m.toFixed(1)}级</b><br>${e.location.name || ''}`
    })
  }
}

const loadGeoserve = async () => {
  if (!selectedEvent.value?.location) return
  geoLoading.value = true
  try {
    await eqStore.fetchGeoservePlaces(
      selectedEvent.value.location.latitude,
      selectedEvent.value.location.longitude,
      100, 5
    )
  } finally {
    geoLoading.value = false
  }
}

const loadHazard = async () => {
  if (!selectedEvent.value?.location) return
  hazardLoading.value = true
  try {
    await eqStore.fetchHazard(
      selectedEvent.value.location.longitude,
      selectedEvent.value.location.latitude
    )
  } finally {
    hazardLoading.value = false
  }
}

const formatHazard = (data) => {
  if (!data || !data.response) return '暂无数据'
  return JSON.stringify(data.response, null, 2).substring(0, 500)
}

const refresh = async () => {
  await eqStore.query({
    ...getTimeParams(),
    minmagnitude: minMag.value,
    mindepth: minDepth.value,
    orderby: orderBy.value,
    limit: 500
  })
  renderMarkers()
}

onMounted(async () => {
  await eqStore.fetchRealtime()
  // 地图由 DualMap 组件自动初始化
})

onUnmounted(() => {
  // 清理由 DualMap 组件处理
})
</script>

<style scoped>
.eq-panel {
  display: flex;
  flex-direction: column;
  height: 100%
}

.eq-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 0 8px;
  flex-shrink: 0;
  flex-wrap: wrap;
  gap: 6px
}

.tb-left {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap
}

.tb-right {
  display: flex;
  align-items: center;
  gap: 8px
}

.tb-label {
  font-size: 11px;
  color: rgba(255, 255, 255, .45)
}

.tb-count {
  font-size: 12px;
  color: rgba(255, 255, 255, .35)
}

.tb-count.total {
  margin-right: 4px
}

.eq-content {
  display: flex;
  gap: 10px;
  flex: 1;
  min-height: 0
}

.eq-map-box {
  flex: 1;
  min-width: 0;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-lg, 12px);
  display: flex;
  flex-direction: column;
  overflow: hidden
}

.eq-legend {
  display: flex;
  gap: 12px;
  padding: 5px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, .06);
  flex-shrink: 0;
  font-size: 11px
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 4px;
  color: rgba(255, 255, 255, .5)
}

.legend-item .dot {
  width: 9px;
  height: 9px;
  border-radius: 50%
}

.eq-map {
  flex: 1;
  min-height: 300px
}

.eq-list {
  width: 280px;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-lg, 12px);
  overflow: hidden;
  display: flex;
  flex-direction: column
}

.eq-item {
  padding: 8px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, .04);
  cursor: pointer;
  transition: background 0.2s
}

.eq-item:hover {
  background: rgba(255, 255, 255, .06)
}

.eq-item.active {
  background: rgba(var(--theme-accent-rgb), .1)
}

.eqi-h {
  display: flex;
  align-items: center;
  gap: 8px
}

.eqi-mag {
  font-size: 20px;
  font-weight: 700;
  font-variant-numeric: tabular-nums
}

.eqi-loc {
  font-size: 13px;
  color: rgba(255, 255, 255, .8)
}

.eqi-sub {
  font-size: 11px;
  color: rgba(255, 255, 255, .4);
  margin-top: 3px
}

.eq-detail {
  width: 280px;
  background: rgba(255, 255, 255, .04);
  border: 1px solid rgba(255, 255, 255, .08);
  border-radius: var(--radius-lg, 12px);
  overflow: hidden;
  display: flex;
  flex-direction: column
}

.ed-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, .06)
}

.ed-head h5 {
  margin: 0;
  font-size: 13px
}

.ed-section {
  padding: 8px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, .04)
}

.ed-section h6 {
  margin: 0 0 4px;
  font-size: 12px;
  color: rgba(255, 255, 255, .5)
}

.ed-section p {
  margin: 3px 0;
  font-size: 12px;
  color: rgba(255, 255, 255, .7)
}

/* 响应式 */
@media (max-width: 1200px) {

  .eq-list,
  .eq-detail {
    width: 220px !important
  }
}

@media (max-width: 768px) {
  .eq-content {
    flex-direction: column !important
  }

  .eq-list,
  .eq-detail {
    width: 100% !important;
    max-height: 200px !important
  }

  .eq-map-box {
    min-height: 300px !important
  }
}
</style>
