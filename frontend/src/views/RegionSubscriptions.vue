<!-- eslint-disable vue/multi-word-component-names -->
<template>
    <div class="rs-panel">
        <!-- 工具栏 -->
        <div class="rs-toolbar">
            <div class="rs-left">
                <span style="color:rgba(255,255,255,.5);font-size:12px">监控区域：{{ regions.length }} 个</span>
                <el-input v-model="searchKeyword" placeholder="搜索城市..." size="small"
                    style="width:180px;margin-left:16px" @keyup.enter="searchCity" clearable>
                    <template #append>
                        <el-button @click="searchCity" :loading="searchLoading">
                            <el-icon>
                                <Search />
                            </el-icon>
                        </el-button>
                    </template>
                </el-input>
            </div>
            <div class="rs-right">
                <el-button size="small" :loading="gpsLoading" @click="getCurrentLocation" title="GPS定位当前位置">
                    <el-icon>
                        <Location />
                    </el-icon>
                </el-button>
                <el-button size="small" @click="showMapPicker = true" title="从地图选择位置">
                    <el-icon>
                        <MapLocation />
                    </el-icon>
                </el-button>
                <el-button type="primary" size="small" @click="showAddRegion">
                    <el-icon>
                        <Plus />
                    </el-icon> 添加区域
                </el-button>
            </div>
        </div>

        <!-- 搜索结果 -->
        <div class="search-results" v-if="searchResults.length">
            <div class="sr-header">
                <span>搜索结果</span>
                <el-button text size="small" @click="searchResults = []">关闭</el-button>
            </div>
            <div class="sr-list">
                <div v-for="r in searchResults" :key="r.id" class="sr-item" @click="selectSearchResult(r)">
                    <span class="sr-name">{{ r.name }}</span>
                    <span class="sr-loc">{{ r.adm1 }} {{ r.adm2 }}</span>
                    <span class="sr-coord">{{ r.lat }}, {{ r.lon }}</span>
                </div>
            </div>
        </div>

        <!-- 统一区域列表（含内联订阅） -->
        <div class="rs-content" @dragover="onContainerDragOver">
            <el-scrollbar ref="scrollContainerRef" height="100%">
                <div class="region-list">
                    <div v-for="(r, index) in regions" :key="r.regionId" class="region-card"
                        :class="{ expanded: expandedRegionId === r.regionId, default: index === 0 }" draggable="true"
                        @dragstart="onDragStart($event, index)" @dragover.prevent @drop="onDrop($event, index)"
                        @dragend="onDragEnd">
                        <!-- 区域头部 -->
                        <div class="rc-header" @click="toggleExpand(r)">
                            <div class="rc-left">
                                <el-icon class="rc-expand-icon" :class="{ open: expandedRegionId === r.regionId }">
                                    <ArrowRight />
                                </el-icon>
                                <el-tag v-if="index === 0" type="success" size="small">默认</el-tag>
                                <span class="rc-name">{{ r.province ? r.province + ' ' : '' }}{{ r.adm2 && r.adm2 !==
                                    r.name ?
                                    r.adm2 + ' ' : '' }}{{ r.name }}</span>
                            </div>
                            <div class="rc-right">
                                <span class="rc-coord">{{ r.centerLng.toFixed(2) }}, {{ r.centerLat.toFixed(2) }}</span>
                                <span class="rc-radius">{{ r.radiusKm }}km</span>
                                <span v-if="r._weather" class="rc-weather-mini">
                                    {{ r._weather.temp }}°C {{ r._weather.text }}
                                </span>
                                <el-tag size="small" type="info">{{ getRegionSubs(r.regionId).length }} 订阅</el-tag>
                                <div class="rc-actions" @click.stop>
                                    <el-button type="primary" link size="small" @click="viewWeather(r)">
                                        <el-icon>
                                            <Cloudy />
                                        </el-icon>
                                    </el-button>
                                    <el-button type="danger" link size="small" @click="delRegion(r.regionId)">
                                        <el-icon>
                                            <Delete />
                                        </el-icon>
                                    </el-button>
                                </div>
                            </div>
                        </div>

                        <!-- 展开的订阅区域 -->
                        <div class="rc-subs-panel" v-if="expandedRegionId === r.regionId">
                            <div class="rc-subs-header">
                                <span class="rc-subs-title">预警订阅</span>
                                <el-button type="primary" size="small" @click="showAddSub(r.regionId)">
                                    <el-icon>
                                        <Plus />
                                    </el-icon> 新增订阅
                                </el-button>
                            </div>

                            <!-- 无订阅提示 -->
                            <div v-if="!getRegionSubs(r.regionId).length" class="no-subs">
                                <span>暂无预警订阅，点击上方按钮添加</span>
                            </div>

                            <!-- 订阅列表 -->
                            <div v-else class="subs-grid">
                                <div v-for="s in getRegionSubs(r.regionId)" :key="s.id" class="sub-card"
                                    :class="{ disabled: !s.enabled }">
                                    <div class="sc-main">
                                        <div class="sc-left">
                                            <span class="sc-icon">{{ getTypeIcon(s.alertType) }}</span>
                                            <div class="sc-info">
                                                <span class="sc-name">{{ s.name }}</span>
                                                <div class="sc-tags">
                                                    <el-tag :type="typeColor(s.alertType)" size="small">
                                                        {{ typeLabel(s.alertType) }}
                                                    </el-tag>
                                                    <el-tag v-if="s.severityThreshold"
                                                        :type="sevColor(s.severityThreshold)" size="small">
                                                        {{ sevLabel(s.severityThreshold) }}
                                                    </el-tag>
                                                    <span v-if="s.magnitudeThreshold" class="sc-threshold">
                                                        M{{ s.magnitudeThreshold }}+
                                                    </span>
                                                    <span v-if="s.windThreshold" class="sc-threshold">
                                                        {{ s.windThreshold }}m/s+
                                                    </span>
                                                </div>
                                            </div>
                                        </div>
                                        <div class="sc-right">
                                            <div class="sc-switches">
                                                <div class="sc-switch-item">
                                                    <span class="sc-switch-label">启用</span>
                                                    <el-switch v-model="s.enabled" size="small"
                                                        @change="toggleSub(s)" />
                                                </div>
                                                <div class="sc-switch-item">
                                                    <span class="sc-switch-label">邮件</span>
                                                    <el-switch v-model="s.emailNotify" size="small"
                                                        active-color="#E6A23C" @change="toggleEmailNotify(s)" />
                                                </div>
                                            </div>
                                            <div class="sc-actions">
                                                <el-button size="small" text @click="editSub(s)">
                                                    <el-icon>
                                                        <Edit />
                                                    </el-icon>
                                                </el-button>
                                                <el-button size="small" text type="danger" @click="deleteSub(s.id)">
                                                    <el-icon>
                                                        <Delete />
                                                    </el-icon>
                                                </el-button>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
                <el-empty v-if="!regions.length" description="暂无监控区域，请点击上方按钮添加" />
            </el-scrollbar>
        </div>

        <!-- 添加区域对话框 -->
        <el-dialog v-model="showRegionDlg" title="添加监控区域" width="480px">
            <el-form :model="regionForm" label-width="80px" size="small">
                <el-form-item label="城市搜索">
                    <el-input v-model="regionForm.keyword" placeholder="输入城市名自动填充坐标" @keyup.enter="searchForForm">
                        <template #append>
                            <el-button @click="searchForForm" :loading="formSearchLoading">搜索</el-button>
                        </template>
                    </el-input>
                </el-form-item>
                <el-form-item label="区域名称">
                    <el-input v-model="regionForm.name" placeholder="如：北京监测区" />
                </el-form-item>
                <el-form-item label="经度">
                    <el-input-number v-model="regionForm.centerLng" :min="-180" :max="180" :step="0.01"
                        style="width:100%" />
                </el-form-item>
                <el-form-item label="纬度">
                    <el-input-number v-model="regionForm.centerLat" :min="-90" :max="90" :step="0.01"
                        style="width:100%" />
                </el-form-item>
                <el-form-item label="半径(km)">
                    <el-input-number v-model="regionForm.radiusKm" :min="1" :max="5000" style="width:100%" />
                </el-form-item>
                <el-form-item label="描述">
                    <el-input v-model="regionForm.description" type="textarea" :rows="2" placeholder="可选" />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="showRegionDlg = false">取消</el-button>
                <el-button type="primary" @click="addRegion" :loading="addingRegion">保存</el-button>
            </template>
        </el-dialog>

        <!-- 添加/编辑订阅对话框 -->
        <el-dialog v-model="showSubDlg" :title="editingSubId ? '编辑订阅' : '新增订阅'" width="520px">
            <el-form :model="subForm" label-position="top" size="small">
                <el-form-item label="订阅名称">
                    <el-input v-model="subForm.name" placeholder="如：北京地震预警" />
                </el-form-item>
                <el-form-item label="监测类型">
                    <el-select v-model="subForm.alertType" style="width:100%" @change="onTypeChange">
                        <el-option-group label="天气预警">
                            <el-option label="官方预警（自动检测）" value="WEATHER_ALERT" />
                        </el-option-group>
                        <el-option-group label="温度监测">
                            <el-option label="高温预警" value="HIGH_TEMP" />
                            <el-option label="低温预警" value="LOW_TEMP" />
                        </el-option-group>
                        <el-option-group label="降水监测">
                            <el-option label="暴雨预警" value="HEAVY_RAIN" />
                            <el-option label="暴雪预警" value="HEAVY_SNOW" />
                        </el-option-group>
                        <el-option-group label="风力监测">
                            <el-option label="大风预警" value="STRONG_WIND" />
                            <el-option label="台风预警" value="TYPHOON" />
                        </el-option-group>
                        <el-option-group label="空气质量">
                            <el-option label="空气污染预警" value="AIR_POLLUTION" />
                        </el-option-group>
                        <el-option-group label="其他">
                            <el-option label="雷电预警" value="LIGHTNING" />
                            <el-option label="大雾预警" value="FOG" />
                            <el-option label="道路结冰预警" value="ICE" />
                        </el-option-group>
                    </el-select>
                </el-form-item>
                <el-form-item v-if="subForm.alertType === 'TYPHOON' || subForm.alertType === 'STRONG_WIND'"
                    label="风速阈值 (m/s)">
                    <el-input-number v-model="subForm.windThreshold" :min="10" :max="100" style="width:100%" />
                </el-form-item>
                <el-form-item label="预警等级">
                    <el-select v-model="subForm.severityThreshold" style="width:100%">
                        <el-option label="红色" value="RED" />
                        <el-option label="橙色" value="ORANGE" />
                        <el-option label="黄色" value="YELLOW" />
                        <el-option label="蓝色" value="BLUE" />
                    </el-select>
                </el-form-item>
                <el-form-item label="邮件通知">
                    <el-switch v-model="subForm.emailNotify" active-text="开启" inactive-text="关闭" />
                    <span style="font-size:12px;color:rgba(255,255,255,.4);margin-left:12px">
                        预警触发时发送邮件到注册邮箱
                    </span>
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="showSubDlg = false">取消</el-button>
                <el-button type="primary" @click="saveSub" :loading="savingSub">保存</el-button>
            </template>
        </el-dialog>

        <!-- 百度地图选择器 -->
        <BaiduMapPicker v-model="showMapPicker" :initialLat="mapPickerLat" :initialLng="mapPickerLng"
            @confirm="onMapPickerConfirm" />
    </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, onMounted, onUnmounted } from 'vue'
