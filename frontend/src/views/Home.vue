<template>
    <div class="home-container">
        <el-container class="main-layout">
            <!-- 侧边导航栏 -->
            <el-aside :width="isCollapse ? '0px' : '240px'" class="glass-aside" :class="{ 'collapsed': isCollapse }">
                <div class="collapse-btn" @click="isCollapse = true">
                    <el-icon>
                        <ArrowLeft />
                    </el-icon>
                </div>
                <div class="logo-section">
                    <img src="/天气图标/太阳可爱晴天.gif" alt="Logo" class="nav-logo" />
                    <span class="system-title">气象监测</span>
                </div>

                <el-menu :default-active="activeMenu" class="glass-menu" @select="handleSelect"
                    background-color="transparent" text-color="#fff" active-text-color="#409EFF">
                    <el-menu-item index="wx-platform">
                        <el-icon>
                            <HomeFilled />
                        </el-icon>
                        <span>气象平台</span>
                    </el-menu-item>
                    <el-menu-item index="earth-3d">
                        <el-icon>
                            <View />
                        </el-icon>
                        <span>3D 地球</span>
                    </el-menu-item>
                    <el-menu-item index="global-weather">
                        <el-icon>
                            <Location />
                        </el-icon>
                        <span>全球气象</span>
                    </el-menu-item>
                    <el-menu-item index="dashboard">
                        <el-icon>
                            <Odometer />
                        </el-icon>
                        <span>监测总览</span>
                    </el-menu-item>
                    <el-menu-item index="weather-explore">
                        <el-icon>
                            <Sunny />
                        </el-icon>
                        <span>天气探索</span>
                    </el-menu-item>
                    <el-menu-item index="earthquake">
                        <el-icon>
                            <Aim />
                        </el-icon>
                        <span>地震监测</span>
                    </el-menu-item>
                    <el-menu-item index="typhoon">
                        <el-icon>
                            <WindPower />
                        </el-icon>
                        <span>台风追踪</span>
                    </el-menu-item>
                    <el-menu-item index="warnings">
                        <el-icon>
                            <Bell />
                        </el-icon>
                        <span>气象预警</span>
                    </el-menu-item>
                    <el-menu-item index="ai-predict">
                        <el-icon>
                            <Cpu />
                        </el-icon>
                        <span>AI预测</span>
                    </el-menu-item>
                    <el-menu-item index="statistics">
                        <el-icon>
                            <TrendCharts />
                        </el-icon>
                        <span>统计分析</span>
                    </el-menu-item>
                    <el-menu-item index="extended-weather">
                        <el-icon>
                            <DataLine />
                        </el-icon>
                        <span>扩展气象</span>
                    </el-menu-item>
                    <el-menu-item index="history">
                        <el-icon>
                            <Clock />
                        </el-icon>
                        <span>历史告警</span>
                    </el-menu-item>
                    <el-menu-item index="regions-subs">
                        <el-icon>
                            <MapLocation />
                        </el-icon>
                        <span>区域订阅</span>
                    </el-menu-item>
                    <!-- 管理员专属菜单 -->
                    <el-menu-item v-if="userStore.isAdmin" index="account-manage">
                        <el-icon>
                            <UserFilled />
                        </el-icon>
                        <span>账号管理</span>
                    </el-menu-item>
                    <el-menu-item v-if="userStore.isAdmin" index="ops-monitor">
                        <el-icon>
                            <Monitor />
                        </el-icon>
                        <span>运维监控</span>
                    </el-menu-item>
                    <el-menu-item v-if="userStore.isAdmin" index="alert-test">
                        <el-icon>
                            <Warning />
                        </el-icon>
                        <span>预警测试</span>
                    </el-menu-item>
                    <el-menu-item index="user-settings">
                        <el-icon>
                            <Setting />
                        </el-icon>
                        <span>用户设置</span>
                    </el-menu-item>
                </el-menu>

                <div class="user-info-section" @click="activeMenu = 'user-settings'" style="cursor:pointer">
                    <div class="user-avatar">
                        <img v-if="avatarUrl" :src="avatarUrl" class="avatar-img" />
                        <el-icon v-else>
                            <User />
                        </el-icon>
                    </div>
                    <span class="username">{{ userStore.profile && userStore.profile.username ?
                        userStore.profile.username : '用户' }}</span>
                    <el-button link @click.stop="handleLogout" class="logout-btn">
                        <el-icon>
                            <SwitchButton />
                        </el-icon>
                    </el-button>
                </div>
            </el-aside>

            <!-- 主内容区 -->
            <el-main class="main-content">
                <div class="expand-btn" v-if="isCollapse" @click="isCollapse = false">
                    <el-icon>
                        <ArrowRight />
                    </el-icon>
                </div>
                <div class="content-switcher">
                    <!-- 气象平台首页 -->
                    <div v-show="activeMenu === 'wx-platform'" class="platform-dashboard">
                        <!-- 顶部状态栏 -->
                        <div class="dashboard-header">
                            <div class="header-left">
                                <h2>气象监测平台</h2>
                                <p class="update-time">
                                    <span class="location-tag">📍 {{ currentLocation.name }}</span>
                                    <span class="time-divider">|</span>
                                    数据更新: {{ currentTime }}
                                </p>
                            </div>
                            <div class="header-right">
                                <span class="status-dot"></span>
                                <span>系统运行正常</span>
                            </div>
                        </div>

                        <!-- 关键指标卡片 -->
                        <div class="metrics-grid">
                            <div class="metric-card" v-for="metric in metrics" :key="metric.label">
                                <div class="metric-icon">{{ metric.icon }}</div>
                                <div class="metric-info">
                                    <span class="metric-value">{{ metric.value }}</span>
                                    <span class="metric-label">{{ metric.label }}</span>
                                </div>
                                <div class="metric-status" :class="metric.statusClass">
                                    {{ metric.status }}
                                </div>
                            </div>
                        </div>

                        <!-- 中部内容区 -->
                        <div class="dashboard-content">
                            <!-- 最新预警 -->
                            <div class="dashboard-card">
                                <div class="card-title">
                                    <span>⚠️ 最新预警</span>
                                    <span class="card-badge">{{ alerts.length }}条</span>
                                </div>
                                <div class="alert-list">
                                    <div class="alert-item" v-for="alert in alerts" :key="alert.id"
                                        :class="alert.level">
                                        <span class="alert-icon">{{ alert.icon }}</span>
                                        <div class="alert-info">
                                            <span class="alert-title">{{ alert.title }}</span>
                                            <span class="alert-time">{{ alert.time }}</span>
                                        </div>
                                    </div>
                                    <div v-if="alerts.length === 0" class="empty-state">
                                        <span>暂无预警信息</span>
                                    </div>
                                </div>
                            </div>

                            <!-- 最近地震 -->
                            <div class="dashboard-card">
                                <div class="card-title">
                                    <span>🌋 最近地震</span>
                                    <span class="card-badge">{{ earthquakes.length }}条</span>
                                </div>
                                <div class="earthquake-list">
                                    <div class="earthquake-item" v-for="eq in earthquakes" :key="eq.id">
                                        <div class="eq-magnitude" :class="eq.level">{{ eq.magnitude }}</div>
                                        <div class="eq-info">
                                            <span class="eq-location">{{ eq.location }}</span>
                                            <span class="eq-time">{{ eq.time }}</span>
                                        </div>
                                        <span class="eq-depth">{{ eq.depth }}km</span>
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- 下部内容区 -->
                        <div class="dashboard-bottom">
                            <!-- 台风信息 -->
                            <div class="dashboard-card">
                                <div class="card-title">
                                    <span>🌀 台风动态</span>
                                </div>
                                <div v-if="typhoon.active" class="typhoon-active">
                                    <div class="typhoon-name">{{ typhoon.name }}</div>
                                    <div class="typhoon-info-grid">
                                        <div class="typhoon-stat">
                                            <span class="stat-label">强度</span>
                                            <span class="stat-value">{{ typhoon.level }}</span>
                                        </div>
                                        <div class="typhoon-stat">
                                            <span class="stat-label">风速</span>
                                            <span class="stat-value">{{ typhoon.windSpeed }}</span>
                                        </div>
                                        <div class="typhoon-stat">
                                            <span class="stat-label">方向</span>
                                            <span class="stat-value">{{ typhoon.direction }}</span>
                                        </div>
                                    </div>
                                </div>
                                <div v-else class="empty-state">
                                    <span>当前无活跃台风</span>
                                </div>
                            </div>

                            <!-- 空气质量 -->
                            <div class="dashboard-card">
                                <div class="card-title">
                                    <span>🌬️ 空气质量</span>
                                </div>
                                <div class="aqi-display">
                                    <div class="aqi-value" :style="{ color: airQuality.color }">
                                        {{ airQuality.aqi }}
                                    </div>
                                    <div class="aqi-info">
                                        <span class="aqi-level">{{ airQuality.level }}</span>
                                        <span class="aqi-pm25">PM2.5: {{ airQuality.pm25 }} μg/m³</span>
                                    </div>
                                </div>
                            </div>

                            <!-- 数据源状态 -->
                            <div class="dashboard-card">
                                <div class="card-title">
                                    <span>📊 数据源状态</span>
                                </div>
                                <div class="source-list">
                                    <div class="source-item" v-for="source in dataSources" :key="source.name">
                                        <span class="source-dot" :class="source.status"></span>
                                        <span class="source-name">{{ source.name }}</span>
                                        <span class="source-time">{{ source.lastUpdate }}</span>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- 3D 地球 -->
                    <div v-show="activeMenu === 'earth-3d'" class="content-card glass-card no-padding">
                        <div class="card-header mini-header">
                            <h3>3D 交互地球</h3>
                            <p>高精度 3D 地球模型，可视化全球风场与天气系统</p>
                        </div>
                        <div class="map-wrapper full-height">
                            <div class="earth-3d-container">
                                <iframe v-if="earthEnabled" :src="earthSrc" class="earth-3d-iframe"
                                    scrolling="no"></iframe>
                            </div>
                        </div>
                    </div>

                    <!-- 全球气象 -->
                    <div v-show="activeMenu === 'global-weather'" class="content-card glass-card no-padding">
                        <div class="card-header mini-header">
                            <h3>全球气象动态</h3>
                            <p>实时查看全球气温、风向及气压分布</p>
                        </div>
                        <div class="map-wrapper full-height">
                            <div class="ventusky-container full-height-container">
                                <div class="ventusky-inner full-height-inner">
                                    <iframe v-if="globalWeatherEnabled"
                                        src="https://embed.ventusky.com/?p=22;-69;1&l=temperature-2m"
                                        class="ventusky-iframe" scrolling="no" sandbox="allow-scripts allow-same-origin"
                                        loading="eager"></iframe>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- 监测总览 -->
                    <div v-show="activeMenu === 'dashboard'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>监测总览</h3>
                            <p>实时灾害监控大屏，地震/台风/预警一站式查看</p>
                        </div>
                        <DashboardView v-if="activeMenu === 'dashboard'" />
                    </div>

                    <!-- 天气探索 -->
                    <div v-show="activeMenu === 'weather-explore'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>天气探索</h3>
                            <p>和风天气：实时天气 / 天气预报 / 空气质量 / 预警 / 天文 / 历史数据</p>
                        </div>
                        <WeatherExploreView v-if="activeMenu === 'weather-explore'" />
                    </div>

                    <!-- 地震监测 -->
                    <div v-show="activeMenu === 'earthquake'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>地震监测</h3>
                            <p>全球地震实时分布，支持震级筛选与地图联动</p>
                        </div>
                        <EarthquakeView ref="earthquakeView" />
                    </div>

                    <!-- 台风追踪 -->
                    <div v-show="activeMenu === 'typhoon'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>台风追踪</h3>
                            <p>活跃台风路径追踪，实测与预测路径对比</p>
                        </div>
                        <TyphoonView v-if="activeMenu === 'typhoon'" />
                    </div>

                    <!-- 气象预警 -->
                    <div v-show="activeMenu === 'warnings'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>气象预警</h3>
                            <p>和风天气官方预警数据，支持多灾种筛选</p>
                        </div>
                        <WarningsView v-if="activeMenu === 'warnings'" />
                    </div>

                    <!-- 历史告警 -->
                    <div v-show="activeMenu === 'history'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>历史告警</h3>
                            <p>历史告警记录查询与确认</p>
                        </div>
                        <HistoryView v-if="activeMenu === 'history'" />
                    </div>

                    <!-- 统计分析 -->
                    <div v-show="activeMenu === 'statistics'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>统计分析</h3>
                            <p>灾害数据趋势图表与等级分布</p>
                        </div>
                        <StatisticsView v-if="activeMenu === 'statistics'" />
                    </div>

                    <!-- 区域订阅 -->
                    <div v-show="activeMenu === 'regions-subs'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>区域订阅</h3>
                            <p>监控区域配置与预警订阅管理</p>
                        </div>
                        <RegionSubscriptionsView v-if="activeMenu === 'regions-subs'" />
                    </div>

                    <!-- 账号管理（管理员可见） -->
                    <div v-if="userStore.isAdmin && activeMenu === 'account-manage'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>账号管理</h3>
                            <p>管理员与用户账户管理</p>
                        </div>
                        <AccountManageView />
                    </div>

                    <!-- 运维监控（管理员可见） -->
                    <div v-if="userStore.isAdmin && activeMenu === 'ops-monitor'"
                        class="content-card glass-card ops-monitor-card">
                        <OpsMonitorView />
                    </div>

                    <!-- 预警测试（管理员可见） -->
                    <div v-if="userStore.isAdmin && activeMenu === 'alert-test'" class="content-card glass-card">
                        <AlertTestView />
                    </div>

                    <!-- AI预测 (OpenCastKit) -->
                    <div v-show="activeMenu === 'ai-predict'" class="content-card glass-card full-height-card">
                        <AIEarthPredict />
                    </div>

                    <!-- 扩展气象 (整合: 空气质量/海洋/高空风场/土壤/辐射/对流/洪水/集合) -->
                    <div v-show="activeMenu === 'extended-weather'" class="content-card glass-card full-height-card">
                        <ExtendedWeatherView />
                    </div>

                    <!-- 用户设置 -->
                    <div v-show="activeMenu === 'user-settings'" class="content-card glass-card">
                        <div class="card-header mini-header">
                            <h3>用户设置</h3>
                            <p>头像、昵称、邮箱、密码管理</p>
                        </div>
                        <UserSettingsView v-if="activeMenu === 'user-settings'" />
                    </div>
                </div>
            </el-main>
        </el-container>
    </div>
