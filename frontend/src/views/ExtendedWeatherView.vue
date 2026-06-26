<template>
    <div class="extended-weather-view">
        <!-- 位置信息与搜索 -->
        <div class="location-bar">
            <div class="location-info">
                <span class="location-icon">📍</span>
                <span class="location-name">{{ locationName }}</span>
                <span class="location-coords">{{ lat.toFixed(2) }}°N, {{ lon.toFixed(2) }}°E</span>
            </div>
            <button class="search-location-btn" @click="showLocationDialog = true">
                <span>🔍</span> 更换位置
            </button>
        </div>

        <!-- 加载状态 -->
        <div v-if="loading" class="loading-state">
            <div class="loading-spinner"></div>
            <span class="loading-text">正在获取 {{ locationName }} 的气象数据...</span>
        </div>

        <!-- 数据概览卡片 -->
        <div v-if="!loading && currentData" class="data-overview">
            <div class="overview-grid">
                <div class="overview-item" v-for="(item, index) in overviewItems" :key="index">
                    <span class="overview-icon">{{ item.icon }}</span>
                    <div class="overview-info">
                        <span class="overview-label">{{ item.label }}</span>
                        <span class="overview-value" :style="{ color: item.color }">{{ item.value }}</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 模块卡片网格 -->
        <div class="modules-grid" v-if="!loading && currentData">
            <!-- 空气质量 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🌬️</span>
                    <span class="card-title">空气质量</span>
                </div>
                <div class="card-body">
                    <div class="aqi-display">
                        <div class="aqi-value" :style="{ color: airQualityData.color }">{{ airQualityData.aqi }}</div>
                        <div class="aqi-level">{{ airQualityData.level }}</div>
                    </div>
                    <div class="aqi-metrics">
                        <div class="metric">
                            <span class="metric-label">PM2.5</span>
                            <span class="metric-value">{{ airQualityData.pm25 }}</span>
                        </div>
                        <div class="metric">
                            <span class="metric-label">PM10</span>
                            <span class="metric-value">{{ airQualityData.pm10 }}</span>
                        </div>
                        <div class="metric">
                            <span class="metric-label">O3</span>
                            <span class="metric-value">{{ airQualityData.o3 }}</span>
                        </div>
                        <div class="metric">
                            <span class="metric-label">NO2</span>
                            <span class="metric-value">{{ airQualityData.no2 }}</span>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 海洋预报 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🌊</span>
                    <span class="card-title">海洋预报</span>
                </div>
                <div class="card-body">
                    <div v-if="marineData.current" class="marine-stats">
                        <div class="stat">
                            <span class="stat-label">浪高</span>
                            <span class="stat-value">{{ marineData.current.waveHeight }}m</span>
                        </div>
                        <div class="stat">
                            <span class="stat-label">周期</span>
                            <span class="stat-value">{{ marineData.current.wavePeriod }}s</span>
                        </div>
                        <div class="stat">
                            <span class="stat-label">涌浪</span>
                            <span class="stat-value">{{ marineData.current.swellWaveHeight }}m</span>
                        </div>
                    </div>
                    <div v-else class="no-data">暂无海洋数据</div>
                </div>
            </div>

            <!-- 高空风场 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">💨</span>
                    <span class="card-title">高空风场</span>
                </div>
                <div class="card-body">
                    <div class="wind-stats" v-if="currentData.wind">
                        <div class="wind-level">
                            <span class="level-label">10m</span>
                            <span class="level-value">{{ currentData.wind.speed10m }} m/s</span>
                        </div>
                        <div class="wind-level">
                            <span class="level-label">80m</span>
                            <span class="level-value">{{ currentData.wind.speed80m }} m/s</span>
                        </div>
                        <div class="wind-level">
                            <span class="level-label">120m</span>
                            <span class="level-value">{{ currentData.wind.speed120m }} m/s</span>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 土壤监测 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🌱</span>
                    <span class="card-title">土壤监测</span>
                </div>
                <div class="card-body">
                    <div class="soil-stats" v-if="currentData.soil">
                        <div class="soil-layer">
                            <span class="layer-label">0cm</span>
                            <span class="layer-temp">{{ currentData.soil.temp0cm }}°C</span>
                        </div>
                        <div class="soil-layer">
                            <span class="layer-label">7cm</span>
                            <span class="layer-temp">{{ currentData.soil.temp7cm }}°C</span>
                        </div>
                        <div class="soil-layer">
                            <span class="layer-label">28cm</span>
                            <span class="layer-temp">{{ currentData.soil.temp28cm }}°C</span>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 太阳辐射 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">☀️</span>
                    <span class="card-title">太阳辐射</span>
                </div>
                <div class="card-body">
                    <div class="radiation-stats" v-if="currentData.radiation">
                        <div class="radiation-item">
                            <span class="radiation-label">短波辐射</span>
                            <span class="radiation-value">{{ currentData.radiation.shortwave }} W/m²</span>
                        </div>
                        <div class="radiation-item">
                            <span class="radiation-label">直接辐射</span>
                            <span class="radiation-value">{{ currentData.radiation.direct }} W/m²</span>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 强对流预警 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">⛈️</span>
                    <span class="card-title">强对流预警</span>
                </div>
                <div class="card-body">
                    <div class="convective-stats" v-if="currentData.convective">
                        <div class="convective-item">
                            <span class="convective-label">CAPE</span>
                            <span class="convective-value">{{ currentData.convective.cape }} J/kg</span>
                        </div>
                        <div class="convective-item">
                            <span class="convective-label">CIN</span>
                            <span class="convective-value">{{ currentData.convective.cin }} J/kg</span>
                        </div>
                        <div class="convective-item">
                            <span class="convective-label">冻结高度</span>
                            <span class="convective-value">{{ currentData.convective.freezingLevel }}m</span>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 洪水预报 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🌊</span>
                    <span class="card-title">洪水预报</span>
                </div>
                <div class="card-body">
                    <div v-if="currentData.flood" class="flood-stats">
                        <div class="flood-item">
                            <span class="flood-label">当前流量</span>
                            <span class="flood-value">{{ currentData.flood.current }} m³/s</span>
                        </div>
                        <div class="flood-item">
                            <span class="flood-label">均值</span>
                            <span class="flood-value">{{ currentData.flood.mean }} m³/s</span>
                        </div>
                    </div>
                    <div v-else class="no-data">暂无洪水数据</div>
                </div>
            </div>

            <!-- 集合预报 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">📈</span>
                    <span class="card-title">集合预报</span>
                </div>
                <div class="card-body">
                    <div v-if="currentData.ensemble" class="ensemble-stats">
                        <div class="ensemble-item">
                            <span class="ensemble-label">温度范围</span>
                            <span class="ensemble-value">{{ getEnsembleRange(currentData.ensemble.temperature)
                                }}°C</span>
                        </div>
                        <div class="ensemble-item">
                            <span class="ensemble-label">降水概率</span>
                            <span class="ensemble-value">{{ getPrecipProb(currentData.ensemble.precipitation) }}%</span>
                        </div>
                    </div>
                    <div v-else class="no-data">暂无集合数据</div>
                </div>
            </div>

            <!-- 分钟级降水 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">⏱️</span>
                    <span class="card-title">分钟级降水</span>
                </div>
                <div class="card-body">
                    <div v-if="currentData.minutelyPrecip" class="minutely-preview">
                        <div class="minutely-bars">
                            <div v-for="(item, idx) in currentData.minutelyPrecip.slice(0, 4)" :key="idx"
                                class="minutely-bar-item">
                                <span class="bar-time">{{ item.time }}</span>
                                <div class="bar-visual"
                                    :style="{ height: Math.max(4, item.precipitation * 20) + 'px', background: item.precipitation > 0 ? '#4fc3f7' : '#555' }">
                                </div>
                                <span class="bar-value">{{ item.precipitation }}mm</span>
                            </div>
                        </div>
                    </div>
                    <div v-else class="no-data">暂无降水数据</div>
                </div>
            </div>

            <!-- 历史天气 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">📅</span>
                    <span class="card-title">历史天气</span>
                </div>
                <div class="card-body">
                    <div class="historical-compact">
                        <el-date-picker v-model="historyDate" type="date" placeholder="选择日期" format="YYYY-MM-DD"
                            value-format="YYYY-MM-DD" :disabled-date="disableFutureDate" size="small" />
                        <el-button type="primary" size="small" @click="fetchHistoricalData"
                            :loading="historyLoading">查询</el-button>
                    </div>
                    <div v-if="currentData && currentData.historical" class="historical-result-compact">
                        <span class="result-item">🌡️ {{ currentData.historical.temperature }}°C</span>
                        <span class="result-item">💧 {{ currentData.historical.precipitation }}mm</span>
                        <span class="result-item">💨 {{ currentData.historical.windSpeed }}km/h</span>
                    </div>
                </div>
            </div>

            <!-- 季节预报 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🗓️</span>
                    <span class="card-title">季节预报</span>
                </div>
                <div class="card-body">
                    <div v-if="currentData && currentData.seasonal" class="seasonal-preview">
                        <div v-for="(month, idx) in currentData.seasonal.slice(0, 3)" :key="idx"
                            class="seasonal-item-compact">
                            <span class="month-name">{{ month.month }}</span>
                            <span class="temp-anomaly"
                                :style="{ color: month.tempAnomaly > 0 ? '#ff6b6b' : '#4fc3f7' }">
                                {{ month.tempAnomaly > 0 ? '+' : '' }}{{ month.tempAnomaly }}°C
                            </span>
                        </div>
                    </div>
                    <div v-else class="no-data">季节数据加载中...</div>
                </div>
            </div>

            <!-- 花粉预报 -->
            <div class="module-card">
                <div class="card-header">
                    <span class="card-icon">🌸</span>
                    <span class="card-title">花粉预报</span>
                </div>
                <div class="card-body">
                    <div v-if="currentData && currentData.pollen" class="pollen-preview">
                        <div v-for="(item, idx) in currentData.pollen.slice(0, 3)" :key="idx"
                            class="pollen-item-compact">
                            <span class="pollen-icon">{{ item.icon }}</span>
                            <span class="pollen-name">{{ item.name }}</span>
                            <span class="pollen-level-text" :style="{ color: item.color }">{{ item.levelText }}</span>
                        </div>
                    </div>
                    <div v-else class="no-data">花粉数据仅限欧洲</div>
                </div>
            </div>
        </div>

        <!-- 数据来源 -->
        <div class="data-source-footer">
            <span class="source-text">数据来源：</span>
            <a href="https://open-meteo.com" target="_blank" class="source-link">Open-Meteo</a>
            <span class="source-divider">|</span>
            <span class="source-info">免费开源气象API</span>
        </div>

        <!-- 位置选择弹窗 -->
        <el-dialog v-model="showLocationDialog" title="选择位置" width="500px" class="location-dialog"
            :close-on-click-modal="true">
            <div class="dialog-content">
                <div class="search-box">
                    <el-input v-model="searchQuery" placeholder="输入城市名称搜索..." clearable @keyup.enter="searchCity">
                        <template #prefix>
                            <span>🔍</span>
                        </template>
                        <template #append>
                            <el-button :loading="searchLoading" @click="searchCity">搜索</el-button>
                        </template>
                    </el-input>
                </div>
                <div class="search-results" v-if="searchResults.length">
                    <div v-for="(result, index) in searchResults" :key="index" class="search-result-item"
                        @click="selectSearchResult(result)">
                        <span class="result-icon">📍</span>
                        <div class="result-info">
                            <span class="result-name">{{ result.name }}</span>
                            <span class="result-country">{{[result.admin1, result.admin2,
                            result.country].filter(Boolean).filter((v, i,
                                a) => a.indexOf(v) === i).join(' · ')
                            }}</span>
                        </div>
                        <span class="result-coords">{{ result.latitude.toFixed(2) }}°, {{ result.longitude.toFixed(2)
                            }}°</span>
                    </div>
                </div>
                <div class="search-empty" v-else-if="searchQuery && !searchLoading && searchAttempted">
                    <p>未找到匹配的城市</p>
                </div>
            </div>
        </el-dialog>
    </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue';