import { Plus, Edit, Delete, Search, Cloudy, ArrowRight, Location, MapLocation } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import BaiduMapPicker from '../components/BaiduMapPicker.vue'

// 区域相关
const regions = ref([])
const expandedRegionId = ref(null)
const searchKeyword = ref('')
const searchLoading = ref(false)
const searchResults = ref([])
const showRegionDlg = ref(false)
const addingRegion = ref(false)
const formSearchLoading = ref(false)

const regionForm = ref({
    keyword: '',
    name: '',
    centerLng: 116.46,
    centerLat: 39.92,
    radiusKm: 100,
    description: ''
})

// 地图选择器
const showMapPicker = ref(false)
const gpsLoading = ref(false)
const mapPickerLat = ref(39.92)  // 默认北京
const mapPickerLng = ref(116.46)

// 订阅相关
const subs = ref([])
const showSubDlg = ref(false)
const editingSubId = ref(null)
const savingSub = ref(false)
const subTargetRegionId = ref(null) // 新增订阅时的目标区域

const subForm = ref({
    name: '',
    alertType: 'WARNING',
    magnitudeThreshold: 5.0,
    windThreshold: null,
    severityThreshold: 'ORANGE',
    emailNotify: true
})

// 拖拽相关
let dragIndex = -1
const isDragging = ref(false)
const scrollContainerRef = ref(null)
let autoScrollTimer = null
let lastDragY = 0