</template>

<script>
export default {
    name: 'HomeView'
};
</script>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessageBox, ElMessage } from 'element-plus';
import {
    HomeFilled,
    Location,
    View,
    User,
    UserFilled,
    SwitchButton,
    ArrowLeft,
    ArrowRight,
    Odometer,
    Aim,
    WindPower,
    Bell,
    Clock,
    TrendCharts,
    MapLocation,
    Setting,
    Sunny,
    Monitor,
    Warning,
    Cpu,
    DataLine
} from '@element-plus/icons-vue';
import { useUserStore } from '../stores/user'
import { useRegionStore } from '../stores/region'
import DashboardView from './Dashboard.vue'
import WeatherExploreView from './WeatherExplore.vue'
import EarthquakeView from './Earthquake.vue'
import TyphoonView from './Typhoon.vue'
import WarningsView from './Warnings.vue'
import HistoryView from './History.vue'
import StatisticsView from './Statistics.vue'
import RegionSubscriptionsView from './RegionSubscriptions.vue'
import AccountManageView from './AccountManage.vue'
import UserSettingsView from './UserSettings.vue'
import OpsMonitorView from './OpsMonitor.vue'
import AlertTestView from './AlertTest.vue'
import ExtendedWeatherView from './ExtendedWeatherView.vue'
import AIEarthPredict from '../components/AIEarthPredict.vue'