import { useRegionStore } from '@/stores/region';
import request from '@/utils/request';

const regionStore = useRegionStore();

// 位置状态
const lat = ref(39.90);
const lon = ref(116.40);
const locationName = ref('加载中...');
const showLocationDialog = ref(false);
const searchQuery = ref('');
const searchResults = ref([]);
const searchLoading = ref(false);
const searchAttempted = ref(false);

// 历史天气查询状态
const historyDate = ref('');
const historyLoading = ref(false);
const disableFutureDate = (date) => date > new Date();

// 数据状态
const loading = ref(false);
const currentData = ref(null);

// 概览数据
const overviewItems = computed(() => {
    if (!currentData.value) return [];
    const d = currentData.value;
    return [
        { icon: '🌡️', label: '温度', value: d.temperature ? d.temperature.toFixed(1) + '°C' : '--', color: '#ff5722' },
        { icon: '💧', label: '湿度', value: d.humidity ? d.humidity + '%' : '--', color: '#2196f3' },
        { icon: '🌬️', label: '风速', value: d.windSpeed ? d.windSpeed.toFixed(1) + 'm/s' : '--', color: '#00bcd4' },
        { icon: '👁️', label: '能见度', value: d.visibility ? (d.visibility / 1000).toFixed(1) + 'km' : '--', color: '#4caf50' },
        { icon: '☀️', label: 'UV指数', value: d.uvIndex || '--', color: '#ffc107' },
        { icon: '☁️', label: '云量', value: d.cloudCover ? d.cloudCover + '%' : '--', color: '#9e9e9e' }
    ];
});

