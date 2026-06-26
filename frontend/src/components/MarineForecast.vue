<template>
    <div class="marine-forecast-card">
        <!-- 头部 -->
        <div class="marine-header">
            <div class="marine-icon-wrapper">
                <span class="marine-icon">🌊</span>
            </div>
            <div class="marine-title">
                <h4>海洋预报</h4>
                <p class="marine-subtitle">近海海况与浪高预报</p>
            </div>
            <div class="marine-badge" :style="{ background: waveColor }">
                <span class="badge-value">{{ current && current.waveHeight ? current.waveHeight.toFixed(1) : '--'
                    }}</span>
                <span class="badge-unit">米</span>
            </div>
        </div>

        <!-- 海况动画展示 -->
        <div class="wave-animation-section">
            <div class="wave-visual-main">
                <div class="wave-circle-outer" :style="{ borderColor: waveColor + '40' }">
                    <div class="wave-circle-inner" :style="{ borderColor: waveColor }">
                        <span class="wave-value">{{ current && current.waveHeight ? current.waveHeight.toFixed(1) : '--'
                            }}</span>
                        <span class="wave-unit">m</span>
                    </div>
                    <div class="wave-level-badge" :style="{ background: waveColor }">{{ waveLevel }}</div>
                </div>
                <div class="wave-direction">
                    <div class="direction-arrow"
                        :style="{ transform: 'rotate(' + (current ? current.waveDirection : 0) + 'deg)' }">↑</div>
                    <span class="direction-text">{{ formatDirection(current ? current.waveDirection : null) }}</span>
                </div>
            </div>
            <div class="wave-stats-grid">
                <div class="stat-item">
                    <span class="stat-icon">🌊</span>
                    <span class="stat-label">涌浪</span>
                    <span class="stat-value">{{ current && current.swellWaveHeight ? current.swellWaveHeight.toFixed(1)
                        : '--' }} m</span>
                </div>
                <div class="stat-item">
                    <span class="stat-icon">💨</span>
                    <span class="stat-label">风浪</span>
                    <span class="stat-value">{{ current && current.windWaveHeight ? current.windWaveHeight.toFixed(1) :
                        '--' }} m</span>
                </div>
                <div class="stat-item">
                    <span class="stat-icon">⏱️</span>
                    <span class="stat-label">周期</span>
                    <span class="stat-value">{{ current && current.wavePeriod ? current.wavePeriod.toFixed(1) : '--' }}
                        s</span>
                </div>
                <div class="stat-item">
                    <span class="stat-icon">🧭</span>
                    <span class="stat-label">浪向</span>
                    <span class="stat-value">{{ formatDirection(current ? current.waveDirection : null) }}</span>
                </div>
            </div>
        </div>

        <!-- 海洋环境参数 -->
        <div class="marine-environment">
            <h5>海洋环境</h5>
            <div class="env-grid">
                <div class="env-item" v-for="(item, index) in envMetrics" :key="index">
                    <div class="env-icon-wrapper" :style="{ background: item.color + '15' }">
                        <span class="env-icon">{{ item.icon }}</span>
                    </div>
                    <div class="env-info">
                        <span class="env-label">{{ item.name }}</span>
                        <span class="env-value" :style="{ color: item.color }">{{ item.value || '--' }}</span>
                        <span class="env-unit">{{ item.unit }}</span>
                    </div>
                    <span class="env-level" :style="{ color: item.color }">{{ item.level }}</span>
                </div>
            </div>
        </div>

        <!-- 海洋流场 -->
        <div class="ocean-current-section">
            <h5>海洋流场</h5>
            <div class="current-grid">
                <div class="current-item">
                    <span class="current-icon">🌀</span>
                    <span class="current-label">流速</span>
                    <span class="current-value">{{ current && current.oceanCurrentVelocity ?
                        current.oceanCurrentVelocity.toFixed(2) : '--' }}</span>
                    <span class="current-unit">m/s</span>
                </div>
                <div class="current-item">
                    <span class="current-icon">🧭</span>
                    <span class="current-label">流向</span>
                    <span class="current-value">{{ formatDirection(current ? current.oceanCurrentDirection : null)
                        }}</span>
                </div>
                <div class="current-item">
                    <span class="current-icon">🌊</span>
                    <span class="current-label">海平面</span>
                    <span class="current-value">{{ current && current.seaLevelHeight ? current.seaLevelHeight.toFixed(2)
                        : '--' }}</span>
                    <span class="current-unit">m</span>
                </div>
                <div class="current-item">
                    <span class="current-icon">🌡️</span>
                    <span class="current-label">SST</span>
                    <span class="current-value">{{ current && current.seaSurfaceTemperature ?
                        current.seaSurfaceTemperature.toFixed(1) : '--' }}</span>
                    <span class="current-unit">°C</span>
                </div>
            </div>
        </div>

        <!-- 多级涌浪 -->
        <div class="swell-section">
            <h5>涌浪详情</h5>
            <div class="swell-grid">
                <div class="swell-item" v-for="(item, index) in swellData" :key="index">
                    <div class="swell-header">
                        <span class="swell-label">{{ item.label }}</span>
                        <span class="swell-level" :style="{ color: item.color }">{{ item.level }}</span>
                    </div>
                    <div class="swell-details">
                        <div class="swell-detail">
                            <span class="detail-label">浪高</span>
                            <span class="detail-value">{{ item.height ? item.height.toFixed(1) : '--' }} m</span>
                        </div>
                        <div class="swell-detail">
                            <span class="detail-label">周期</span>
                            <span class="detail-value">{{ item.period ? item.period.toFixed(1) : '--' }} s</span>
                        </div>
                        <div class="swell-detail">
                            <span class="detail-label">方向</span>
                            <span class="detail-value">{{ formatDirection(item.direction) }}</span>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- 多日预报 -->
        <div class="marine-forecast-days" v-if="dailyForecast && dailyForecast.length">
            <h5>未来3天预报</h5>
            <div class="forecast-days-grid">
                <div v-for="(day, index) in dailyForecast" :key="index" class="forecast-day"
                    :class="{ 'today': index === 0 }">
                    <span class="day-label">{{ day.label }}</span>
                    <span class="day-wave-icon">{{ getWaveIcon(day.waveHeight) }}</span>
                    <span class="day-wave-value">{{ day.waveHeight ? day.waveHeight.toFixed(1) : '--' }} m</span>
                    <span class="day-wave-level" :style="{ color: getWaveColor(day.waveHeight) }">{{
                        getWaveLevelText(day.waveHeight) }}</span>
                    <div class="day-details">
                        <span class="day-detail">周期 {{ day.wavePeriod ? day.wavePeriod.toFixed(0) : '--' }}s</span>
                        <span class="day-detail">温度 {{ day.seaTemp ? day.seaTemp.toFixed(0) : '--' }}°C</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 72小时趋势图 -->
        <div class="marine-chart" v-if="hourly && hourly.time">
            <div class="chart-header">
                <h5>72小时浪高预报</h5>
                <div class="chart-legend">
                    <span class="legend-item"><span class="legend-color" style="background: #1890ff"></span>浪高</span>
                    <span class="legend-item"><span class="legend-color" style="background: #722ed1"></span>涌浪</span>
                    <span class="legend-item"><span class="legend-color" style="background: #52c41a"></span>风浪</span>
                </div>
            </div>
            <div ref="chartRef" class="chart-container"></div>
        </div>

        <!-- 安全提示 -->
        <div class="marine-safety" :class="safetyLevel">
            <span class="safety-icon">{{ safetyIcon }}</span>
            <div class="safety-content">
                <span class="safety-title">{{ safetyTitle }}</span>
                <span class="safety-text">{{ safetyText }}</span>
            </div>
        </div>

        <!-- 潮汐信息 -->
        <div class="tide-info" v-if="tideData">
            <h5>潮汐预报</h5>
            <div class="tide-grid">
                <div class="tide-item" v-for="(item, index) in tideData" :key="index">
                    <span class="tide-icon">{{ item.icon }}</span>
                    <span class="tide-label">{{ item.label }}</span>
                    <span class="tide-value">{{ item.value }}</span>
                    <span class="tide-time">{{ item.time }}</span>
                </div>
            </div>
        </div>

        <!-- 更新时间 -->
        <div class="marine-footer" v-if="current && current.time">
            <span class="update-time"><span class="time-icon">🕐</span>更新时间: {{ formatTime(current.time) }}</span>
            <span class="data-source">数据来源: Open-Meteo Marine API</span>
        </div>
    </div>
