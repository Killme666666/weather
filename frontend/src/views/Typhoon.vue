<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="ty-panel">
    <div class="ty-toolbar">
      <span style="color:rgba(255,255,255,.5);font-size:12px">活跃台风：{{ tyStore.typhoons.length }} 个</span>
      <div>
        <span v-if="tyStore.lastUpdated" style="font-size:11px;color:rgba(255,255,255,.3);margin-right:8px">更新于 {{
          fmtTime(tyStore.lastUpdated) }}</span>
        <el-button size="small" @click="refresh" :loading="tyStore.loading">刷新</el-button>
      </div>
    </div>
    <div class="ty-content">
      <div class="ty-map-box">
        <DualMap ref="dualMapRef" map-id="ty-map" height="100%" :center="[22, 125]" :zoom="5" initial-type="baidu"
          :show-controls="true" @map-ready="onMapReady">
          <template #toolbar-right>
            <span class="legend-item"><span class="line solid r"></span> 实测路径</span>
            <span class="legend-item"><span class="line dash o"></span> 预测路径</span>
            <span class="legend-item"><span class="line dash ai"></span> AI预测</span>
            <span class="legend-item"><span class="dot c"></span> 台风中心</span>
          </template>
        </DualMap>
      </div>
      <div class="ty-info">
        <h5>台风列表</h5>
        <el-scrollbar :height="'calc(100% - 28px)'">
          <el-empty v-if="!tyStore.typhoons.length" description="无活跃台风" />
          <div v-for="t in tyStore.typhoons" :key="t.eventId" class="ty-card" :class="{ active: selId === t.eventId }"
            @click="selectTy(t.eventId)">
            <div class="tch"><span class="tcn">{{ t.location ? t.location.name : t.disasterName }}</span><el-tag
                :type="sevT(t.severity)" size="small">{{ t.severity }}</el-tag></div>
            <div class="tcd">
              <span>风速 {{ t.metrics ? t.metrics.windSpeed : '-' }} m/s</span>
              <span>气压 {{ t.metrics ? t.metrics.magnitude : '-' }} hPa</span>
            </div>
            <div class="tcd2">{{ t.location ? t.location.longitude.toFixed(2) : '' }}, {{ t.location ?
              t.location.latitude.toFixed(2) : '' }}</div>
          </div>
        </el-scrollbar>
      </div>
    </div>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, onMounted, onUnmounted } from 'vue'
import { useTyphoonStore } from '../stores/typhoon'
import DualMap from '../components/DualMap.vue'

const tyStore = useTyphoonStore()
const selId = ref(null)
const dualMapRef = ref(null)
let mapInstance = null
let trackObjs = []

const sevT = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: '', BLUE: 'info' }[s] || 'info')
const fmtTime = t => { if (!t) return ''; try { return t.substring(5, 16).replace('T', ' ') } catch { return t } }

const onMapReady = (map) => {
  mapInstance = map
  drawIcons()
}

const clearTracks = () => { trackObjs.forEach(o => { if (mapInstance) mapInstance.removeOverlay ? mapInstance.removeOverlay(o) : mapInstance.removeLayer(o) }); trackObjs = [] }