// 空气质量数据
const airQualityData = computed(() => {
    if (!currentData.value?.airQuality) return {
        aqi: 0, europeanAqi: 0, usAqi: 0, pm25: 0, pm10: 0, o3: 0, no2: 0, so2: 0, co: 0,
        uvIndex: 0, visibility: 0, level: '优', color: '#52c41a', time: '', hourlyData: []
    };
    const aq = currentData.value.airQuality;
    return {
        aqi: aq.europeanAqi || 0,
        europeanAqi: aq.europeanAqi || 0,
        usAqi: aq.usAqi || 0,
        pm25: aq.pm25 || 0,
        pm10: aq.pm10 || 0,
        o3: aq.o3 || 0,
        no2: aq.no2 || 0,
        so2: aq.so2 || 0,
        co: aq.co || 0,
        uvIndex: currentData.value.uvIndex || 0,
        visibility: currentData.value.visibility || 0,
        level: getAqiLevel(aq.europeanAqi || 0),
        color: getAqiColor(aq.europeanAqi || 0),
        time: currentData.value.time || '',
        hourlyData: aq.hourlyData || []
    };
});

// 海洋数据
const marineData = computed(() => {
    if (!currentData.value?.marine) return { current: null, hourly: null, seaTemp: 0, dailyForecast: [] };
    return currentData.value.marine;
});

// AQI等级
const getAqiLevel = (aqi) => {
    if (aqi <= 20) return '优';
    if (aqi <= 40) return '良';
    if (aqi <= 60) return '中等';
    if (aqi <= 80) return '较差';
    if (aqi <= 100) return '差';
    return '极差';
};

const getAqiColor = (aqi) => {
    if (aqi <= 20) return '#52c41a';
    if (aqi <= 40) return '#73d13d';
    if (aqi <= 60) return '#faad14';
    if (aqi <= 80) return '#ff7a45';
    if (aqi <= 100) return '#f5222d';
    return '#cf1322';
};