const router = useRouter();
const userStore = useUserStore()
const regionStore = useRegionStore()
const activeMenu = ref('wx-platform');
const isCollapse = ref(false);
const earthEnabled = ref(false);
const globalWeatherEnabled = ref(false);

// 计算3D地球iframe的src，普通用户不显示更新数据按钮
const earthSrc = computed(() => {
    const role = userStore.profile?.role || 'CLIENT'
    return role === 'CLIENT' ? '/earth/index.html?role=client' : '/earth/index.html?role=admin'
})

// 头像URL计算，使用store中的时间戳避免缓存
const avatarUrl = computed(() => {
    const avatar = userStore.profile?.avatar
    if (!avatar) return ''
    const timestamp = userStore.avatarTimestamp
    if (avatar.startsWith('http')) return avatar + '?t=' + timestamp
    return avatar.startsWith('/') ? avatar + '?t=' + timestamp : '/' + avatar + '?t=' + timestamp
})

onMounted(async () => {
    userStore.fetchProfile()
    // 先加载区域列表
    if (!regionStore.regions.length) {
        await regionStore.fetchAll()
    }
    // 加载首页数据
    loadDashboardData()
})

// 首页数据
const currentTime = ref(new Date().toLocaleString('zh-CN'))
const loading = ref(false)
const currentLocation = ref({ name: '加载中...', lat: 0, lon: 0 })