const drawIcons = () => {
  if (!dualMapRef.value) return
  dualMapRef.value.clearMarkers()
  tyStore.typhoons.forEach(t => {
    if (!t.location || !t.location.latitude) return
    const w = (t.metrics && t.metrics.windSpeed) || 0
    // 根据风速选择颜色
    let color
    if (w >= 50) color = '#ff4757'
    else if (w >= 33) color = '#ffa502'
    else if (w >= 25) color = '#eccc68'
    else color = '#70a1ff'

    const popup = `<div style="min-width:130px"><b style="font-size:14px">🌀 ${t.location.name || t.disasterName}</b><br><span style="color:${color};font-weight:600;font-size:13px">${w.toFixed(1)} m/s</span><br><span style="color:#aaa;font-size:11px">气压: ${t.metrics && t.metrics.magnitude ? t.metrics.magnitude : '-'} hPa</span></div>`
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

const selectTy = async id => {
  selId.value = id
  clearTracks()
  const tracks = await tyStore.fetchTrack(id, true)
  if (!mapInstance || !tracks || !tracks.length) return
  const obs = tracks.filter(t => !t.isForecast && t.latitude)
  const fc = tracks.filter(t => t.isForecast && t.latitude)
  // 使用 DualMap 的地图实例来绘制路径
  if (mapInstance.addPolyline) {
    // Leaflet 方式
    if (obs.length > 1) { const l = window.L.polyline(obs.map(t => [t.latitude, t.longitude]), { color: '#f56c6c', weight: 3 }); l.addTo(mapInstance); trackObjs.push(l) }
    if (fc.length > 1) { const l = window.L.polyline(fc.map(t => [t.latitude, t.longitude]), { color: '#e6a23c', weight: 2, dashArray: '6,8' }); l.addTo(mapInstance); trackObjs.push(l) }
    // 绘制 AI 预测路径（模拟）
    if (fc.length > 1) {
      const aiPoints = fc.map(t => {
        const offset = (Math.random() - 0.5) * 0.5
        return [t.latitude + offset, t.longitude + offset]
      })
      const aiLine = window.L.polyline(aiPoints, { color: '#7b68ee', weight: 2, dashArray: '4,6', opacity: 0.7 })
      aiLine.addTo(mapInstance)
      trackObjs.push(aiLine)
    }
    const all = [...obs, ...fc].filter(t => t.latitude).map(t => [t.latitude, t.longitude])
    if (all.length > 1) mapInstance.fitBounds(window.L.latLngBounds(all).pad(0.2))
  } else if (window.BMapGL) {
    // 百度地图方式
    const toPoint = t => new window.BMapGL.Point(t.longitude, t.latitude)
    if (obs.length > 1) {
      const polyline = new window.BMapGL.Polyline(obs.map(toPoint), { strokeColor: '#f56c6c', strokeWeight: 3, strokeOpacity: 0.8 })
      mapInstance.addOverlay(polyline)
      trackObjs.push(polyline)
    }
    if (fc.length > 1) {
      const polyline = new window.BMapGL.Polyline(fc.map(toPoint), { strokeColor: '#e6a23c', strokeWeight: 2, strokeOpacity: 0.8, strokeStyle: 'dashed' })
      mapInstance.addOverlay(polyline)
      trackObjs.push(polyline)
      // AI 预测路径（模拟）
      const aiPoints = fc.map(t => {
        const offset = (Math.random() - 0.5) * 0.5
        return new window.BMapGL.Point(t.longitude + offset, t.latitude + offset)
      })
      const aiPolyline = new window.BMapGL.Polyline(aiPoints, { strokeColor: '#7b68ee', strokeWeight: 2, strokeOpacity: 0.7, strokeStyle: 'dashed' })
      mapInstance.addOverlay(aiPolyline)
      trackObjs.push(aiPolyline)
    }
    const all = [...obs, ...fc].filter(t => t.latitude)
    if (all.length > 1) {
      const bounds = all.map(toPoint)
      mapInstance.setViewport(bounds)
    }
  }
}

const refresh = async () => {
  await tyStore.fetchActive()
  drawIcons()
}

onMounted(async () => {
  await tyStore.fetchActive()
  // 地图由 DualMap 组件自动初始化
  const t = setInterval(refresh, 120000)
  onUnmounted(() => clearInterval(t))
})
</script>

<style scoped>
.ty-panel {
  display: flex;
  flex-direction: column;
  height: 100%
}

.ty-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 0 8px;
  flex-shrink: 0
}

.ty-content {
  display: flex;
  gap: 10px;
  flex: 1;
  min-height: 0
}

.ty-map-box {
  flex: 1;
  min-width: 0;
  background: rgba(255, 255, 255, .04);
  border: 1px solid rgba(255, 255, 255, .08);
  border-radius: var(--radius-lg, 12px);
  display: flex;
  flex-direction: column;
  overflow: hidden
}

.ty-legend {
  display: flex;
  gap: 14px;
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
  width: 8px;
  height: 8px;
  border-radius: 50%
}

.legend-item .line {
  width: 16px;
  height: 0
}

.legend-item .line.solid {
  border-top: 2px solid
}

.legend-item .line.dash {
  border-top: 2px dashed
}

.legend-item .line.r {
  border-color: #f56c6c
}

.legend-item .line.o {
  border-color: #e6a23c
}

.legend-item .line.ai {
  border-color: #7b68ee
}

.legend-item .dot.c {
  background: var(--theme-accent, #409eff)
}

.ty-map {
  flex: 1;
  min-height: 300px
}

.ty-info {
  width: 260px;
  background: rgba(255, 255, 255, .04);
  border: 1px solid rgba(255, 255, 255, .08);
  border-radius: var(--radius-lg, 12px);
  padding: 8px
}

.ty-info h5 {
  margin: 0 0 6px;
  font-size: 13px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: rgba(255, 255, 255, .8)
}

.ty-card {
  padding: 8px;
  margin-bottom: 5px;
  border-radius: var(--radius-sm, 6px);
  cursor: pointer;
  border-left: 3px solid transparent;
  background: rgba(255, 255, 255, .03);
  transition: all 0.2s
}

.ty-card:hover {
  background: rgba(255, 255, 255, .06);
  transform: translateX(2px)
}

.ty-card.active {
  border-left-color: var(--theme-accent, #409eff);
  background: rgba(var(--theme-accent-rgb), .08)
}

.tch {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 3px
}

.tcn {
  font-weight: 600;
  font-size: 13px;
  color: rgba(255, 255, 255, .85)
}

.tcd {
  display: flex;
  gap: 12px;
  font-size: 11px;
  color: rgba(255, 255, 255, .5)
}

.tcd2 {
  font-size: 10px;
  color: rgba(255, 255, 255, .35);
  margin-top: 2px
}
</style>