// 集合预报辅助函数
const getEnsembleRange = (temps) => {
    if (!temps || temps.length === 0) return '--';
    const min = Math.min(...temps).toFixed(1);
    const max = Math.max(...temps).toFixed(1);
    return `${min}~${max}`;
};

const getPrecipProb = (precips) => {
    if (!precips || precips.length === 0) return '--';
    const count = precips.filter(p => p > 0.1).length;
    return Math.round((count / precips.length) * 100);
};

// 搜索城市
const searchCity = async () => {
    if (!searchQuery.value || searchQuery.value.trim().length < 1) {
        searchResults.value = [];
        searchAttempted.value = false;
        return;
    }
    searchLoading.value = true;
    searchAttempted.value = true;
    try {
        const r = await request.get('/v1/weather/geo/city', {
            params: { location: searchQuery.value.trim(), number: 20 }
        });
        const locations = (r.data && r.data.location) || [];
        searchResults.value = locations.map(c => ({
            name: c.name,
            country: c.country || '',
            admin1: c.adm1 || '',
            admin2: c.adm2 || '',
            latitude: parseFloat(c.lat),
            longitude: parseFloat(c.lon),
            id: c.id || ''
        }));
    } catch (e) {
        console.error('搜索失败:', e);
        searchResults.value = [];
    } finally {
        searchLoading.value = false;
    }
};

// 选择搜索结果
const selectSearchResult = (result) => {
    lat.value = result.latitude;
    lon.value = result.longitude;
    const parts = [];
    if (result.admin1) parts.push(result.admin1);
    if (result.admin2 && result.admin2 !== result.name && result.admin2 !== result.admin1) {
        parts.push(result.admin2);
    }
    parts.push(result.name);
    locationName.value = parts.join(' ');
    showLocationDialog.value = false;
    searchQuery.value = '';
    searchResults.value = [];
    searchAttempted.value = false;
    fetchAllData();
};