// 更新时间
setInterval(() => {
    currentTime.value = new Date().toLocaleString('zh-CN')
}, 1000)

// 关键指标 - 默认值
const metrics = ref([
    { icon: '🌡️', label: '当前温度', value: '--', status: '加载中', statusClass: 'normal' },
    { icon: '🌬️', label: '风速', value: '--', status: '加载中', statusClass: 'normal' },
    { icon: '💧', label: '湿度', value: '--', status: '加载中', statusClass: 'good' },
    { icon: '⚠️', label: '预警', value: '--', status: '加载中', statusClass: 'warning' }
])

// 最新预警
const alerts = ref([])

// 最近地震
const earthquakes = ref([])

// 台风信息
const typhoon = ref({
    active: false,
    name: '',
    level: '',
    windSpeed: '',
    direction: ''
})

// 空气质量
const airQuality = ref({
    aqi: 0,
    level: '--',
    pm25: 0,
    color: '#999'
})

// 数据源状态
const dataSources = ref([
    { name: '地震数据', status: 'offline', lastUpdate: '未连接' },
    { name: '台风数据', status: 'offline', lastUpdate: '未连接' },
    { name: '预警数据', status: 'offline', lastUpdate: '未连接' },
    { name: '气象数据', status: 'offline', lastUpdate: '未连接' },
    { name: '空气质量', status: 'offline', lastUpdate: '未连接' }
])

// 获取用户订阅区域的坐标（使用第一个订阅区域）
const getDefaultLocation = () => {
    const regions = regionStore.regions
    let loc = { lat: 39.9, lon: 116.4, name: '北京' }
    if (regions && regions.length > 0) {
        const first = regions[0]
        loc = { lat: first.latitude || 39.9, lon: first.longitude || 116.4, name: first.name || '北京' }
    }
    // 更新当前位置显示
    currentLocation.value = loc
    return loc
}

// 从USGS直接获取地震数据（不依赖后端）
const fetchEarthquakes = async () => {
    try {
        // 直接调用USGS API
        const res = await fetch('https://earthquake.usgs.gov/fdsnws/event/1/query?format=geojson&limit=5&orderby=time&minmagnitude=3.0')
        const data = await res.json()
        if (data.features && data.features.length > 0) {
            earthquakes.value = data.features.slice(0, 5).map(eq => {
                const props = eq.properties || {}
                const mag = props.mag || 0
                const place = props.place || '未知位置'
                const time = props.time ? new Date(props.time).toLocaleString('zh-CN') : '未知时间'
                const depth = eq.geometry?.coordinates?.[2] || 0
                return {
                    id: eq.id,
                    magnitude: mag.toFixed(1),
                    location: place,
                    time: time,
                    depth: Math.round(depth),
                    level: mag >= 5 ? 'medium' : 'small'
                }
            })
            dataSources.value[0] = { name: '地震数据', status: 'online', lastUpdate: '刚刚' }
        }
    } catch (e) {
        console.warn('获取地震数据失败:', e)
    }
}