// 获取区域订阅列表
const getRegionSubs = (regionId) => {
    return subs.value.filter(s => s.regionId === regionId)
}

// 类型相关
const typeColor = t => ({
    WEATHER_ALERT: 'primary',
    HIGH_TEMP: 'danger', LOW_TEMP: 'info',
    HEAVY_RAIN: 'primary', HEAVY_SNOW: 'info',
    STRONG_WIND: 'warning', TYPHOON: 'warning',
    AIR_POLLUTION: 'danger',
    LIGHTNING: 'warning', FOG: 'info', ICE: 'info'
}[t] || '')
const typeLabel = t => ({
    WEATHER_ALERT: '官方预警',
    HIGH_TEMP: '高温', LOW_TEMP: '低温',
    HEAVY_RAIN: '暴雨', HEAVY_SNOW: '暴雪',
    STRONG_WIND: '大风', TYPHOON: '台风',
    AIR_POLLUTION: '空气污染',
    LIGHTNING: '雷电', FOG: '大雾', ICE: '道路结冰'
}[t] || t)
const getTypeIcon = t => ({
    WEATHER_ALERT: '⚠️',
    HIGH_TEMP: '🌡️', LOW_TEMP: '❄️',
    HEAVY_RAIN: '🌧️', HEAVY_SNOW: '🌨️',
    STRONG_WIND: '💨', TYPHOON: '🌀',
    AIR_POLLUTION: '😷',
    LIGHTNING: '⚡', FOG: '🌫️', ICE: '🧊'
}[t] || '📌')
const sevColor = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: 'warning', BLUE: '' }[s] || 'info')
const sevLabel = s => ({ RED: '红色', ORANGE: '橙色', YELLOW: '黄色', BLUE: '蓝色' }[s] || s || '未知')