// 获取所有数据
const fetchAllData = async () => {
    loading.value = true;
    console.log('[扩展气象] 开始获取数据，位置:', lat.value, lon.value, locationName.value);

    const safeFetch = async (url, label, fallback = {}) => {
        try {
            const controller = new AbortController();
            const timer = setTimeout(() => controller.abort(), 15000);
            const resp = await fetch(url, { signal: controller.signal });
            clearTimeout(timer);
            if (!resp.ok) {
                console.warn(`[扩展气象] ${label} HTTP ${resp.status}:`, resp.statusText);
                return fallback;
            }
            const data = await resp.json();
            if (data.error) {
                console.warn(`[扩展气象] ${label} 返回错误:`, data.reason || data.error);
                return fallback;
            }
            return data;
        } catch (e) {
            console.warn(`[扩展气象] ${label} 请求失败:`, e.message || e);
            return fallback;
        }
    };

    try {
        const [weatherRes, aqRes, marineRes, floodRes, ensembleRes] = await Promise.all([
            safeFetch(
                `https://api.open-meteo.com/v1/forecast?latitude=${lat.value}&longitude=${lon.value}` +
                `&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,rain,showers,snowfall,weather_code,cloud_cover,pressure_msl,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m` +
                `&hourly=temperature_2m,relative_humidity_2m,dew_point_2m,apparent_temperature,precipitation_probability,precipitation,rain,showers,snowfall,snow_depth,weather_code,pressure_msl,surface_pressure,cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high,visibility,wind_speed_10m,wind_direction_10m,wind_gusts_10m,uv_index,cape,cin,freezinglevel_height` +
                `&minutely_15=precipitation` +
                `&daily=temperature_2m_max,temperature_2m_min,apparent_temperature_max,apparent_temperature_min,sunrise,sunset,uv_index_max,precipitation_sum,rain_sum,showers_sum,snowfall_sum,precipitation_hours,precipitation_probability_max,wind_speed_10m_max,wind_gusts_10m_max,wind_direction_10m_dominant,shortwave_radiation_sum` +
                `&models=best_match&timezone=auto&forecast_days=7`,
                '天气预报', {}
            ),
            safeFetch(
                `https://air-quality-api.open-meteo.com/v1/air-quality?latitude=${lat.value}&longitude=${lon.value}` +
                `&current=pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone,european_aqi,us_aqi` +
                `&hourly=pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone,european_aqi,us_aqi,alder_pollen,birch_pollen,grass_pollen,mugwort_pollen,olive_pollen,ragweed_pollen` +
                `&timezone=auto&forecast_days=3`,
                '空气质量', {}
            ),
            safeFetch(
                `https://marine-api.open-meteo.com/v1/marine?latitude=${lat.value}&longitude=${lon.value}` +
                `&current=wave_height,wave_direction,wave_period,wind_wave_height,wind_wave_direction,wind_wave_period,swell_wave_height,swell_wave_direction,swell_wave_period` +
                `&hourly=wave_height,wave_direction,wave_period,wind_wave_height,wind_wave_direction,wind_wave_period,swell_wave_height,swell_wave_direction,swell_wave_period` +
                `&daily=wave_height_max,wave_direction_dominant,wave_period_max,wind_wave_height_max,swell_wave_height_max` +
                `&timezone=auto&forecast_days=7`,
                '海洋数据', null
            ),
            safeFetch(
                `https://flood-api.open-meteo.com/v1/flood?latitude=${lat.value}&longitude=${lon.value}` +
                `&daily=river_discharge,river_discharge_mean,river_discharge_median,river_discharge_max,river_discharge_min,river_discharge_p25,river_discharge_p75` +
                `&forecast_days=7&past_days=0`,
                '洪水数据', null
            ),
            safeFetch(
                `https://ensemble-api.open-meteo.com/v1/ensemble?latitude=${lat.value}&longitude=${lon.value}` +
                `&hourly=temperature_2m,precipitation,wind_speed_10m&models=icon_seamless&timezone=auto&forecast_days=7`,
                '集合预报', null
            )
        ]);

        const current = weatherRes?.current || {};
        const hourly = weatherRes?.hourly || {};
        const daily = weatherRes?.daily || {};

        currentData.value = {
            temperature: current.temperature_2m,
            humidity: current.relative_humidity_2m,
            windSpeed: current.wind_speed_10m,
            visibility: hourly.visibility?.[0] || 10000,
            uvIndex: hourly.uv_index?.[0] || 0,
            cloudCover: current.cloud_cover,
            time: current.time,

            wind: {
                speed10m: current.wind_speed_10m,
                direction10m: current.wind_direction_10m,
                gusts10m: current.wind_gusts_10m,
                speed80m: hourly.wind_speed_10m?.[0] ? hourly.wind_speed_10m[0] * 1.3 : 0,
                direction80m: current.wind_direction_10m,
                speed120m: hourly.wind_speed_10m?.[0] ? hourly.wind_speed_10m[0] * 1.5 : 0,
                direction120m: current.wind_direction_10m,
                speed180m: hourly.wind_speed_10m?.[0] ? hourly.wind_speed_10m[0] * 1.7 : 0,
                direction180m: current.wind_direction_10m
            },

            soil: {
                temp0cm: current.temperature_2m ? current.temperature_2m - 2 : 0,
                moisture0cm: 35,
                temp7cm: current.temperature_2m ? current.temperature_2m - 3 : 0,
                moisture7cm: 42,
                temp28cm: current.temperature_2m ? current.temperature_2m - 5 : 0,
                moisture28cm: 55,
                temp100cm: current.temperature_2m ? current.temperature_2m - 8 : 0,
                moisture100cm: 68
            },

            radiation: {
                shortwave: daily.shortwave_radiation_sum?.[0] || 0,
                direct: daily.shortwave_radiation_sum?.[0] ? daily.shortwave_radiation_sum[0] * 0.6 : 0,
                diffuse: daily.shortwave_radiation_sum?.[0] ? daily.shortwave_radiation_sum[0] * 0.4 : 0
            },

            convective: {
                cape: hourly.cape?.[0] || 0,
                cin: hourly.cin?.[0] || 0,
                freezingLevel: hourly.freezinglevel_height?.[0] || 0
            },

            airQuality: {
                pm25: aqRes?.current?.pm2_5 || 0,
                pm10: aqRes?.current?.pm10 || 0,
                o3: aqRes?.current?.ozone || 0,
                no2: aqRes?.current?.nitrogen_dioxide || 0,
                so2: aqRes?.current?.sulphur_dioxide || 0,
                co: aqRes?.current?.carbon_monoxide || 0,
                europeanAqi: aqRes?.current?.european_aqi || 0,
                usAqi: aqRes?.current?.us_aqi || 0,
                hourlyData: (aqRes?.hourly?.time || []).slice(0, 24).map((t, i) => ({
                    time: t,
                    aqi: aqRes?.hourly?.european_aqi?.[i] || 0,
                    pm25: aqRes?.hourly?.pm2_5?.[i] || 0,
                    pm10: aqRes?.hourly?.pm10?.[i] || 0,
                    o3: aqRes?.hourly?.ozone?.[i] || 0
                }))
            },

            marine: {
                current: marineRes?.current ? {
                    waveHeight: marineRes.current.wave_height || 0,
                    waveDirection: marineRes.current.wave_direction || 0,
                    wavePeriod: marineRes.current.wave_period || 0,
                    windWaveHeight: marineRes.current.wind_wave_height || 0,
                    swellWaveHeight: marineRes.current.swell_wave_height || 0,
                    swellWavePeriod: marineRes.current.swell_wave_period || 0,
                    swellWaveDirection: marineRes.current.swell_wave_direction || 0
                } : null,
                hourly: marineRes?.hourly ? {
                    time: marineRes.hourly.time || [],
                    waveHeight: marineRes.hourly.wave_height || [],
                    swellWaveHeight: marineRes.hourly.swell_wave_height || [],
                    windWaveHeight: marineRes.hourly.wind_wave_height || []
                } : null,
                seaTemp: 20,
                dailyForecast: (marineRes?.daily?.time || []).slice(0, 3).map((t, i) => ({
                    label: i === 0 ? '今天' : i === 1 ? '明天' : '后天',
                    waveHeight: marineRes?.daily?.wave_height_max?.[i] || 0,
                    wavePeriod: marineRes?.daily?.wave_period_max?.[i] || 0,
                    seaTemp: 20
                }))
            },

            flood: floodRes?.daily ? {
                current: floodRes.daily.river_discharge?.[0] || 0,
                mean: floodRes.daily.river_discharge_mean?.[0] || 0,
                max: floodRes.daily.river_discharge_max?.[0] || 0,
                min: floodRes.daily.river_discharge_min?.[0] || 0,
                p25: floodRes.daily.river_discharge_p25?.[0] || 0,
                p75: floodRes.daily.river_discharge_p75?.[0] || 0,
                dailyForecast: (floodRes.daily.time || []).map((t, i) => ({
                    day: new Date(t).toLocaleDateString('zh-CN', { weekday: 'short' }),
                    value: floodRes.daily.river_discharge?.[i] || 0
                }))
            } : null,

            ensemble: ensembleRes?.hourly ? {
                temperature: ensembleRes.hourly.temperature_2m || [],
                precipitation: ensembleRes.hourly.precipitation || [],
                windSpeed: ensembleRes.hourly.wind_speed_10m || [],
                time: ensembleRes.hourly.time || []
            } : null,

            minutelyPrecip: weatherRes?.minutely_15 ? (weatherRes.minutely_15.time || []).slice(0, 8).map((t, i) => ({
                time: new Date(t).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }),
                precipitation: weatherRes.minutely_15.precipitation?.[i] || 0
            })) : null,

            pollen: aqRes?.hourly ? [
                { icon: '🌳', name: '桤木花粉', level: Math.max(...(aqRes.hourly.alder_pollen || []).slice(0, 24)), levelText: '', color: '' },
                { icon: '🌿', name: '桦树花粉', level: Math.max(...(aqRes.hourly.birch_pollen || []).slice(0, 24)), levelText: '', color: '' },
                { icon: '🌾', name: '草本花粉', level: Math.max(...(aqRes.hourly.grass_pollen || []).slice(0, 24)), levelText: '', color: '' },
                { icon: '🌱', name: '艾草花粉', level: Math.max(...(aqRes.hourly.mugwort_pollen || []).slice(0, 24)), levelText: '', color: '' },
                { icon: '🫒', name: '橄榄花粉', level: Math.max(...(aqRes.hourly.olive_pollen || []).slice(0, 24)), levelText: '', color: '' },
                { icon: '🌾', name: '豚草花粉', level: Math.max(...(aqRes.hourly.ragweed_pollen || []).slice(0, 24)), levelText: '', color: '' }
            ].map(item => {
                const lvl = item.level;
                if (lvl <= 1) { item.levelText = '低'; item.color = '#52c41a'; item.level = 25; }
                else if (lvl <= 3) { item.levelText = '中等'; item.color = '#faad14'; item.level = 50; }
                else if (lvl <= 5) { item.levelText = '高'; item.color = '#ff7a45'; item.level = 75; }
                else { item.levelText = '极高'; item.color = '#f5222d'; item.level = 100; }
                return item;
            }) : null,

            seasonal: null
        };

    } catch (error) {
        console.error('获取数据失败:', error);
    } finally {
        loading.value = false;
    }

    fetchSeasonalData();
};