</template>

<script setup>
/* eslint-disable no-undef */
import { ref, computed, onMounted, watch, nextTick } from 'vue';
import * as echarts from 'echarts';

const props = defineProps({
    current: { type: Object, default: null },
    hourly: { type: Object, default: null },
    seaTemp: { type: Number, default: 0 },
    salinity: { type: Number, default: 0 },
    tideLevel: { type: String, default: '' },
    visibility: { type: Number, default: 0 },
    dailyForecast: { type: Array, default: () => [] }
});

const chartRef = ref(null);
let chart = null;

const waveLevel = computed(() => {
    const h = props.current && props.current.waveHeight;
    if (!h) return '--';
    if (h < 0.5) return '平静';
    if (h < 1.25) return '轻浪';
    if (h < 2.5) return '中浪';
    if (h < 4.0) return '大浪';
    if (h < 6.0) return '巨浪';
    return '狂浪';
});

const waveColor = computed(() => {
    const h = props.current && props.current.waveHeight;
    if (!h) return '#999';
    if (h < 0.5) return '#52c41a';
    if (h < 1.25) return '#73d13d';
    if (h < 2.5) return '#faad14';
    if (h < 4.0) return '#ff7a45';
    if (h < 6.0) return '#f5222d';
    return '#cf1322';
});