// 展开/收起区域
const toggleExpand = (r) => {
    expandedRegionId.value = expandedRegionId.value === r.regionId ? null : r.regionId
}

// 搜索城市
const searchCity = async () => {
    if (!searchKeyword.value.trim()) return
    searchLoading.value = true
    try {
        const r = await request.get('/v1/weather/geo/city', { params: { location: searchKeyword.value, number: 20 } })
        searchResults.value = (r.data && r.data.location) || []
    } catch {
        searchResults.value = []
    } finally {
        searchLoading.value = false
    }
}

// 选择搜索结果
const selectSearchResult = (r) => {
    regionForm.value.name = r.name + '监测区'
    regionForm.value.centerLng = parseFloat(r.lon)
    regionForm.value.centerLat = parseFloat(r.lat)
    // 更新地图选择器的初始位置
    mapPickerLat.value = parseFloat(r.lat)
    mapPickerLng.value = parseFloat(r.lon)
    searchResults.value = []
    showRegionDlg.value = true
}

// 显示添加区域对话框
const showAddRegion = () => {
    regionForm.value = { keyword: '', name: '', centerLng: 116.46, centerLat: 39.92, radiusKm: 100, description: '' }
    showRegionDlg.value = true
}

// GPS定位当前位置
const getCurrentLocation = () => {
    if (!navigator.geolocation) {
        ElMessage.warning('浏览器不支持定位功能')
        return
    }
    gpsLoading.value = true
    navigator.geolocation.getCurrentPosition(
        async (pos) => {
            const lng = parseFloat(pos.coords.longitude.toFixed(6))
            const lat = parseFloat(pos.coords.latitude.toFixed(6))
            regionForm.value.centerLng = lng
            regionForm.value.centerLat = lat
            // 更新地图选择器的初始位置
            mapPickerLat.value = lat
            mapPickerLng.value = lng
            // 逆地理编码获取城市名
            try {
                const r = await request.get('/v1/geo/reverse', { params: { lat, lng } })
                if (r.data && r.data.name) {
                    regionForm.value.name = r.data.name + '监测区'
                } else {
                    regionForm.value.name = '当前位置监测区'
                }
            } catch {
                regionForm.value.name = '当前位置监测区'
            }
            gpsLoading.value = false
            showRegionDlg.value = true
            ElMessage.success('已获取当前位置')
        },
        (err) => {
            gpsLoading.value = false
            ElMessage.error('定位失败: ' + err.message)
        },
        { enableHighAccuracy: true, timeout: 10000 }
    )
}