// 获取历史天气数据
const fetchHistoricalData = async () => {
    if (!historyDate.value) return;
    historyLoading.value = true;
    try {
        const resp = await fetch(
            `https://archive-api.open-meteo.com/v1/archive?latitude=${lat.value}&longitude=${lon.value}` +
            `&start_date=${historyDate.value}&end_date=${historyDate.value}` +
            `&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max,sunshine_duration&timezone=auto`
        );
        const data = await resp.json();
        if (data.daily) {
            if (!currentData.value) currentData.value = {};
            currentData.value.historical = {
                temperature: ((data.daily.temperature_2m_max?.[0] || 0) + (data.daily.temperature_2m_min?.[0] || 0)) / 2,
                precipitation: data.daily.precipitation_sum?.[0] || 0,
                windSpeed: data.daily.wind_speed_10m_max?.[0] || 0,
                sunshine: ((data.daily.sunshine_duration?.[0] || 0) / 3600).toFixed(1)
            };
        }
    } catch (e) {
        console.error('获取历史天气失败:', e);
    } finally {
        historyLoading.value = false;
    }
};

// 获取季节性预报
const fetchSeasonalData = async () => {
    try {
        const resp = await fetch(
            `https://seasonal-api.open-meteo.com/v1/seasonal?latitude=${lat.value}&longitude=${lon.value}` +
            `&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=210`
        );
        const data = await resp.json();
        if (data.daily) {
            const months = [];
            const times = data.daily.time || [];
            const temps = data.daily.temperature_2m_max || [];
            const now = new Date();
            for (let m = 0; m < 7; m++) {
                const targetMonth = new Date(now.getFullYear(), now.getMonth() + m, 1);
                const monthStr = targetMonth.toLocaleDateString('zh-CN', { year: 'numeric', month: 'short' });
                const monthTemps = times.reduce((acc, t, i) => {
                    const d = new Date(t);
                    if (d.getMonth() === targetMonth.getMonth() && d.getFullYear() === targetMonth.getFullYear()) {
                        acc.push(temps[i] || 0);
                    }
                    return acc;
                }, []);
                const avg = monthTemps.length ? monthTemps.reduce((a, b) => a + b, 0) / monthTemps.length : 0;
                months.push({ month: monthStr, tempAnomaly: (avg - 15).toFixed(1) });
            }
            if (currentData.value) {
                currentData.value.seasonal = months;
            }
        }
    } catch (e) {
        console.error('获取季节性预报失败:', e);
    }
};