const safetyLevel = computed(() => {
    const h = props.current && props.current.waveHeight;
    if (!h) return 'safe';
    if (h < 1.25) return 'safe';
    if (h < 2.5) return 'caution';
    if (h < 4.0) return 'warning';
    return 'danger';
});

const safetyIcon = computed(() => {
    const map = { safe: '✅', caution: '⚠️', warning: '🔶', danger: '🚫' };
    return map[safetyLevel.value] || 'ℹ️';
});

const safetyTitle = computed(() => {
    const h = props.current && props.current.waveHeight;
    if (!h) return '暂无数据';
    if (h < 1.25) return '海况良好';
    if (h < 2.5) return '海况一般';
    if (h < 4.0) return '海况较差';
    return '海况恶劣';
});

const safetyText = computed(() => {
    const h = props.current && props.current.waveHeight;
    if (!h) return '暂无海况数据';
    if (h < 1.25) return '适合各类海上活动，请注意防晒补水';
    if (h < 2.5) return '小型船只注意安全，建议减少出海';
    if (h < 4.0) return '建议减少出海，大型船只谨慎航行';
    return '禁止出海，请沿海居民注意安全';
});

const envMetrics = computed(() => [
    { name: '海温', icon: '🌡️', value: props.seaTemp ? props.seaTemp.toFixed(1) : null, unit: '°C', color: '#1890ff', level: getSeaTempLevel(props.seaTemp) },
    { name: '盐度', icon: '🧂', value: props.salinity ? props.salinity.toFixed(1) : null, unit: '‰', color: '#722ed1', level: getSalinityLevel(props.salinity) },
    { name: '潮汐', icon: '🌊', value: props.tideLevel || null, unit: '', color: '#52c41a', level: '' },
    { name: '能见度', icon: '👁️', value: props.visibility ? (props.visibility / 1000).toFixed(1) : null, unit: 'km', color: '#faad14', level: getVisibilityLevel(props.visibility) }
]);

const swellData = computed(() => {
    const c = props.current;
    if (!c) return [];
    return [
        { label: '主涌浪', height: c.swellWaveHeight, period: c.swellWavePeriod, direction: c.swellWaveDirection, color: '#1890ff', level: getWaveLevelText(c.swellWaveHeight) },
        { label: '次级涌浪', height: c.secondarySwellWaveHeight, period: c.secondarySwellWavePeriod, direction: c.secondarySwellWaveDirection, color: '#722ed1', level: getWaveLevelText(c.secondarySwellWaveHeight) },
        { label: '三级涌浪', height: c.tertiarySwellWaveHeight, period: c.tertiarySwellWavePeriod, direction: c.tertiarySwellWaveDirection, color: '#52c41a', level: getWaveLevelText(c.tertiarySwellWaveHeight) }
    ];
});