// 地图选择器确认
const onMapPickerConfirm = (data) => {
    showMapPicker.value = false
    regionForm.value.centerLng = parseFloat(data.lng.toFixed(6))
    regionForm.value.centerLat = parseFloat(data.lat.toFixed(6))
    if (data.address) {
        // 从地址中提取城市名（去掉详细地址）
        const cityName = data.address.replace(/(.+?[市区县]).*/, '$1')
        regionForm.value.name = cityName + '监测区'
    } else {
        regionForm.value.name = '地图选点监测区'
    }
    showRegionDlg.value = true
    ElMessage.success('已从地图选择位置')
}

// 表单内搜索城市
const searchForForm = async () => {
    if (!regionForm.value.keyword.trim()) return
    formSearchLoading.value = true
    try {
        const r = await request.get('/v1/weather/geo/city', { params: { location: regionForm.value.keyword, number: 1 } })
        if (r.data && r.data.location && r.data.location.length) {
            const c = r.data.location[0]
            regionForm.value.name = c.name + '监测区'
            regionForm.value.centerLng = parseFloat(c.lon)
            regionForm.value.centerLat = parseFloat(c.lat)
            regionForm.value.province = c.adm1 || ''
            regionForm.value.adm2 = c.adm2 || ''
        }
    } catch { /* ignore */ } finally {
        formSearchLoading.value = false
    }
}

// 添加区域
const addRegion = async () => {
    if (!regionForm.value.name.trim()) {
        ElMessage.warning('请输入区域名称')
        return
    }
    addingRegion.value = true
    try {
        await request.post('/v1/regions', {
            name: regionForm.value.name,
            province: regionForm.value.province || '',
            adm2: regionForm.value.adm2 || '',
            centerLng: regionForm.value.centerLng,
            centerLat: regionForm.value.centerLat,
            radiusKm: regionForm.value.radiusKm,
            description: regionForm.value.description
        })
        ElMessage.success('添加成功')
        showRegionDlg.value = false
        loadRegions()
    } catch (e) {
        ElMessage.error('添加失败：' + (e.message || '未知错误'))
    } finally {
        addingRegion.value = false
    }
}

// 删除区域
const delRegion = async (id) => {
    try {
        await ElMessageBox.confirm('确定删除该区域？关联的订阅也会被删除。', '提示', { type: 'warning' })
        await request.delete('/v1/regions/' + id)
        ElMessage.success('删除成功')
        if (expandedRegionId.value === id) expandedRegionId.value = null
        loadRegions()
    } catch { /* cancel */ }
}