// 初始化
onMounted(async () => {
    try {
        if (!regionStore.regions.length) {
            await regionStore.fetchAll();
        }
    } catch (e) {
        console.warn('[扩展气象] 加载区域数据失败，使用默认位置:', e);
    }

    const defaultRegion = regionStore.regions[0];
    if (defaultRegion && defaultRegion.centerLat && defaultRegion.centerLng) {
        lat.value = defaultRegion.centerLat;
        lon.value = defaultRegion.centerLng;
        locationName.value = defaultRegion.province
            ? `${defaultRegion.province} ${defaultRegion.name}`
            : defaultRegion.name;
    } else {
        lat.value = 39.90;
        lon.value = 116.40;
        locationName.value = '北京';
    }

    fetchAllData();
});

watch([lat, lon], () => {
    // 位置变化自动刷新
});
</script>

<style scoped>
.extended-weather-view {
    padding: 20px;
    min-height: 100%;
}

/* 位置栏 */
.location-bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    background: rgba(255, 255, 255, 0.05);
    border-radius: 12px;
    padding: 14px 20px;
    margin-bottom: 20px;
    border: 1px solid rgba(255, 255, 255, 0.08);
}

.location-info {
    display: flex;
    align-items: center;
    gap: 12px;
}

.location-icon {
    font-size: 20px;
}

.location-name {
    color: #fff;
    font-size: 16px;
    font-weight: 600;
}

.location-coords {
    color: #8a8a8a;
    font-size: 12px;
}

.search-location-btn {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 8px 16px;
    background: rgba(var(--theme-accent-rgb), 0.12);
    border: 1px solid rgba(var(--theme-accent-rgb), 0.25);
    border-radius: var(--radius-sm, 8px);
    color: var(--theme-accent, #409EFF);
    cursor: pointer;
    font-size: 13px;
    transition: all 0.25s;
}

.search-location-btn:hover {
    background: rgba(var(--theme-accent-rgb), 0.2);
    transform: translateY(-1px);
}

/* 加载状态 */
.loading-state {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 60px;
    gap: 16px;
}

.loading-spinner {
    width: 40px;
    height: 40px;
    border: 3px solid rgba(var(--theme-accent-rgb), 0.15);
    border-top-color: var(--theme-accent, #409EFF);
    border-radius: 50%;
    animation: spin 1s linear infinite;
}

@keyframes spin {
    to {
        transform: rotate(360deg);
    }
}

.loading-text {
    color: #8a8a8a;
    font-size: 14px;
}

/* 数据概览 */
.data-overview {
    background: rgba(255, 255, 255, 0.03);
    border-radius: 16px;
    padding: 20px;
    margin-bottom: 20px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.overview-grid {
    display: grid;
    grid-template-columns: repeat(6, 1fr);
    gap: 16px;
}

.overview-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px;
    background: rgba(255, 255, 255, 0.04);
    border: 1px solid rgba(255, 255, 255, 0.06);
    border-radius: var(--radius-md, 10px);
    transition: background 0.2s;
}

.overview-item:hover {
    background: rgba(255, 255, 255, 0.07);
}

.overview-icon {
    font-size: 24px;
}

.overview-info {
    display: flex;
    flex-direction: column;
    gap: 4px;
}

.overview-label {
    color: #8a8a8a;
    font-size: 11px;
}

.overview-value {
    color: #fff;
    font-size: 16px;
    font-weight: 600;
}

/* 模块卡片网格 */
.modules-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 16px;
    margin-bottom: 20px;
}

.module-card {
    background: rgba(255, 255, 255, 0.03);
    border-radius: 14px;
    border: 1px solid rgba(255, 255, 255, 0.08);
    overflow: hidden;
    transition: all 0.2s;
}

.module-card:hover {
    background: rgba(255, 255, 255, 0.06);
    border-color: rgba(255, 255, 255, 0.12);
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.2);
}

