<!-- eslint-disable vue/multi-word-component-names -->
<template>
    <div class="dual-map-container" :style="{ height: height }">
        <!-- 地图工具栏 -->
        <div class="map-toolbar" v-if="showControls">
            <div class="toolbar-left">
                <el-radio-group v-model="mapType" size="small" @change="onMapSwitch">
                    <el-radio-button value="leaflet">Leaflet</el-radio-button>
                    <el-radio-button value="baidu">百度地图</el-radio-button>
                </el-radio-group>
                <el-divider direction="vertical" />
                <el-select v-model="currentLayer" size="small" style="width:120px" @change="onLayerChange">
                    <el-option v-for="layer in availableLayers" :key="layer.value" :label="layer.label"
                        :value="layer.value" />
                </el-select>
            </div>
            <div class="toolbar-right">
                <slot name="toolbar-right"></slot>
            </div>
        </div>

        <!-- 地图容器 -->
        <div class="map-wrapper">
            <div :id="mapId" class="map-element"></div>
            <div v-if="mapError" class="map-error">
                <el-result icon="warning" title="地图加载失败" sub-title="请检查网络后刷新">
                    <template #extra>
                        <el-button type="primary" size="small" @click="reloadMap">重试</el-button>
                    </template>
                </el-result>
            </div>
        </div>
    </div>
</template>

<script setup>
/* eslint-disable no-undef */
import { ref, computed, onMounted, onUnmounted, nextTick } from 'vue'

const props = defineProps({
    mapId: {
        type: String,
        default: 'dual-map'
    },
    height: {
        type: String,
        default: '500px'
    },
    center: {
        type: Array,
        default: () => [35.86, 104.19]
    },
    zoom: {
        type: Number,
        default: 5
    },
    showControls: {
        type: Boolean,
        default: true
    },
    initialType: {
        type: String,
        default: 'baidu'
    }
})

const emit = defineEmits(['map-ready', 'map-error', 'map-type-change', 'layer-change'])

// 状态
const mapType = ref(props.initialType)
const currentLayer = ref('standard')
const mapError = ref(false)

// 地图实例
let leafletMap = null
let baiduMap = null
let trafficLayer = null