// 查看天气
const viewWeather = (r) => {
    ElMessage.info('查看 ' + r.name + ' 天气')
}

// ============ 拖拽 ============
const onDragStart = (e, index) => {
    dragIndex = index
    isDragging.value = true
    e.dataTransfer.effectAllowed = 'move'
    startAutoScroll()
}

const onDrop = (e, index) => {
    e.preventDefault()
    if (dragIndex === -1 || dragIndex === index) return
    const item = regions.value.splice(dragIndex, 1)[0]
    regions.value.splice(index, 0, item)
    dragIndex = -1
    saveRegionOrder()
}

const onDragEnd = () => {
    dragIndex = -1
    isDragging.value = false
    stopAutoScroll()
}

const onContainerDragOver = (e) => {
    if (!isDragging.value) return
    e.preventDefault()
    lastDragY = e.clientY
}

const startAutoScroll = () => {
    stopAutoScroll()
    const scroll = () => {
        const container = scrollContainerRef.value
        if (!container || !isDragging.value) return
        const wrap = container.$el?.querySelector('.el-scrollbar__wrap') || container
        if (!wrap) return

        const rect = wrap.getBoundingClientRect()
        const mouseY = lastDragY
        const edgeSize = 60
        const maxSpeed = 12

        if (mouseY < rect.top + edgeSize) {
            const ratio = Math.max(0, (rect.top + edgeSize - mouseY) / edgeSize)
            wrap.scrollTop -= Math.ceil(maxSpeed * ratio)
        } else if (mouseY > rect.bottom - edgeSize) {
            const ratio = Math.max(0, (mouseY - (rect.bottom - edgeSize)) / edgeSize)
            wrap.scrollTop += Math.ceil(maxSpeed * ratio)
        }

        autoScrollTimer = requestAnimationFrame(scroll)
    }
    autoScrollTimer = requestAnimationFrame(scroll)
}

const stopAutoScroll = () => {
    if (autoScrollTimer) {
        cancelAnimationFrame(autoScrollTimer)
        autoScrollTimer = null
    }
}

onUnmounted(() => {
    stopAutoScroll()
})

// 保存区域排序
const saveRegionOrder = async () => {
    try {
        const orderData = regions.value.map((r, i) => ({ regionId: r.regionId, order: i }))
        await request.post('/v1/regions/reorder', orderData)
    } catch { /* ignore */ }
}

// ============ 订阅方法 ============
const showAddSub = (regionId) => {
    editingSubId.value = null
    subTargetRegionId.value = regionId
    const region = regions.value.find(r => r.regionId === regionId)
    subForm.value = {
        name: (region ? region.name : '') + '预警',
        alertType: 'WARNING',
        magnitudeThreshold: 5.0,
        windThreshold: null,
        severityThreshold: 'ORANGE',
        emailNotify: true
    }
    showSubDlg.value = true
}

const editSub = (s) => {
    editingSubId.value = s.id
    subTargetRegionId.value = s.regionId
    subForm.value = {
        name: s.name,
        alertType: s.alertType,
        magnitudeThreshold: s.magnitudeThreshold,
        windThreshold: s.windThreshold,
        severityThreshold: s.severityThreshold,
        emailNotify: s.emailNotify || false
    }
    showSubDlg.value = true
}

const saveSub = async () => {
    if (!subForm.value.name.trim()) {
        ElMessage.warning('请输入订阅名称')
        return
    }
    savingSub.value = true
    try {
        const region = regions.value.find(r => r.regionId === subTargetRegionId.value)
        const data = {
            ...subForm.value,
            regionId: subTargetRegionId.value,
            latitude: region?.centerLat,
            longitude: region?.centerLng,
            radiusKm: region?.radiusKm,
            cityName: region?.name, // 保存城市名称用于匹配
            province: region?.province || '', // 省份
            adm2: region?.adm2 || '' // 上级行政区
        }

        if (editingSubId.value) {
            await request.put('/v1/alert-subscriptions/' + editingSubId.value, data)
        } else {
            await request.post('/v1/alert-subscriptions', data)
        }
        ElMessage.success(editingSubId.value ? '更新成功' : '添加成功')
        showSubDlg.value = false
        loadSubs()
    } catch (e) {
        ElMessage.error('操作失败：' + (e.message || '未知错误'))
    } finally {
        savingSub.value = false
    }
}