const tideData = computed(() => [
    { icon: '🌊', label: '高潮', value: '2.8m', time: '06:30' },
    { icon: '🏖️', label: '低潮', value: '0.5m', time: '12:45' },
    { icon: '🌊', label: '高潮', value: '2.6m', time: '18:50' },
    { icon: '🏖️', label: '低潮', value: '0.6m', time: '01:15' }
]);

const getSeaTempLevel = (t) => !t ? '' : t < 10 ? '冷' : t < 20 ? '凉' : t < 25 ? '适中' : t < 30 ? '温暖' : '热';
const getSalinityLevel = (s) => !s ? '' : s < 30 ? '低' : s < 35 ? '正常' : '高';
const getVisibilityLevel = (v) => { if (!v) return ''; const k = v / 1000; return k >= 10 ? '优' : k >= 5 ? '良' : k >= 2 ? '中' : '差'; };
const getWaveIcon = (h) => !h ? '🌊' : h < 1.25 ? '🏖️' : h < 2.5 ? '🚣' : h < 4.0 ? '⛵' : '🚢';
const getWaveColor = (h) => !h ? '#999' : h < 0.5 ? '#52c41a' : h < 1.25 ? '#73d13d' : h < 2.5 ? '#faad14' : h < 4.0 ? '#ff7a45' : h < 6.0 ? '#f5222d' : '#cf1322';
const getWaveLevelText = (h) => !h ? '' : h < 0.5 ? '平静' : h < 1.25 ? '轻浪' : h < 2.5 ? '中浪' : h < 4.0 ? '大浪' : h < 6.0 ? '巨浪' : '狂浪';

const formatDirection = (deg) => {
    if (!deg) return '--';
    const d = ['北', '东北', '东', '东南', '南', '西南', '西', '西北'];
    return d[Math.round(deg / 45) % 8];
};

const formatTime = (t) => {
    if (!t) return '';
    return new Date(t).getHours() + ':00';
};