// Leaflet 图层配置
const leafletLayers = [
    { value: 'standard', label: '标准地图', url: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', options: { attribution: '', subdomains: 'abc' } },
    { value: 'satellite', label: '卫星地图', url: 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}', options: { attribution: '' } }
]

// 百度地图图层配置
const baiduLayers = [
    { value: 'standard', label: '标准地图', type: 'BMAP_NORMAL_MAP' },
    { value: 'satellite', label: '卫星地图', type: 'BMAP_SATELLITE_MAP' }
]

// 计算可用图层
const availableLayers = computed(() => {
    return mapType.value === 'leaflet' ? leafletLayers : baiduLayers
})

// 加载百度地图 SDK
const loadBaiduMap = () => {
    return new Promise((resolve, reject) => {
        if (window.BMapGL) {
            resolve(window.BMapGL)
            return
        }

        // 捕获百度地图WebGL Worker加载错误
        const originalOnError = window.onerror
        window.onerror = function(msg, src) {
            if (src && src.includes('baidu.com/res/webgl')) {
                // 忽略百度地图Worker加载错误
                console.warn('百度地图Worker加载警告（不影响使用）:', msg)
                return true
            }
            if (originalOnError) return originalOnError.apply(this, arguments)
            return false
        }

        window.baiduMapCallback = () => {
            // 恢复原始错误处理
            window.onerror = originalOnError
            if (window.BMapGL) {
                resolve(window.BMapGL)
            } else {
                reject(new Error('百度地图加载失败'))
            }
        }
        const script = document.createElement('script')
        script.src = 'https://api.map.baidu.com/api?v=1.0&type=webgl&ak=E4805d16520de693a3fe707cdc962045&callback=baiduMapCallback'
        script.onerror = (e) => {
            window.onerror = originalOnError
            reject(e)
        }
        document.head.appendChild(script)
    })
}

// 初始化 Leaflet 地图
const initLeaflet = () => {
    try {
        if (!window.L) {
            mapError.value = true
            emit('map-error', 'Leaflet 未加载')
            return
        }

        if (leafletMap) {
            leafletMap.remove()
            leafletMap = null
        }

        const el = document.getElementById(props.mapId)
        if (!el || el.offsetParent === null) {
            mapError.value = true
            return
        }

        leafletMap = window.L.map(props.mapId).setView(props.center, props.zoom)
        addLeafletLayer(currentLayer.value)
        mapError.value = false
        emit('map-ready', leafletMap, 'leaflet')
    } catch (e) {
        mapError.value = true
        emit('map-error', e.message)
    }
}

// 添加 Leaflet 图层
const addLeafletLayer = (layerType) => {
    if (!leafletMap) return

    // 移除现有图层
    leafletMap.eachLayer(layer => {
        if (layer instanceof window.L.TileLayer) {
            leafletMap.removeLayer(layer)
        }
    })

    const layerConfig = leafletLayers.find(l => l.value === layerType)
    if (layerConfig) {
        const tileLayer = window.L.tileLayer(layerConfig.url, {
            maxZoom: 18,
            ...layerConfig.options
        })
        
        // 添加加载错误处理
        tileLayer.on('tileerror', function(error, tile) {
            console.warn('图层加载失败:', error)
            // 设置备用灰色背景
            if (tile) {
                tile.style.backgroundColor = '#2d2d2d'
            }
        })
        
        tileLayer.addTo(leafletMap)
    }
}

// 初始化百度地图
const initBaiduMap = async () => {
    try {
        await loadBaiduMap()

        if (baiduMap) {
            baiduMap.destroy()
            baiduMap = null
        }

        const el = document.getElementById(props.mapId)
        if (!el) {
            mapError.value = true
            return
        }

        baiduMap = new window.BMapGL.Map(props.mapId)
        const point = new window.BMapGL.Point(props.center[1], props.center[0])
        baiduMap.centerAndZoom(point, props.zoom)
        baiduMap.enableScrollWheelZoom(true)

        addBaiduLayer(currentLayer.value)
        mapError.value = false
        emit('map-ready', baiduMap, 'baidu')
    } catch (e) {
        mapError.value = true
        emit('map-error', e.message)
    }
}

// 添加百度地图图层
const addBaiduLayer = (layerType) => {
    if (!baiduMap) return

    // 移除现有交通图层
    if (trafficLayer) {
        baiduMap.removeOverlay(trafficLayer)
        trafficLayer = null
    }

    const layerConfig = baiduLayers.find(l => l.value === layerType)
    if (layerConfig) {
        const mapType = window[layerConfig.type]
        if (mapType) {
            baiduMap.setMapType(mapType)
        }
        // 如果是交通图层，添加交通覆盖物
        if (layerConfig.traffic && window.BMapGL && window.BMapGL.TrafficLayer) {
            trafficLayer = new window.BMapGL.TrafficLayer()
            baiduMap.addOverlay(trafficLayer)
        }
    }
}

// 切换地图类型
const onMapSwitch = async (type) => {
    mapType.value = type
    trafficLayer = null
    await nextTick()

    if (type === 'leaflet') {
        if (baiduMap) {
            baiduMap.destroy()
            baiduMap = null
        }
        initLeaflet()
    } else {
        if (leafletMap) {
            leafletMap.remove()
            leafletMap = null
        }
        initBaiduMap()
    }

    emit('map-type-change', type)
}

// 切换图层
const onLayerChange = (layer) => {
    if (mapType.value === 'leaflet') {
        addLeafletLayer(layer)
    } else {
        addBaiduLayer(layer)
    }
    emit('layer-change', layer)
}

// 重新加载地图
const reloadMap = () => {
    mapError.value = false
    nextTick(() => {
        if (mapType.value === 'leaflet') {
            initLeaflet()
        } else {
            initBaiduMap()
        }
    })
}

// 获取当前地图实例
const getMapInstance = () => {
    return mapType.value === 'leaflet' ? leafletMap : baiduMap
}

// 添加标记
const addMarker = (lat, lng, options = {}) => {
    const map = getMapInstance()
    if (!map) return null

    if (mapType.value === 'leaflet') {
        const marker = window.L.marker([lat, lng], options).addTo(map)
        if (options.popup) {
            marker.bindPopup(options.popup)
        }
        return marker
    } else {
        const point = new window.BMapGL.Point(lng, lat)
        const marker = new window.BMapGL.Marker(point)
        map.addOverlay(marker)
        if (options.popup) {
            const infoWindow = new window.BMapGL.InfoWindow(options.popup)
            marker.addEventListener('click', () => {
                map.openInfoWindow(infoWindow, point)
            })
        }
        return marker
    }
}

// 添加圆形标记
const addCircleMarker = (lat, lng, options = {}) => {
    const map = getMapInstance()
    if (!map) return null

    if (mapType.value === 'leaflet') {
        const circle = window.L.circleMarker([lat, lng], {
            radius: options.radius || 8,
            color: options.color || '#409EFF',
            fillColor: options.fillColor || '#409EFF',
            fillOpacity: options.fillOpacity || 0.5,
            weight: options.weight || 2
        }).addTo(map)
        if (options.popup) {
            circle.bindPopup(options.popup)
        }
        return circle
    } else {
        const point = new window.BMapGL.Point(lng, lat)
        const circle = new window.BMapGL.Circle(point, (options.radius || 8) * 1000, {
            strokeColor: options.color || '#409EFF',
            fillColor: options.fillColor || '#409EFF',
            fillOpacity: options.fillOpacity || 0.5,
            strokeWeight: options.weight || 2
        })
        map.addOverlay(circle)
        return circle
    }
}

// 清除所有标记
const clearMarkers = () => {
    const map = getMapInstance()
    if (!map) return

    if (mapType.value === 'leaflet') {
        map.eachLayer(layer => {
            if (layer instanceof window.L.Marker || layer instanceof window.L.CircleMarker) {
                map.removeLayer(layer)
            }
        })
    } else {
        map.clearOverlays()
    }
}

// 设置视图
const setView = (lat, lng, zoom) => {
    const map = getMapInstance()
    if (!map) return

    if (mapType.value === 'leaflet') {
        map.setView([lat, lng], zoom)
    } else {
        const point = new window.BMapGL.Point(lng, lat)
        map.centerAndZoom(point, zoom)
    }
}

// 添加高亮标记（用于点击定位时显示）
let highlightMarker = null
const addHighlightMarker = (lat, lng, options = {}) => {
    // 移除之前的高亮标记
    if (highlightMarker) {
        const map = getMapInstance()
        if (map) {
            if (mapType.value === 'leaflet') {
                map.removeLayer(highlightMarker)
            } else {
                map.removeOverlay(highlightMarker)
            }
        }
        highlightMarker = null
    }

    const map = getMapInstance()
    if (!map) return

    const color = options.color || '#00ff88'
    const size = options.size || 12

    if (mapType.value === 'leaflet') {
        // Leaflet: 创建脉冲动画的圆形标记
        highlightMarker = window.L.circleMarker([lat, lng], {
            radius: size,
            color: color,
            fillColor: color,
            fillOpacity: 0.8,
            weight: 3,
            className: 'highlight-pulse'
        }).addTo(map)
        if (options.popup) {
            highlightMarker.bindPopup(options.popup)
            highlightMarker.openPopup()
        }
    } else {
        // 百度地图: 创建自定义标注
        const point = new window.BMapGL.Point(lng, lat)
        const circle = new window.BMapGL.Circle(point, size * 1000, {
            strokeColor: color,
            fillColor: color,
            fillOpacity: 0.8,
            strokeWeight: 3
        })
        map.addOverlay(circle)
        highlightMarker = circle
        if (options.popup) {
            const infoWindow = new window.BMapGL.InfoWindow(options.popup)
            map.openInfoWindow(infoWindow, point)
        }
    }
}

// 暴露方法给父组件
defineExpose({
    getMapInstance,
    addMarker,
    addCircleMarker,
    clearMarkers,
    setView,
    addHighlightMarker,
    reloadMap,
    mapType
})

// 生命周期
onMounted(() => {
    nextTick(() => {
        if (mapType.value === 'leaflet') {
            initLeaflet()
        } else {
            initBaiduMap()
        }
    })
})

onUnmounted(() => {
    if (leafletMap) {
        leafletMap.remove()
        leafletMap = null
    }
    if (baiduMap) {
        baiduMap.destroy()
        baiduMap = null
    }
})
</script>

<style scoped>
.dual-map-container {
    display: flex;
    flex-direction: column;
    width: 100%;
}

.map-toolbar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 12px;
    background: rgba(255, 255, 255, 0.05);
    border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.toolbar-left {
    display: flex;
    align-items: center;
    gap: 8px;
}

.toolbar-right {
    display: flex;
    align-items: center;
    gap: 8px;
}

.map-wrapper {
    flex: 1;
    position: relative;
    min-height: 0;
}

.map-element {
    width: 100%;
    height: 100%;
}

.map-error {
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    bottom: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    background: rgba(0, 0, 0, 0.7);
    z-index: 1000;
}

/* 隐藏百度地图蓝色横线和Logo */
.map-element :deep(.BMap_blib_bmap) {
    display: none !important;
}
.map-element :deep(.anchorBL) {
    display: none !important;
}
.map-element :deep(.BMap_cpyCtrl) {
    display: none !important;
}
.map-element :deep(.BMap_zlHolder) {
    display: none !important;
}

/* 高亮标记脉冲动画 */
:deep(.highlight-pulse) {
    animation: pulse 1.5s ease-in-out infinite;
}

@keyframes pulse {
    0% { transform: scale(1); opacity: 1; }
    50% { transform: scale(1.3); opacity: 0.7; }
    100% { transform: scale(1); opacity: 1; }
}
</style>