const deleteSub = async (id) => {
    try {
        await ElMessageBox.confirm('确定删除该订阅？', '提示', { type: 'warning' })
        await request.delete('/v1/alert-subscriptions/' + id)
        ElMessage.success('删除成功')
        loadSubs()
    } catch { /* cancel */ }
}

const toggleSub = async (s) => {
    try {
        await request.put('/v1/alert-subscriptions/' + s.id, { ...s, enabled: s.enabled })
    } catch {
        s.enabled = !s.enabled
    }
}

const toggleEmailNotify = async (s) => {
    try {
        await request.put('/v1/alert-subscriptions/' + s.id, { ...s, emailNotify: s.emailNotify })
        ElMessage.success(s.emailNotify ? '已开启邮件通知' : '已关闭邮件通知')
    } catch {
        s.emailNotify = !s.emailNotify
    }
}

const onTypeChange = () => {
    subForm.value.magnitudeThreshold = null
    subForm.value.windThreshold = null
}

// ============ 加载数据 ============
const loadRegions = async () => {
    try {
        const res = await request.get('/v1/regions')
        regions.value = res.data || []
        if (regions.value.length > 0) {
            const first = regions.value[0]
            localStorage.setItem('defaultRegion', JSON.stringify({
                regionId: first.regionId,
                name: first.name,
                centerLat: first.centerLat,
                centerLng: first.centerLng
            }))
            // 自动展开第一个区域
            if (!expandedRegionId.value) {
                expandedRegionId.value = first.regionId
            }
        }
        regions.value.forEach(r => loadRegionWeather(r))
    } catch { /* ignore */ }
}

const loadSubs = async () => {
    try {
        const res = await request.get('/v1/alert-subscriptions')
        subs.value = res.data || []
    } catch { /* ignore */ }
}

const loadRegionWeather = async (r) => {
    try {
        const res = await request.get('/v1/weather/now', { params: { location: r.centerLng + ',' + r.centerLat } })
        if (res.data && res.data.now) {
            r._weather = { temp: res.data.now.temp, text: res.data.now.text }
        }
    } catch { /* ignore */ }
}

onMounted(() => {
    loadRegions()
    loadSubs()
})
</script>

<style scoped>
.rs-panel {
    height: 100%;
    display: flex;
    flex-direction: column;
}

.rs-toolbar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 12px 16px;
    background: rgba(255, 255, 255, 0.04);
    border-bottom: 1px solid rgba(255, 255, 255, 0.08);
    flex-shrink: 0;
}

.rs-left {
    display: flex;
    align-items: center;
}

.rs-right {
    display: flex;
    align-items: center;
    gap: 8px;
}

.search-results {
    background: rgba(0, 0, 0, 0.3);
    border-bottom: 1px solid rgba(255, 255, 255, 0.1);
    max-height: 200px;
    overflow-y: auto;
    flex-shrink: 0;
}

.sr-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 16px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.sr-list {
    padding: 8px;
}

.sr-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 12px;
    cursor: pointer;
    border-radius: 4px;
    transition: background 0.2s;
}

.sr-item:hover {
    background: rgba(var(--theme-accent-rgb), 0.15);
}

.sr-name {
    font-weight: 500;
    color: #fff;
}

.sr-loc {
    color: rgba(255, 255, 255, 0.6);
    font-size: 12px;
}

.sr-coord {
    color: rgba(255, 255, 255, 0.4);
    font-size: 11px;
}

/* 主内容区 */
.rs-content {
    flex: 1;
    padding: 16px;
    min-height: 0;
}