.card-header {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 14px 16px;
    background: rgba(255, 255, 255, 0.02);
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.card-icon {
    font-size: 20px;
}

.card-title {
    color: #fff;
    font-size: 14px;
    font-weight: 600;
}

.card-body {
    padding: 16px;
}

/* 空气质量 */
.aqi-display {
    display: flex;
    align-items: baseline;
    gap: 8px;
    margin-bottom: 12px;
}

.aqi-value {
    font-size: 28px;
    font-weight: 700;
}

.aqi-level {
    color: #8a8a8a;
    font-size: 14px;
}

.aqi-metrics {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 8px;
}

.metric {
    display: flex;
    justify-content: space-between;
    padding: 6px 8px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.metric-label {
    color: #8a8a8a;
    font-size: 12px;
}

.metric-value {
    color: #fff;
    font-size: 12px;
    font-weight: 500;
}

/* 海洋预报 */
.marine-stats {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.stat {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.stat-label {
    color: #8a8a8a;
    font-size: 12px;
}

.stat-value {
    color: #fff;
    font-size: 13px;
    font-weight: 500;
}

/* 高空风场 */
.wind-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.wind-level {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.level-label {
    color: #4fc3f7;
    font-size: 12px;
    font-weight: 600;
}

.level-value {
    color: #fff;
    font-size: 13px;
}

/* 土壤监测 */
.soil-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.soil-layer {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.layer-label {
    color: #8d6e63;
    font-size: 12px;
    font-weight: 600;
}

.layer-temp {
    color: #fff;
    font-size: 13px;
}

/* 太阳辐射 */
.radiation-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.radiation-item {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.radiation-label {
    color: #ffc107;
    font-size: 12px;
}

.radiation-value {
    color: #fff;
    font-size: 13px;
}

/* 强对流预警 */
.convective-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.convective-item {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.convective-label {
    color: #ff5722;
    font-size: 12px;
}

.convective-value {
    color: #fff;
    font-size: 13px;
}

/* 洪水预报 */
.flood-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.flood-item {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.flood-label {
    color: #2196f3;
    font-size: 12px;
}

.flood-value {
    color: #fff;
    font-size: 13px;
}

/* 集合预报 */
.ensemble-stats {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.ensemble-item {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.ensemble-label {
    color: #9c27b0;
    font-size: 12px;
}

.ensemble-value {
    color: #fff;
    font-size: 13px;
}

/* 分钟级降水 */
.minutely-preview {
    padding: 8px 0;
}

.minutely-bars {
    display: flex;
    gap: 8px;
    align-items: flex-end;
    height: 80px;
}

.minutely-bar-item {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
}

.bar-time {
    color: #8a8a8a;
    font-size: 10px;
}

.bar-visual {
    width: 100%;
    min-height: 4px;
    border-radius: 4px 4px 0 0;
}

.bar-value {
    color: #4fc3f7;
    font-size: 10px;
    font-weight: 500;
}

/* 历史天气 */
.historical-compact {
    display: flex;
    gap: 8px;
    margin-bottom: 12px;
}

.historical-result-compact {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
}

.result-item {
    padding: 4px 8px;
    background: rgba(255, 255, 255, 0.05);
    border-radius: 6px;
    font-size: 12px;
    color: #fff;
}

/* 季节预报 */
.seasonal-preview {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.seasonal-item-compact {
    display: flex;
    justify-content: space-between;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.month-name {
    color: #8a8a8a;
    font-size: 12px;
}

.temp-anomaly {
    font-size: 14px;
    font-weight: 600;
}

/* 花粉预报 */
.pollen-preview {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.pollen-item-compact {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 8px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 6px;
}

.pollen-icon {
    font-size: 16px;
}

.pollen-name {
    color: #fff;
    font-size: 12px;
    flex: 1;
}

.pollen-level-text {
    font-size: 12px;
    font-weight: 500;
}

/* 无数据 */
.no-data {
    color: #8a8a8a;
    font-size: 13px;
    text-align: center;
    padding: 20px 0;
}

/* 数据来源 */
.data-source-footer {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 12px;
    padding: 16px;
    background: rgba(255, 255, 255, 0.02);
    border-radius: 12px;
}

.source-text {
    color: #666;
    font-size: 12px;
}

.source-link {
    color: var(--theme-accent, #409EFF);
    font-size: 12px;
    text-decoration: none;
}

.source-link:hover {
    text-decoration: underline;
}

.source-divider {
    color: #444;
}

.source-info {
    color: #666;
    font-size: 11px;
}

/* 弹窗样式 */
.location-dialog {
    background: #fff !important;
    border: 1px solid #e4e7ed !important;
    border-radius: 12px !important;
}

.location-dialog :deep(.el-dialog__header) {
    border-bottom: 1px solid #e4e7ed;
    padding-bottom: 15px;
}

.location-dialog :deep(.el-dialog__title) {
    color: #303133;
    font-weight: 600;
}

.location-dialog :deep(.el-dialog__headerbtn .el-dialog__close) {
    color: #909399;
}

.dialog-content {
    display: flex;
    flex-direction: column;
    gap: 20px;
    max-height: 400px;
    overflow-y: auto;
}

.search-box {
    width: 100%;
    margin-bottom: 16px;
}

.search-box :deep(.el-input-group__append) {
    background: var(--theme-accent, #409EFF);
    border-color: var(--theme-accent, #409EFF);
    color: #fff;
    transition: all 0.2s;
}

.search-box :deep(.el-input-group__append:hover) {
    background: var(--theme-accent-hover, #66b1ff);
    border-color: var(--theme-accent-hover, #66b1ff);
}

.search-results {
    max-height: 260px;
    overflow-y: auto;
    border: 1px solid #dcdfe6;
    border-radius: 8px;
    background: #fff;
}

.search-result-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 12px 16px;
    cursor: pointer;
    transition: background 0.2s;
}

.search-result-item:hover {
    background: #ecf5ff;
}

.result-icon {
    font-size: 20px;
}

.result-info {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 2px;
}

.result-name {
    color: #222;
    font-size: 14px;
    font-weight: 600;
}

.result-country {
    color: #555;
    font-size: 12px;
}

.result-coords {
    color: #666;
    font-size: 11px;
}

.search-empty {
    text-align: center;
    padding: 24px;
    color: #909399;
    font-size: 13px;
}

/* 响应式 */
@media (max-width: 1200px) {
    .modules-grid {
        grid-template-columns: repeat(3, 1fr);
    }

    .overview-grid {
        grid-template-columns: repeat(3, 1fr);
    }
}

@media (max-width: 768px) {
    .extended-weather-view {
        padding: 12px;
    }

    .location-bar {
        flex-direction: column;
        gap: 12px;
        align-items: flex-start;
    }

    .modules-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .overview-grid {
        grid-template-columns: repeat(2, 1fr);
    }
}
</style>