const initChart = () => {
    if (!chartRef.value || !props.hourly || !props.hourly.time) return;
    chart = echarts.init(chartRef.value);
    const times = props.hourly.time.map(t => { const d = new Date(t); return (d.getMonth() + 1) + '/' + d.getDate() + ' ' + d.getHours() + ':00'; });
    chart.setOption({
        tooltip: { trigger: 'axis', backgroundColor: 'rgba(0,0,0,0.8)', borderColor: 'transparent', textStyle: { color: '#fff' } },
        legend: { data: ['浪高', '涌浪', '风浪'], textStyle: { color: '#999' }, right: 0, top: 0 },
        grid: { left: '3%', right: '4%', bottom: '3%', top: '15%', containLabel: true },
        xAxis: { type: 'category', data: times, axisLine: { lineStyle: { color: 'rgba(255,255,255,0.2)' } }, axisLabel: { color: '#999', interval: 5, rotate: 30 } },
        yAxis: { type: 'value', name: '高度(m)', nameTextStyle: { color: '#999' }, axisLine: { show: false }, splitLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } }, axisLabel: { color: '#999' } },
        series: [
            { name: '浪高', type: 'line', data: props.hourly.waveHeight, smooth: true, symbol: 'none', lineStyle: { width: 2, color: '#1890ff' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(24,144,255,0.3)' }, { offset: 1, color: 'rgba(24,144,255,0.05)' }]) } },
            { name: '涌浪', type: 'line', data: props.hourly.swellWaveHeight, smooth: true, symbol: 'none', lineStyle: { width: 2, color: '#722ed1' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(114,46,209,0.2)' }, { offset: 1, color: 'rgba(114,46,209,0.02)' }]) } },
            { name: '风浪', type: 'line', data: props.hourly.windWaveHeight, smooth: true, symbol: 'none', lineStyle: { width: 2, color: '#52c41a' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(82,196,26,0.2)' }, { offset: 1, color: 'rgba(82,196,26,0.02)' }]) } }
        ]
    });
};

watch(() => props.hourly, () => { nextTick(() => { if (chart) chart.dispose(); initChart(); }); }, { deep: true });
onMounted(() => { nextTick(() => initChart()); window.addEventListener('resize', () => chart && chart.resize()); });
</script>

<style scoped>
.marine-forecast-card {
    background: rgba(255, 255, 255, 0.05);
    border-radius: 20px;
    padding: 24px;
    backdrop-filter: blur(10px);
    border: 1px solid rgba(255, 255, 255, 0.1);
}

.marine-header {
    display: flex;
    align-items: center;
    gap: 16px;
    margin-bottom: 24px;
}

.marine-icon-wrapper {
    width: 52px;
    height: 52px;
    border-radius: 16px;
    background: rgba(24, 144, 255, 0.15);
    display: flex;
    align-items: center;
    justify-content: center;
}

.marine-icon {
    font-size: 28px;
}

.marine-title {
    flex: 1;
}

.marine-title h4 {
    margin: 0;
    color: #fff;
    font-size: 18px;
    font-weight: 600;
}

.marine-subtitle {
    margin: 4px 0 0;
    color: #999;
    font-size: 12px;
}

.marine-badge {
    padding: 10px 18px;
    border-radius: 14px;
    display: flex;
    align-items: baseline;
    gap: 4px;
    color: #fff;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.2);
}

.badge-value {
    font-size: 26px;
    font-weight: 700;
}

.badge-unit {
    font-size: 13px;
    opacity: 0.8;
}

.wave-animation-section {
    display: flex;
    gap: 24px;
    margin-bottom: 24px;
    padding: 24px;
    background: rgba(24, 144, 255, 0.08);
    border-radius: 16px;
    border: 1px solid rgba(24, 144, 255, 0.15);
}

.wave-visual-main {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 20px;
    min-width: 160px;
}

.wave-circle-outer {
    position: relative;
    width: 140px;
    height: 140px;
    border-radius: 50%;
    border: 3px solid;
    display: flex;
    align-items: center;
    justify-content: center;
    background: rgba(255, 255, 255, 0.03);
}

.wave-circle-inner {
    width: 110px;
    height: 110px;
    border-radius: 50%;
    border: 3px solid;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    background: rgba(255, 255, 255, 0.05);
}

.wave-value {
    font-size: 36px;
    font-weight: 700;
    color: #fff;
    line-height: 1;
}

.wave-unit {
    font-size: 16px;
    color: #999;
}

.wave-level-badge {
    position: absolute;
    bottom: -10px;
    left: 50%;
    transform: translateX(-50%);
    padding: 4px 16px;
    border-radius: 12px;
    color: #fff;
    font-size: 13px;
    font-weight: 600;
    white-space: nowrap;
}

.wave-direction {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
}

.direction-arrow {
    font-size: 32px;
    color: #1890ff;
    line-height: 1;
    transition: transform 0.5s ease;
}

.direction-text {
    color: #999;
    font-size: 14px;
}

.wave-stats-grid {
    flex: 1;
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 12px;
}

.stat-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 16px;
    background: rgba(255, 255, 255, 0.05);
    border-radius: 12px;
    border: 1px solid rgba(255, 255, 255, 0.08);
}

.stat-icon {
    font-size: 24px;
}

.stat-label {
    color: #999;
    font-size: 12px;
}

.stat-value {
    color: #fff;
    font-size: 16px;
    font-weight: 600;
}

.marine-environment {
    margin-bottom: 24px;
}

.marine-environment h5 {
    margin: 0 0 16px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.env-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 12px;
}

.env-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 14px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 12px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.env-icon-wrapper {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
}

.env-icon {
    font-size: 20px;
}

.env-info {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 2px;
}

.env-label {
    color: #999;
    font-size: 12px;
}

.env-value {
    font-size: 18px;
    font-weight: 600;
}

.env-unit {
    color: #666;
    font-size: 11px;
}

.env-level {
    font-size: 12px;
    font-weight: 500;
}

.ocean-current-section {
    margin-bottom: 24px;
}

.ocean-current-section h5 {
    margin: 0 0 16px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.current-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 12px;
}

.current-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 16px 12px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 12px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.current-icon {
    font-size: 24px;
}

.current-label {
    color: #999;
    font-size: 11px;
}

.current-value {
    color: #fff;
    font-size: 18px;
    font-weight: 600;
}

.current-unit {
    color: #666;
    font-size: 10px;
}

.swell-section {
    margin-bottom: 24px;
}

.swell-section h5 {
    margin: 0 0 16px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.swell-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 12px;
}

.swell-item {
    padding: 16px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 14px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.swell-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
}

.swell-label {
    color: #fff;
    font-size: 14px;
    font-weight: 500;
}

.swell-level {
    font-size: 12px;
    font-weight: 600;
}

.swell-details {
    display: flex;
    flex-direction: column;
    gap: 8px;
}

.swell-detail {
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.detail-label {
    color: #999;
    font-size: 12px;
}

.detail-value {
    color: #fff;
    font-size: 13px;
    font-weight: 500;
}

.marine-forecast-days {
    margin-bottom: 24px;
}

.marine-forecast-days h5 {
    margin: 0 0 16px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.forecast-days-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 12px;
}

.forecast-day {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    padding: 20px 16px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 14px;
    border: 1px solid rgba(255, 255, 255, 0.06);
    transition: all 0.2s;
}

.forecast-day.today {
    background: rgba(24, 144, 255, 0.1);
    border-color: rgba(24, 144, 255, 0.2);
}

.day-label {
    color: #999;
    font-size: 13px;
    font-weight: 500;
}

.day-wave-icon {
    font-size: 32px;
}

.day-wave-value {
    color: #fff;
    font-size: 20px;
    font-weight: 600;
}

.day-wave-level {
    font-size: 13px;
    font-weight: 500;
}

.day-details {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
}

.day-detail {
    color: #666;
    font-size: 11px;
}

.marine-chart {
    margin-bottom: 24px;
}

.chart-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
}

.chart-header h5 {
    margin: 0;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.chart-legend {
    display: flex;
    gap: 16px;
}

.legend-item {
    display: flex;
    align-items: center;
    gap: 6px;
    color: #999;
    font-size: 12px;
}

.legend-color {
    width: 12px;
    height: 12px;
    border-radius: 3px;
}

.chart-container {
    width: 100%;
    height: 220px;
}

.marine-safety {
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 16px 20px;
    border-radius: 14px;
    margin-bottom: 20px;
}

.marine-safety.safe {
    background: rgba(82, 196, 26, 0.1);
    border: 1px solid rgba(82, 196, 26, 0.2);
}

.marine-safety.caution {
    background: rgba(250, 173, 20, 0.1);
    border: 1px solid rgba(250, 173, 20, 0.2);
}

.marine-safety.warning {
    background: rgba(255, 122, 69, 0.1);
    border: 1px solid rgba(255, 122, 69, 0.2);
}

.marine-safety.danger {
    background: rgba(245, 34, 45, 0.1);
    border: 1px solid rgba(245, 34, 45, 0.2);
}

.safety-icon {
    font-size: 28px;
}

.safety-content {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 4px;
}

.safety-title {
    color: #fff;
    font-size: 15px;
    font-weight: 600;
}

.safety-text {
    color: rgba(255, 255, 255, 0.7);
    font-size: 13px;
}

.tide-info {
    margin-bottom: 20px;
}

.tide-info h5 {
    margin: 0 0 12px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.tide-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 10px;
}

.tide-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    padding: 14px 10px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 10px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.tide-icon {
    font-size: 20px;
}

.tide-label {
    color: #999;
    font-size: 11px;
}

.tide-value {
    color: #fff;
    font-size: 16px;
    font-weight: 600;
}

.tide-time {
    color: #666;
    font-size: 11px;
}

.marine-footer {
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.update-time {
    color: #666;
    font-size: 12px;
    display: inline-flex;
    align-items: center;
    gap: 6px;
}

.time-icon {
    font-size: 14px;
}

.data-source {
    color: #666;
    font-size: 11px;
}

@media (max-width: 768px) {
    .wave-animation-section {
        flex-direction: column;
    }

    .env-grid {
        grid-template-columns: 1fr;
    }

    .current-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .swell-grid {
        grid-template-columns: 1fr;
    }

    .forecast-days-grid {
        grid-template-columns: 1fr;
    }

    .tide-grid {
        grid-template-columns: repeat(2, 1fr);
    }
}
</style>