.region-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

/* 区域卡片 */
.region-card {
    background: var(--theme-card-bg, rgba(255, 255, 255, 0.05));
    border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.1));
    border-radius: var(--radius-md, 10px);
    overflow: hidden;
    transition: all 0.25s;
}

.region-card:hover {
    background: rgba(255, 255, 255, 0.07);
}

.region-card.expanded {
    border-color: rgba(var(--theme-accent-rgb), 0.35);
    background: rgba(var(--theme-accent-rgb), 0.04);
}

.region-card.default {
    border-color: rgba(103, 194, 58, 0.3);
}

/* 区域头部 */
.rc-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 12px 16px;
    cursor: pointer;
    user-select: none;
}

.rc-left {
    display: flex;
    align-items: center;
    gap: 8px;
}

.rc-expand-icon {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
    transition: transform 0.2s;
}

.rc-expand-icon.open {
    transform: rotate(90deg);
}

.rc-name {
    font-weight: 600;
    font-family: var(--font-display, 'Outfit', sans-serif);
    color: #fff;
    font-size: 14px;
}

.rc-right {
    display: flex;
    align-items: center;
    gap: 12px;
}

.rc-coord {
    font-size: 11px;
    color: rgba(255, 255, 255, 0.35);
    font-family: monospace;
}

.rc-radius {
    font-size: 11px;
    color: rgba(255, 255, 255, 0.35);
}

.rc-weather-mini {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.6);
}

.rc-actions {
    display: flex;
    gap: 2px;
}

/* 展开的订阅面板 */
.rc-subs-panel {
    border-top: 1px solid rgba(255, 255, 255, 0.08);
    padding: 12px 16px;
    background: rgba(0, 0, 0, 0.15);
}

.rc-subs-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
}

.rc-subs-title {
    font-size: 13px;
    color: rgba(255, 255, 255, 0.6);
    font-weight: 500;
}

.no-subs {
    text-align: center;
    padding: 20px;
    color: rgba(255, 255, 255, 0.3);
    font-size: 13px;
}

/* 订阅网格 */
.subs-grid {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.sub-card {
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: var(--radius-sm, 8px);
    padding: 10px 14px;
    transition: all 0.25s;
}

.sub-card:hover {
    background: rgba(255, 255, 255, 0.07);
    transform: translateX(2px);
}

.sub-card.disabled {
    opacity: 0.5;
}

.sc-main {
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.sc-left {
    display: flex;
    align-items: center;
    gap: 10px;
    flex: 1;
    min-width: 0;
}

.sc-icon {
    font-size: 20px;
    flex-shrink: 0;
}

.sc-info {
    display: flex;
    flex-direction: column;
    gap: 4px;
}

.sc-name {
    font-weight: 500;
    color: rgba(255, 255, 255, 0.9);
    font-size: 13px;
}

.sc-tags {
    display: flex;
    align-items: center;
    gap: 6px;
    flex-wrap: wrap;
}

.sc-threshold {
    font-size: 11px;
    color: rgba(255, 255, 255, 0.5);
    background: rgba(255, 255, 255, 0.06);
    padding: 1px 6px;
    border-radius: 4px;
}

.sc-right {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-shrink: 0;
}

.sc-switches {
    display: flex;
    gap: 12px;
}

.sc-switch-item {
    display: flex;
    align-items: center;
    gap: 4px;
}

.sc-switch-label {
    font-size: 11px;
    color: rgba(255, 255, 255, 0.4);
}

.sc-actions {
    display: flex;
    gap: 2px;
}

/* 响应式 */
@media (max-width: 768px) {
    .rc-header {
        flex-direction: column;
        align-items: flex-start;
        gap: 8px;
    }

    .rc-right {
        width: 100%;
        flex-wrap: wrap;
    }

    .sc-main {
        flex-direction: column;
        align-items: flex-start;
        gap: 10px;
    }

    .sc-right {
        width: 100%;
        justify-content: space-between;
    }
}
</style>