// 从Open-Meteo获取天气数据
const fetchWeather = async () => {
    try {
        const loc = getDefaultLocation()
        const res = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${loc.lat}&longitude=${loc.lon}&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code`)
        const data = await res.json()
        if (data.current) {
            const temp = Math.round(data.current.temperature_2m || 0)
            const humidity = Math.round(data.current.relative_humidity_2m || 0)
            const windSpeed = Math.round(data.current.wind_speed_10m || 0)
            const weatherCode = data.current.weather_code || 0

            // 天气代码映射
            const weatherDesc = {
                0: '晴天', 1: '晴', 2: '多云', 3: '阴天',
                45: '雾', 48: '雾凇', 51: '小雨', 53: '中雨', 55: '大雨',
                61: '小雨', 63: '中雨', 65: '大雨', 71: '小雪', 73: '中雪', 75: '大雪',
                80: '阵雨', 81: '中阵雨', 82: '大阵雨', 95: '雷阵雨'
            }

            metrics.value = [
                { icon: '🌡️', label: '当前温度', value: `${temp}°C`, status: weatherDesc[weatherCode] || '未知', statusClass: 'normal' },
                { icon: '🌬️', label: '风速', value: `${windSpeed}km/h`, status: '实时', statusClass: 'normal' },
                { icon: '💧', label: '湿度', value: `${humidity}%`, status: humidity > 70 ? '潮湿' : '舒适', statusClass: humidity > 70 ? 'warning' : 'good' },
                { icon: '⚠️', label: '预警', value: `${alerts.value.length}条`, status: alerts.value.length > 0 ? '待查看' : '正常', statusClass: alerts.value.length > 0 ? 'warning' : 'good' }
            ]
            dataSources.value[3] = { name: '气象数据', status: 'online', lastUpdate: '刚刚' }
        }
    } catch (e) {
        console.warn('获取天气数据失败:', e)
    }
}

// 从Open-Meteo获取空气质量数据
const fetchAirQuality = async () => {
    try {
        const loc = getDefaultLocation()
        const res = await fetch(`https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${loc.lat}&longitude=${loc.lon}&current=pm2_5,us_aqi`)
        const data = await res.json()
        if (data.current) {
            const aqi = data.current.us_aqi || 0
            const pm25 = Math.round(data.current.pm2_5 || 0)

            // AQI等级映射
            let level = '优'
            let color = '#52c41a'
            if (aqi > 150) { level = '中度污染'; color = '#fa8c16' }
            else if (aqi > 100) { level = '轻度污染'; color = '#faad14' }
            else if (aqi > 50) { level = '良'; color = '#52c41a' }

            airQuality.value = { aqi, level, pm25, color }
            dataSources.value[4] = { name: '空气质量', status: 'online', lastUpdate: '刚刚' }
        }
    } catch (e) {
        console.warn('获取空气质量数据失败:', e)
    }
}

// 从后端获取预警数据（需要后端服务）
const fetchAlerts = async () => {
    try {
        // 使用正确的API路径 /api/v1/warnings/active
        const res = await fetch('/api/v1/warnings/active')
        if (!res.ok) throw new Error('后端服务不可用')
        const data = await res.json()
        if (data.data && data.data.length > 0) {
            alerts.value = data.data.slice(0, 3).map(w => ({
                id: w.id || w.warningId,
                icon: w.type?.includes('高温') ? '🌡️' : w.type?.includes('雨') ? '🌧️' : '⚠️',
                title: w.title || w.type || w.warningTitle,
                time: w.pubDate ? new Date(w.pubDate).toLocaleString('zh-CN') : '未知时间',
                level: w.level === '橙色' ? 'orange' : w.level === '红色' ? 'red' : 'yellow'
            }))
            dataSources.value[2] = { name: '预警数据', status: 'online', lastUpdate: '刚刚' }
        } else {
            dataSources.value[2] = { name: '预警数据', status: 'online', lastUpdate: '暂无预警' }
        }
    } catch (e) {
        console.warn('获取预警数据失败:', e)
        dataSources.value[2] = { name: '预警数据', status: 'offline', lastUpdate: '获取失败' }
    }
}

// 从后端获取台风数据
const fetchTyphoon = async () => {
    try {
        const res = await fetch('/api/v1/typhoons/active')
        if (!res.ok) throw new Error('后端服务不可用')
        const data = await res.json()
        if (data.data && data.data.length > 0) {
            const t = data.data[0]
            typhoon.value = {
                active: true,
                name: t.name || '未命名',
                level: t.level || '热带风暴',
                windSpeed: `${t.windSpeed || 0}m/s`,
                direction: t.direction || '未知'
            }
            dataSources.value[1] = { name: '台风数据', status: 'online', lastUpdate: '刚刚' }
        } else {
            typhoon.value = { active: false }
            dataSources.value[1] = { name: '台风数据', status: 'online', lastUpdate: '无活跃台风' }
        }
    } catch (e) {
        console.warn('获取台风数据失败:', e)
        typhoon.value = { active: false }
        dataSources.value[1] = { name: '台风数据', status: 'offline', lastUpdate: '获取失败' }
    }
}

// 加载所有数据
const loadDashboardData = async () => {
    loading.value = true
    await Promise.allSettled([
        fetchEarthquakes(),
        fetchWeather(),
        fetchAirQuality(),
        fetchAlerts(),
        fetchTyphoon()
    ])
    loading.value = false
}

const handleSelect = (index) => {
    activeMenu.value = index;
    if (index === 'earth-3d') {
        earthEnabled.value = true;
    }
    if (index === 'global-weather') {
        globalWeatherEnabled.value = true;
    }
};

const handleLogout = () => {
    ElMessageBox.confirm('确定要退出登录吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
        customClass: 'logout-dialog'
    }).then(() => {
        localStorage.removeItem('token');
        ElMessage.success('已退出登录');
        router.push('/login');
    }).catch(() => { });
};
</script>

<style scoped>
.home-container {
    width: 100%;
    height: 100vh;
    background: transparent;
    color: #fff;
    overflow: hidden;
    display: flex;
}

.main-layout {
    height: 100%;
    flex: 1;
    overflow-y: auto;
    overflow-x: hidden;
}

/* 玻璃拟态侧边栏 */
.glass-aside {
    background: var(--theme-sidebar-bg, rgba(20, 30, 50, 0.9));
    border-right: 1px solid rgba(255, 255, 255, 0.1);
    display: flex;
    flex-direction: column;
    padding: 20px 0;
    position: relative;
    overflow: hidden;
    will-change: width;
}

.glass-aside.collapsed {
    padding: 0;
    border: none;
    width: 0 !important;
}

.collapse-btn {
    position: absolute;
    right: 0;
    top: 50%;
    transform: translateY(-50%);
    width: 20px;
    height: 60px;
    background: rgba(255, 255, 255, 0.1);
    border-radius: 10px 0 0 10px;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    z-index: 100;
    opacity: 0;
}

.glass-aside:hover .collapse-btn {
    opacity: 1;
}

.collapse-btn:hover {
    background: rgba(var(--theme-accent-rgb), 0.5);
}

.expand-btn {
    position: absolute;
    left: 0;
    top: 50%;
    transform: translateY(-50%);
    width: 20px;
    height: 60px;
    background: rgba(255, 255, 255, 0.15);
    border-radius: 0 10px 10px 0;
    display: flex;
    align-items: center;
    justify-content: center;
    cursor: pointer;
    z-index: 1000;
    border: 1px solid rgba(255, 255, 255, 0.1);
    border-left: none;
}

.expand-btn:hover {
    background: rgba(var(--theme-accent-rgb), 0.5);
    width: 30px;
}

.logo-section {
    padding: 0 20px 30px;
    display: flex;
    align-items: center;
    gap: 12px;
}

.nav-logo {
    width: 40px;
    height: 40px;
}

.system-title {
    font-size: 20px;
    font-weight: 700;
    font-family: var(--font-display, 'Outfit', sans-serif);
    letter-spacing: -0.02em;
    background: linear-gradient(135deg, #fff 0%, var(--theme-accent, #409EFF) 100%);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
}

.glass-menu {
    border-right: none;
    flex: 1;
    overflow-y: auto;
    overflow-x: hidden;
}

.glass-menu :deep(.el-menu-item) {
    margin: 4px 10px;
    border-radius: var(--radius-md, 10px);
    height: 44px;
    line-height: 44px;
    transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
    position: relative;
}

.glass-menu :deep(.el-menu-item:hover) {
    background: rgba(var(--theme-accent-rgb), 0.12) !important;
}

.glass-menu :deep(.el-menu-item.is-active) {
    background: rgba(var(--theme-accent-rgb), 0.18) !important;
    box-shadow: 0 4px 15px rgba(0, 0, 0, 0.2), inset 0 0 0 1px rgba(var(--theme-accent-rgb), 0.25);
}

.glass-menu :deep(.el-menu-item.is-active::before) {
    content: '';
    position: absolute;
    left: 0;
    top: 50%;
    transform: translateY(-50%);
    width: 3px;
    height: 60%;
    background: var(--theme-accent, #409EFF);
    border-radius: 0 3px 3px 0;
}

/* 用户信息区域 */
.user-info-section {
    padding: 16px 20px;
    border-top: 1px solid rgba(255, 255, 255, 0.1);
    display: flex;
    align-items: center;
    gap: 12px;
}

.user-avatar {
    width: 36px;
    height: 36px;
    border-radius: 10px;
    background: rgba(var(--theme-accent-rgb), 0.2);
    display: flex;
    justify-content: center;
    align-items: center;
    font-size: 18px;
    overflow: hidden;
    transition: border-radius 0.3s;
}

.user-avatar:hover {
    border-radius: 50%;
}

.avatar-img {
    width: 100%;
    height: 100%;
    object-fit: cover;
}

.username {
    flex: 1;
    font-size: 14px;
    color: rgba(255, 255, 255, 0.8);
}

.logout-btn {
    color: rgba(255, 255, 255, 0.5);
}

.logout-btn:hover {
    color: #F56C6C;
}

/* 主内容区域 */
.main-content {
    padding: 15px;
    background: rgba(0, 0, 0, 0.15);
    height: 100%;
    display: flex;
    flex-direction: column;
    overflow-y: auto;
}

.glass-card {
    background: var(--theme-sidebar-bg, rgba(20, 30, 50, 0.85));
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: var(--radius-xl, 20px);
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    transform: translateZ(0);
    contain: layout style paint;
    box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.06), 0 8px 32px rgba(0, 0, 0, 0.2);
}

.content-card {
    padding: 20px;
    height: 100%;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    transform: translateZ(0);
    contain: layout style paint;
}

.full-height-card {
    height: calc(100vh - 40px);
    overflow-y: auto;
}

.ops-monitor-card {
    overflow-y: auto !important;
    overflow-x: hidden;
}

.ext-content {
    flex: 1;
    overflow-y: auto;
    padding: 10px 0;
}

.content-switcher {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;
    overflow-y: auto;
}

.card-header {
    margin-bottom: 10px;
}

.card-header h3 {
    margin: 0 0 6px;
    font-size: 22px;
    font-weight: 600;
    font-family: var(--font-display, 'Outfit', sans-serif);
    letter-spacing: -0.01em;
}

.card-header p {
    margin: 0;
    color: rgba(255, 255, 255, 0.5);
    font-size: 13px;
}

/* 地图容器 */
.map-wrapper {
    flex: 1;
    width: 100%;
    display: flex;
    justify-content: stretch;
    align-items: stretch;
    overflow: hidden;
}

.ventusky-container {
    width: 100%;
    height: 100%;
    border-radius: 12px;
    overflow: hidden;
    transform: translateZ(0);
    will-change: transform;
    contain: strict;
}

.ventusky-iframe {
    width: 100%;
    height: 100%;
    border: 0;
    display: block;
    contain: strict;
}

.earth-3d-container {
    width: 100%;
    height: 100%;
    background: var(--theme-bg, #000);
    border-radius: 12px;
    overflow: hidden;
}

.earth-3d-iframe {
    width: 100%;
    height: 100%;
    min-width: 100%;
    min-height: 100%;
    border: none;
    display: block;
}

.no-padding {
    padding: 0 !important;
}

.mini-header {
    padding: 8px 16px 0;
    margin-bottom: 4px !important;
}

.mini-header h3 {
    font-size: 18px !important;
    margin-bottom: 4px !important;
}

.mini-header p {
    font-size: 12px !important;
}

.full-height {
    height: 100%;
}

.full-height-container {
    height: calc(100vh - 180px) !important;
    min-height: 500px;
    max-width: none !important;
    border-radius: 0 !important;
    box-shadow: none !important;
}

.full-height-inner {
    height: 100% !important;
    padding-bottom: 0 !important;
}

/* 气象平台欢迎页 */
.platform-welcome {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 30px;
    overflow: auto;
}

.pw-header {
    text-align: center;
    margin-bottom: 30px;
}

.pw-header h3 {
    font-size: 32px;
    font-weight: 700;
    font-family: var(--font-display, 'Outfit', sans-serif);
    letter-spacing: -0.02em;
    margin: 0 0 10px;
    background: linear-gradient(135deg, var(--theme-accent, #409EFF) 0%, #67c23a 100%);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
}

.pw-header p {
    font-size: 15px;
    color: rgba(255, 255, 255, 0.45);
    margin: 0;
}

.pw-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 14px;
    max-width: 720px;
    width: 100%;
}

.pw-item {
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: var(--radius-lg, 14px);
    padding: 20px 14px;
    text-align: center;
    cursor: pointer;
    transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
}

.pw-item:hover {
    background: rgba(var(--theme-accent-rgb), 0.1);
    border-color: rgba(var(--theme-accent-rgb), 0.3);
    transform: translateY(-3px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.3), 0 0 0 1px rgba(var(--theme-accent-rgb), 0.1);
}

.pw-item:active {
    transform: translateY(-1px) scale(0.98);
}

.pw-item .el-icon {
    color: var(--theme-accent, #409EFF);
    transition: transform 0.3s;
}

.pw-item:hover .el-icon {
    transform: scale(1.15);
}

.pw-item span {
    font-size: 15px;
    font-weight: 600;
    color: rgba(255, 255, 255, 0.85);
}

.pw-item small {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
}

/* Logout Dialog */
:global(.logout-dialog) {
    background: var(--theme-sidebar-bg, rgba(20, 30, 48, 0.95)) !important;
    border: 1px solid var(--theme-card-border, rgba(64, 158, 255, 0.3)) !important;
    border-radius: 16px;
    box-shadow: 0 10px 30px rgba(0, 0, 0, 0.5) !important;
}

:global(.logout-dialog .el-message-box__title) {
    color: #fff;
    font-size: 18px;
    font-weight: 600;
}

:global(.logout-dialog .el-message-box__content) {
    color: #dcdfe6;
    font-size: 14px;
}

:global(.logout-dialog .el-button--primary) {
    background: var(--theme-accent, #409EFF);
    border-color: var(--theme-accent, #409EFF);
}

:global(.logout-dialog .el-button:not(.el-button--primary)) {
    background: transparent;
    border: 1px solid rgba(255, 255, 255, 0.3);
    color: #fff;
}

:global(.logout-dialog .el-button:not(.el-button--primary):hover) {
    background: rgba(255, 255, 255, 0.1);
    color: var(--theme-accent, #409EFF);
    border-color: var(--theme-accent, #409EFF);
}

/* ========== 响应式适配 ========== */
@media (max-width: 1200px) {
    .glass-aside {
        width: 200px !important;
    }

    .pw-grid {
        grid-template-columns: repeat(2, 1fr) !important;
    }
}

@media (max-width: 768px) {
    .glass-aside {
        width: 160px !important;
    }

    .main-content {
        padding: 8px !important;
    }

    .content-card {
        padding: 12px !important;
        border-radius: 12px !important;
    }

    .pw-header h3 {
        font-size: 22px !important;
    }

    .pw-grid {
        grid-template-columns: 1fr !important;
        gap: 8px !important;
    }

    .system-title {
        font-size: 16px !important;
    }

    .collapse-btn {
        width: 16px !important;
        height: 44px !important;
    }

    .expand-btn {
        width: 16px !important;
        height: 44px !important;
    }
}

@media (max-width: 480px) {
    .glass-aside {
        width: 0 !important;
        padding: 0 !important;
        border: none !important;
    }

    .collapse-btn {
        display: none !important;
    }

    .main-content {
        padding: 4px !important;
    }

    .content-card {
        padding: 8px !important;
    }
}

/* ========== 首页仪表盘样式 ========== */
.platform-dashboard {
    padding: 24px;
    height: 100%;
    overflow-y: auto;
}

.dashboard-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 24px;
    padding-bottom: 16px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.1);
}

.header-left h2 {
    margin: 0 0 4px;
    font-size: 24px;
    font-weight: 700;
    font-family: var(--font-display, 'Outfit', sans-serif);
    letter-spacing: -0.02em;
    color: #fff;
}

.update-time {
    margin: 0;
    font-size: 13px;
    color: rgba(255, 255, 255, 0.5);
    display: flex;
    align-items: center;
    gap: 8px;
}

.location-tag {
    color: var(--theme-accent, #409EFF);
    font-weight: 500;
}

.time-divider {
    color: rgba(255, 255, 255, 0.3);
}

.header-right {
    display: flex;
    align-items: center;
    gap: 8px;
    color: rgba(255, 255, 255, 0.7);
    font-size: 14px;
}

.status-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #52c41a;
    animation: pulse 2s infinite;
}

@keyframes pulse {

    0%,
    100% {
        opacity: 1;
    }

    50% {
        opacity: 0.5;
    }
}

/* 指标卡片 */
.metrics-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 16px;
    margin-bottom: 24px;
}

.metric-card {
    background: rgba(255, 255, 255, 0.05);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: var(--radius-lg, 14px);
    padding: 20px;
    display: flex;
    align-items: center;
    gap: 16px;
    transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
}

.metric-card:hover {
    background: rgba(255, 255, 255, 0.09);
    transform: translateY(-3px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2), inset 0 0 0 1px rgba(var(--theme-accent-rgb), 0.15);
}

.metric-icon {
    font-size: 32px;
}

.metric-info {
    flex: 1;
}

.metric-value {
    display: block;
    font-size: 24px;
    font-weight: 700;
    font-family: var(--font-display, 'Outfit', sans-serif);
    font-variant-numeric: tabular-nums;
    color: #fff;
    line-height: 1.2;
}

.metric-label {
    font-size: 13px;
    color: rgba(255, 255, 255, 0.5);
}

.metric-status {
    padding: 4px 10px;
    border-radius: 6px;
    font-size: 12px;
    font-weight: 500;
}

.metric-status.normal {
    background: rgba(var(--theme-accent-rgb), 0.2);
    color: var(--theme-accent, #409EFF);
}

.metric-status.good {
    background: rgba(82, 196, 26, 0.2);
    color: #52c41a;
}

.metric-status.warning {
    background: rgba(250, 173, 20, 0.2);
    color: #faad14;
}

/* 内容区域 */
.dashboard-content {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 16px;
    margin-bottom: 16px;
}

.dashboard-bottom {
    display: grid;
    grid-template-columns: 1fr 1fr 1fr;
    gap: 16px;
}

.dashboard-card {
    background: rgba(255, 255, 255, 0.05);
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: var(--radius-lg, 14px);
    padding: 20px;
    transition: background 0.3s;
}

.dashboard-card:hover {
    background: rgba(255, 255, 255, 0.07);
}

.card-title {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16px;
    font-size: 16px;
    font-weight: 600;
    font-family: var(--font-display, 'Outfit', sans-serif);
    color: #fff;
}

.card-badge {
    padding: 2px 8px;
    background: rgba(var(--theme-accent-rgb), 0.18);
    border-radius: 6px;
    font-size: 12px;
    font-weight: 500;
    color: var(--theme-accent, #409EFF);
}

/* 预警列表 */
.alert-list {
    display: flex;
    flex-direction: column;
    gap: 12px;
}

.alert-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    background: rgba(255, 255, 255, 0.04);
    border-radius: 8px;
    border-left: 3px solid;
}

.alert-item.orange {
    border-left-color: #fa8c16;
}

.alert-item.yellow {
    border-left-color: #faad14;
}

.alert-item.red {
    border-left-color: #ff4d4f;
}

.alert-icon {
    font-size: 24px;
}

.alert-info {
    flex: 1;
}

.alert-title {
    display: block;
    font-size: 14px;
    font-weight: 500;
    color: #fff;
}

.alert-time {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.5);
}

/* 地震列表 */
.earthquake-list {
    display: flex;
    flex-direction: column;
    gap: 12px;
}

.earthquake-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    background: rgba(255, 255, 255, 0.04);
    border-radius: 8px;
}

.eq-magnitude {
    width: 48px;
    height: 48px;
    border-radius: 8px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 16px;
    font-weight: 700;
    color: #fff;
}

.eq-magnitude.small {
    background: rgba(82, 196, 26, 0.3);
}

.eq-magnitude.medium {
    background: rgba(250, 173, 20, 0.3);
}

.eq-magnitude.large {
    background: rgba(255, 77, 79, 0.3);
}

.eq-info {
    flex: 1;
}

.eq-location {
    display: block;
    font-size: 14px;
    font-weight: 500;
    color: #fff;
}

.eq-time {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.5);
}

.eq-depth {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.6);
    background: rgba(255, 255, 255, 0.1);
    padding: 4px 8px;
    border-radius: 4px;
}

/* 台风信息 */
.typhoon-active {
    text-align: center;
}

.typhoon-name {
    font-size: 20px;
    font-weight: 700;
    font-family: var(--font-display, 'Outfit', sans-serif);
    color: var(--theme-accent, #409EFF);
    margin-bottom: 16px;
}

.typhoon-info-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 12px;
}

.typhoon-stat {
    text-align: center;
}

.stat-label {
    display: block;
    font-size: 12px;
    color: rgba(255, 255, 255, 0.5);
    margin-bottom: 4px;
}

.stat-value {
    font-size: 14px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
    color: #fff;
}

/* 空气质量 */
.aqi-display {
    display: flex;
    align-items: center;
    gap: 20px;
    justify-content: center;
}

.aqi-value {
    font-size: 48px;
    font-weight: 700;
}

.aqi-info {
    text-align: left;
}

.aqi-level {
    display: block;
    font-size: 18px;
    font-weight: 600;
    color: #fff;
    margin-bottom: 4px;
}

.aqi-pm25 {
    font-size: 13px;
    color: rgba(255, 255, 255, 0.6);
}

/* 数据源列表 */
.source-list {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.source-item {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 8px 0;
}

.source-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
}

.source-dot.online {
    background: #52c41a;
}

.source-dot.offline {
    background: #ff4d4f;
}

.source-name {
    flex: 1;
    font-size: 14px;
    color: #fff;
}

.source-time {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.5);
}

.empty-state {
    text-align: center;
    padding: 20px;
    color: rgba(255, 255, 255, 0.4);
    font-size: 14px;
}

/* 响应式适配 */
@media (max-width: 1200px) {
    .metrics-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .dashboard-content {
        grid-template-columns: 1fr;
    }

    .dashboard-bottom {
        grid-template-columns: 1fr;
    }
}

@media (max-width: 768px) {
    .platform-dashboard {
        padding: 16px;
    }

    .metrics-grid {
        grid-template-columns: 1fr;
    }
}
</style>
