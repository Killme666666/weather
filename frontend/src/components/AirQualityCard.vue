<template>
    <div class="air-quality-card" :style="{ '--aqi-color': aqiColor }">
        <!-- 头部 -->
        <div class="aqi-header">
            <div class="aqi-icon-wrapper" :style="{ background: aqiColor + '20' }">
                <span class="aqi-icon">🌬️</span>
            </div>
            <div class="aqi-title">
                <h4>空气质量监测</h4>
                <p class="aqi-level" :style="{ color: aqiColor }">{{ aqiLevel }}</p>
            </div>
            <div class="aqi-value-badge" :style="{ background: aqiColor }">
                <span class="aqi-number">{{ displayAqi }}</span>
                <span class="aqi-label">{{ activeAqiType === 'european' ? 'EU AQI' : 'US AQI' }}</span>
            </div>
        </div>

        <!-- AQI类型切换 -->
        <div class="aqi-type-tabs">
            <button v-for="tab in aqiTypes" :key="tab.key" :class="['type-tab', { active: activeAqiType === tab.key }]"
                @click="activeAqiType = tab.key">
                <span class="tab-icon">{{ tab.icon }}</span>
                <span class="tab-label">{{ tab.label }}</span>
            </button>
        </div>

        <!-- 污染物雷达图 -->
        <div class="aqi-radar-section">
            <div class="radar-chart-wrapper">
                <div ref="radarChartRef" class="radar-chart"></div>
            </div>
            <div class="radar-legend">
                <div class="legend-item" v-for="(item, index) in pollutantData" :key="index"
                    :class="{ 'legend-highlight': item.value > item.threshold }">
                    <span class="legend-icon">{{ item.icon }}</span>
                    <span class="legend-name">{{ item.name }}</span>
                    <span class="legend-value">{{ item.value ? item.value.toFixed(1) : '--' }}</span>
                    <span class="legend-unit">{{ item.unit }}</span>
                    <span class="legend-status" :style="{ color: item.color }">{{ item.level }}</span>
                </div>
            </div>
        </div>

        <!-- 主要指标卡片 -->
        <div class="aqi-main-metrics">
            <div class="metric-card primary" v-for="(item, index) in mainPollutants" :key="index">
                <div class="metric-icon-wrapper" :style="{ background: item.color + '15' }">
                    <span class="metric-icon">{{ item.icon }}</span>
                </div>
                <div class="metric-info">
                    <span class="metric-label">{{ item.name }}</span>
                    <span class="metric-value" :style="{ color: item.color }">
                        {{ item.value ? item.value.toFixed(1) : '--' }}
                    </span>
                    <span class="metric-unit">{{ item.unit }}</span>
                </div>
                <div class="metric-bar">
                    <div class="bar-fill"
                        :style="{ width: Math.min((item.value || 0) / item.max * 100, 100) + '%', background: item.color }">
                    </div>
                </div>
                <div class="metric-level">{{ item.level }}</div>
            </div>
        </div>

        <!-- 扩展指标 -->
        <div class="aqi-extended" v-if="showExtended">
            <div class="extended-grid">
                <div class="extended-item" v-for="(item, index) in extendedMetrics" :key="index">
                    <span class="extended-icon">{{ item.icon }}</span>
                    <span class="extended-label">{{ item.name }}</span>
                    <span class="extended-value">{{ item.value || '--' }}</span>
                    <span class="extended-unit">{{ item.unit }}</span>
                    <span class="extended-level" :style="{ color: item.color }">{{ item.level }}</span>
                </div>
            </div>
        </div>

        <!-- 花粉监控 -->
        <div class="pollen-section" v-if="showExtended">
            <h5>花粉监控</h5>
            <div class="pollen-grid">
                <div class="pollen-item" v-for="(item, index) in pollenData" :key="index">
                    <span class="pollen-icon">{{ item.icon }}</span>
                    <span class="pollen-name">{{ item.name }}</span>
                    <span class="pollen-value" :style="{ color: item.color }">{{ item.level }}</span>
                </div>
            </div>
        </div>

        <!-- 24小时趋势图 -->
        <div class="aqi-chart" v-if="hourlyData && hourlyData.length">
            <div class="chart-header">
                <h5>24小时趋势</h5>
                <div class="chart-tabs">
                    <button v-for="tab in chartTabs" :key="tab.key"
                        :class="['chart-tab', { active: activeChartTab === tab.key }]"
                        @click="activeChartTab = tab.key">
                        {{ tab.label }}
                    </button>
                </div>
            </div>
            <div ref="chartRef" class="chart-container"></div>
        </div>

        <!-- AQI等级条 -->
        <div class="aqi-scale">
            <div class="scale-track">
                <div class="scale-segment" v-for="(seg, i) in scaleSegments" :key="i"
                    :style="{ background: seg.color, width: seg.width + '%' }">
                </div>
                <div class="scale-marker" :style="{ left: Math.min(displayAqi / 5, 100) + '%' }"></div>
            </div>
            <div class="scale-labels">
                <span v-for="seg in scaleSegments" :key="seg.label">{{ seg.label }}</span>
            </div>
        </div>

        <!-- 健康建议 -->
        <div class="health-advice" :style="{ borderColor: aqiColor + '40' }">
            <div class="advice-icon">{{ healthAdvice.icon }}</div>
            <div class="advice-content">
                <h6>健康建议</h6>
                <p>{{ healthAdvice.text }}</p>
            </div>
        </div>

        <!-- 更新时间 -->
        <div class="aqi-footer">
            <span class="update-time" v-if="time">
                <span class="time-icon">🕐</span>
                更新时间: {{ formatTime(time) }}
            </span>
            <button class="toggle-extended" @click="showExtended = !showExtended">
                {{ showExtended ? '收起详情' : '查看更多' }}
            </button>
        </div>

        <!-- 数据来源 -->
        <div class="data-source">
            <span class="source-label">数据来源：</span>
            <a href="https://open-meteo.com/en/docs/air-quality-api" target="_blank" class="source-link">
                Open-Meteo Air Quality API (CAMS)
            </a>
        </div>
    </div>
</template>

<script setup>
/* eslint-disable no-undef */
import { ref, computed, onMounted, watch, nextTick } from 'vue';
import * as echarts from 'echarts';

const props = defineProps({
    aqi: { type: Number, default: 0 },
    europeanAqi: { type: Number, default: 0 },
    usAqi: { type: Number, default: 0 },
    pm25: { type: Number, default: 0 },
    pm10: { type: Number, default: 0 },
    o3: { type: Number, default: 0 },
    no2: { type: Number, default: 0 },
    so2: { type: Number, default: 0 },
    co: { type: Number, default: 0 },
    uvIndex: { type: Number, default: 0 },
    visibility: { type: Number, default: 0 },
    pollenLevel: { type: Number, default: 0 },
    dust: { type: Number, default: 0 },
    ammonia: { type: Number, default: 0 },
    alderPollen: { type: Number, default: 0 },
    birchPollen: { type: Number, default: 0 },
    grassPollen: { type: Number, default: 0 },
    mugwortPollen: { type: Number, default: 0 },
    olivePollen: { type: Number, default: 0 },
    ragweedPollen: { type: Number, default: 0 },
    level: { type: String, default: '优' },
    color: { type: String, default: '#52c41a' },
    time: { type: String, default: '' },
    hourlyData: { type: Array, default: () => [] }
});

const chartRef = ref(null);
const radarChartRef = ref(null);
const showExtended = ref(false);
const activeChartTab = ref('aqi');
const activeAqiType = ref('european');
let chart = null;
let radarChart = null;

const aqiTypes = [
    { key: 'european', label: '欧洲AQI', icon: '🇪🇺' },
    { key: 'us', label: '美国AQI', icon: '🇺🇸' }
];

const chartTabs = [
    { key: 'aqi', label: 'AQI' },
    { key: 'pm25', label: 'PM2.5' },
    { key: 'pm10', label: 'PM10' },
    { key: 'o3', label: 'O3' }
];

const displayAqi = computed(() => {
    if (activeAqiType.value === 'european' && props.europeanAqi) return props.europeanAqi;
    if (activeAqiType.value === 'us' && props.usAqi) return props.usAqi;
    return props.aqi;
});

const aqiLevel = computed(() => {
    const aqi = displayAqi.value;
    if (activeAqiType.value === 'european') {
        if (aqi <= 20) return '优';
        if (aqi <= 40) return '良';
        if (aqi <= 60) return '中等';
        if (aqi <= 80) return '较差';
        if (aqi <= 100) return '差';
        return '极差';
    }
    return props.level;
});

const aqiColor = computed(() => {
    const aqi = displayAqi.value;
    if (activeAqiType.value === 'european') {
        if (aqi <= 20) return '#52c41a';
        if (aqi <= 40) return '#73d13d';
        if (aqi <= 60) return '#faad14';
        if (aqi <= 80) return '#ff7a45';
        if (aqi <= 100) return '#f5222d';
        return '#cf1322';
    }
    return props.color;
});

const scaleSegments = computed(() => {
    if (activeAqiType.value === 'european') {
        return [
            { label: '优', color: '#52c41a', width: 20 },
            { label: '良', color: '#73d13d', width: 20 },
            { label: '中等', color: '#faad14', width: 20 },
            { label: '较差', color: '#ff7a45', width: 20 },
            { label: '差', color: '#f5222d', width: 10 },
            { label: '极差', color: '#cf1322', width: 10 }
        ];
    }
    return [
        { label: '优', color: '#52c41a', width: 16.7 },
        { label: '良', color: '#faad14', width: 16.7 },
        { label: '轻度', color: '#fa8c16', width: 16.7 },
        { label: '中度', color: '#f5222d', width: 16.7 },
        { label: '重度', color: '#cf1322', width: 16.7 },
        { label: '严重', color: '#800000', width: 16.5 }
    ];
});

const pollutantData = computed(() => [
    { name: 'PM2.5', icon: '💨', value: props.pm25, unit: 'μg/m³', max: 75, threshold: 35, color: getPollutantColor(props.pm25, 'pm25'), level: getPollutantLevel(props.pm25, 'pm25') },
    { name: 'PM10', icon: '🌫️', value: props.pm10, unit: 'μg/m³', max: 150, threshold: 50, color: getPollutantColor(props.pm10, 'pm10'), level: getPollutantLevel(props.pm10, 'pm10') },
    { name: 'O3', icon: '☀️', value: props.o3, unit: 'μg/m³', max: 200, threshold: 100, color: getPollutantColor(props.o3, 'o3'), level: getPollutantLevel(props.o3, 'o3') },
    { name: 'NO2', icon: '🏭', value: props.no2, unit: 'μg/m³', max: 200, threshold: 40, color: getPollutantColor(props.no2, 'no2'), level: getPollutantLevel(props.no2, 'no2') },
    { name: 'SO2', icon: '🔥', value: props.so2, unit: 'μg/m³', max: 150, threshold: 20, color: getPollutantColor(props.so2, 'so2'), level: getPollutantLevel(props.so2, 'so2') },
    { name: 'CO', icon: '💨', value: props.co, unit: 'mg/m³', max: 4, threshold: 2, color: getPollutantColor(props.co, 'co'), level: getPollutantLevel(props.co, 'co') }
]);

const mainPollutants = computed(() => [
    { name: 'PM2.5', icon: '💨', value: props.pm25, unit: 'μg/m³', max: 75, color: getPollutantColor(props.pm25, 'pm25'), level: getPollutantLevel(props.pm25, 'pm25') },
    { name: 'PM10', icon: '🌫️', value: props.pm10, unit: 'μg/m³', max: 150, color: getPollutantColor(props.pm10, 'pm10'), level: getPollutantLevel(props.pm10, 'pm10') },
    { name: 'O3', icon: '☀️', value: props.o3, unit: 'μg/m³', max: 200, color: getPollutantColor(props.o3, 'o3'), level: getPollutantLevel(props.o3, 'o3') }
]);

const extendedMetrics = computed(() => [
    { name: 'UV指数', icon: '🌞', value: props.uvIndex, unit: '', color: getUVColor(props.uvIndex), level: getUVLevel(props.uvIndex) },
    { name: '能见度', icon: '👁️', value: props.visibility ? (props.visibility / 1000).toFixed(1) : '--', unit: 'km', color: '#1890ff', level: getVisibilityLevel(props.visibility) },
    { name: '沙尘', icon: '🏜️', value: props.dust ? props.dust.toFixed(1) : '--', unit: 'μg/m³', color: '#d48806', level: getDustLevel(props.dust) },
    { name: '氨气', icon: '🧪', value: props.ammonia ? props.ammonia.toFixed(2) : '--', unit: 'μg/m³', color: '#722ed1', level: '' }
]);

const pollenData = computed(() => [
    { name: '桤木', icon: '🌳', value: props.alderPollen, color: getPollenColor(props.alderPollen), level: getPollenLevel(props.alderPollen) },
    { name: '桦树', icon: '🌲', value: props.birchPollen, color: getPollenColor(props.birchPollen), level: getPollenLevel(props.birchPollen) },
    { name: '草类', icon: '🌿', value: props.grassPollen, color: getPollenColor(props.grassPollen), level: getPollenLevel(props.grassPollen) },
    { name: '艾蒿', icon: '🌾', value: props.mugwortPollen, color: getPollenColor(props.mugwortPollen), level: getPollenLevel(props.mugwortPollen) },
    { name: '橄榄', icon: '🫒', value: props.olivePollen, color: getPollenColor(props.olivePollen), level: getPollenLevel(props.olivePollen) },
    { name: '豚草', icon: '🌱', value: props.ragweedPollen, color: getPollenColor(props.ragweedPollen), level: getPollenLevel(props.ragweedPollen) }
]);

const healthAdvice = computed(() => {
    const aqi = displayAqi.value;
    if (activeAqiType.value === 'european') {
        if (aqi <= 20) return { icon: '😊', text: '空气质量优，适宜户外活动，可正常进行各类运动。' };
        if (aqi <= 40) return { icon: '🙂', text: '空气质量良，可正常户外活动，敏感人群减少长时间高强度户外运动。' };
        if (aqi <= 60) return { icon: '😷', text: '中等空气质量，敏感人群应减少户外运动，儿童、老人及心脏病患者应避免长时间户外活动。' };
        if (aqi <= 80) return { icon: '😨', text: '较差空气质量，应减少户外活动，外出时佩戴口罩，关闭门窗。' };
        if (aqi <= 100) return { icon: '😱', text: '差空气质量，应避免户外活动，外出时佩戴N95口罩，室内开启空气净化器。' };
        return { icon: '☠️', text: '极差空气质量，应停止所有户外活动，紧闭门窗，外出必须佩戴专业防护口罩。' };
    }
    if (aqi <= 50) return { icon: '😊', text: '空气质量优，适宜户外活动，可正常进行各类运动。' };
    if (aqi <= 100) return { icon: '🙂', text: '空气质量良，可正常户外活动，敏感人群减少长时间高强度户外运动。' };
    if (aqi <= 150) return { icon: '😷', text: '轻度污染，敏感人群应减少户外运动，儿童、老人及心脏病患者应避免长时间户外活动。' };
    if (aqi <= 200) return { icon: '😨', text: '中度污染，应减少户外活动，外出时佩戴口罩，关闭门窗。' };
    if (aqi <= 300) return { icon: '😱', text: '重度污染，应避免户外活动，外出时佩戴N95口罩，室内开启空气净化器。' };
    return { icon: '☠️', text: '严重污染，应停止所有户外活动，紧闭门窗，外出必须佩戴专业防护口罩。' };
});

const getPollutantColor = (value, type) => {
    if (!value) return '#999';
    const thresholds = {
        pm25: [35, 75, 115, 150, 250],
        pm10: [50, 150, 250, 350, 420],
        o3: [100, 160, 215, 265, 800],
        no2: [40, 80, 180, 280, 565],
        so2: [20, 80, 250, 350, 500],
        co: [2, 4, 14, 24, 36]
    };
    const colors = ['#52c41a', '#faad14', '#fa8c16', '#f5222d', '#cf1322', '#800000'];
    const t = thresholds[type] || thresholds.pm25;
    for (let i = 0; i < t.length; i++) {
        if (value <= t[i]) return colors[i];
    }
    return colors[5];
};

const getPollutantLevel = (value, type) => {
    if (!value) return '';
    const thresholds = {
        pm25: [35, 75, 115, 150, 250],
        pm10: [50, 150, 250, 350, 420],
        o3: [100, 160, 215, 265, 800],
        no2: [40, 80, 180, 280, 565],
        so2: [20, 80, 250, 350, 500],
        co: [2, 4, 14, 24, 36]
    };
    const levels = ['优', '良', '轻度', '中度', '重度', '严重'];
    const t = thresholds[type] || thresholds.pm25;
    for (let i = 0; i < t.length; i++) {
        if (value <= t[i]) return levels[i];
    }
    return levels[5];
};

const getUVColor = (uv) => {
    if (!uv) return '#999';
    if (uv <= 2) return '#52c41a';
    if (uv <= 5) return '#faad14';
    if (uv <= 7) return '#fa8c16';
    if (uv <= 10) return '#f5222d';
    return '#cf1322';
};

const getUVLevel = (uv) => {
    if (!uv) return '';
    if (uv <= 2) return '低';
    if (uv <= 5) return '中等';
    if (uv <= 7) return '高';
    if (uv <= 10) return '很高';
    return '极高';
};

const getVisibilityLevel = (vis) => {
    if (!vis) return '';
    const km = vis / 1000;
    if (km >= 10) return '优';
    if (km >= 5) return '良';
    if (km >= 2) return '中';
    return '差';
};

const getDustLevel = (dust) => {
    if (!dust) return '';
    if (dust <= 20) return '低';
    if (dust <= 50) return '中等';
    if (dust <= 100) return '高';
    return '很高';
};

const getPollenColor = (level) => {
    if (!level) return '#999';
    if (level <= 1) return '#52c41a';
    if (level <= 3) return '#faad14';
    if (level <= 5) return '#fa8c16';
    return '#f5222d';
};

const getPollenLevel = (level) => {
    if (!level) return '无';
    if (level <= 1) return '低';
    if (level <= 3) return '中等';
    if (level <= 5) return '高';
    return '很高';
};

const formatTime = (timeStr) => {
    if (!timeStr) return '';
    const date = new Date(timeStr);
    return `${date.getHours()}:00`;
};

const initRadarChart = () => {
    if (!radarChartRef.value) return;

    radarChart = echarts.init(radarChartRef.value);

    const indicator = [
        { name: 'PM2.5', max: 75 },
        { name: 'PM10', max: 150 },
        { name: 'O3', max: 200 },
        { name: 'NO2', max: 200 },
        { name: 'SO2', max: 150 },
        { name: 'CO', max: 4 }
    ];

    const data = [
        [props.pm25 || 0, props.pm10 || 0, props.o3 || 0, props.no2 || 0, props.so2 || 0, props.co || 0]
    ];

    const option = {
        tooltip: {
            trigger: 'item',
            backgroundColor: 'rgba(0, 0, 0, 0.8)',
            borderColor: 'transparent',
            textStyle: { color: '#fff' }
        },
        radar: {
            indicator: indicator,
            shape: 'polygon',
            splitNumber: 4,
            axisName: {
                color: '#999',
                fontSize: 11
            },
            splitLine: {
                lineStyle: {
                    color: 'rgba(255, 255, 255, 0.1)'
                }
            },
            splitArea: {
                show: true,
                areaStyle: {
                    color: ['rgba(255, 255, 255, 0.02)', 'rgba(255, 255, 255, 0.04)']
                }
            },
            axisLine: {
                lineStyle: {
                    color: 'rgba(255, 255, 255, 0.15)'
                }
            }
        },
        series: [{
            type: 'radar',
            symbol: 'circle',
            symbolSize: 6,
            lineStyle: {
                width: 2,
                color: aqiColor.value
            },
            areaStyle: {
                color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                    { offset: 0, color: aqiColor.value + '60' },
                    { offset: 1, color: aqiColor.value + '10' }
                ])
            },
            itemStyle: {
                color: aqiColor.value
            },
            data: data
        }]
    };

    radarChart.setOption(option);
};

const initChart = () => {
    if (!chartRef.value || !props.hourlyData || !props.hourlyData.length) return;

    chart = echarts.init(chartRef.value);

    const times = props.hourlyData.map(d => {
        const date = new Date(d.time);
        return `${date.getHours()}:00`;
    });

    const getData = () => {
        switch (activeChartTab.value) {
            case 'pm25': return props.hourlyData.map(d => d.pm25);
            case 'pm10': return props.hourlyData.map(d => d.pm10);
            case 'o3': return props.hourlyData.map(d => d.o3);
            default: return props.hourlyData.map(d => d.aqi);
        }
    };

    const getLineColor = () => {
        switch (activeChartTab.value) {
            case 'pm25': return '#722ed1';
            case 'pm10': return '#13c2c2';
            case 'o3': return '#fa8c16';
            default: return '#1890ff';
        }
    };

    const option = {
        tooltip: {
            trigger: 'axis',
            backgroundColor: 'rgba(0, 0, 0, 0.8)',
            borderColor: 'transparent',
            textStyle: { color: '#fff' }
        },
        grid: {
            left: '3%',
            right: '4%',
            bottom: '3%',
            top: '10%',
            containLabel: true
        },
        xAxis: {
            type: 'category',
            data: times,
            axisLine: { lineStyle: { color: 'rgba(255,255,255,0.2)' } },
            axisLabel: { color: '#999', interval: 3 }
        },
        yAxis: {
            type: 'value',
            axisLine: { show: false },
            splitLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } },
            axisLabel: { color: '#999' }
        },
        series: [{
            type: 'line',
            data: getData(),
            smooth: true,
            symbol: 'none',
            lineStyle: { width: 2, color: getLineColor() },
            areaStyle: {
                color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                    { offset: 0, color: getLineColor() + '40' },
                    { offset: 1, color: getLineColor() + '05' }
                ])
            }
        }]
    };

    chart.setOption(option);
};

watch(() => activeChartTab.value, () => {
    nextTick(() => {
        if (chart) chart.dispose();
        initChart();
    });
});

watch(() => activeAqiType.value, () => {
    nextTick(() => {
        if (radarChart) radarChart.dispose();
        initRadarChart();
    });
});

watch(() => props.hourlyData, () => {
    nextTick(() => {
        if (chart) chart.dispose();
        initChart();
    });
}, { deep: true });

watch(() => [props.pm25, props.pm10, props.o3, props.no2, props.so2, props.co], () => {
    nextTick(() => {
        if (radarChart) radarChart.dispose();
        initRadarChart();
    });
}, { deep: true });

onMounted(() => {
    nextTick(() => {
        initChart();
        initRadarChart();
    });
    window.addEventListener('resize', () => {
        if (chart) chart.resize();
        if (radarChart) radarChart.resize();
    });
});
</script>

<style scoped>
.air-quality-card {
    background: rgba(255, 255, 255, 0.05);
    border-radius: 20px;
    padding: 24px;
    backdrop-filter: blur(10px);
    border: 1px solid rgba(255, 255, 255, 0.1);
}

.aqi-header {
    display: flex;
    align-items: center;
    gap: 16px;
    margin-bottom: 20px;
}

.aqi-icon-wrapper {
    width: 52px;
    height: 52px;
    border-radius: 16px;
    display: flex;
    align-items: center;
    justify-content: center;
}

.aqi-icon {
    font-size: 28px;
}

.aqi-title {
    flex: 1;
}

.aqi-title h4 {
    margin: 0;
    color: #fff;
    font-size: 18px;
    font-weight: 600;
}

.aqi-level {
    margin: 4px 0 0;
    font-size: 14px;
    font-weight: 600;
}

.aqi-value-badge {
    width: 68px;
    height: 68px;
    border-radius: 20px;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    color: #fff;
    box-shadow: 0 4px 12px rgba(0, 0, 0, 0.2);
}

.aqi-number {
    font-size: 26px;
    font-weight: 700;
    line-height: 1;
}

.aqi-label {
    font-size: 11px;
    opacity: 0.8;
    margin-top: 2px;
}

/* AQI类型切换 */
.aqi-type-tabs {
    display: flex;
    gap: 8px;
    margin-bottom: 20px;
}

.type-tab {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 16px;
    background: rgba(255, 255, 255, 0.08);
    border: 1px solid rgba(255, 255, 255, 0.1);
    border-radius: 12px;
    color: #999;
    cursor: pointer;
    transition: all 0.2s;
}

.type-tab.active {
    background: rgba(24, 144, 255, 0.2);
    border-color: rgba(24, 144, 255, 0.3);
    color: #fff;
}

.tab-icon {
    font-size: 16px;
}

.tab-label {
    font-size: 13px;
}

/* 雷达图区域 */
.aqi-radar-section {
    display: flex;
    gap: 20px;
    margin-bottom: 24px;
    padding: 20px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 16px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.radar-chart-wrapper {
    flex: 0 0 200px;
}

.radar-chart {
    width: 200px;
    height: 200px;
}

.radar-legend {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.legend-item {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 8px 12px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 8px;
    transition: all 0.2s;
}

.legend-item.legend-highlight {
    background: rgba(245, 34, 45, 0.1);
    border: 1px solid rgba(245, 34, 45, 0.2);
}

.legend-icon {
    font-size: 18px;
}

.legend-name {
    color: #999;
    font-size: 13px;
    min-width: 45px;
}

.legend-value {
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    min-width: 40px;
}

.legend-unit {
    color: #666;
    font-size: 11px;
    min-width: 35px;
}

.legend-status {
    font-size: 12px;
    font-weight: 500;
    margin-left: auto;
}

/* 主要指标 */
.aqi-main-metrics {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 16px;
    margin-bottom: 20px;
}

.metric-card {
    padding: 16px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 16px;
    border: 1px solid rgba(255, 255, 255, 0.06);
    display: flex;
    flex-direction: column;
    gap: 12px;
}

.metric-icon-wrapper {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
}

.metric-icon {
    font-size: 20px;
}

.metric-info {
    display: flex;
    flex-direction: column;
    gap: 4px;
}

.metric-label {
    color: #999;
    font-size: 12px;
}

.metric-value {
    font-size: 28px;
    font-weight: 700;
    line-height: 1;
}

.metric-unit {
    color: #666;
    font-size: 11px;
}

.metric-bar {
    height: 6px;
    background: rgba(255, 255, 255, 0.1);
    border-radius: 3px;
    overflow: hidden;
}

.bar-fill {
    height: 100%;
    border-radius: 3px;
    transition: width 0.5s ease;
}

.metric-level {
    color: #999;
    font-size: 11px;
    text-align: center;
}

/* 扩展指标 */
.aqi-extended {
    margin-bottom: 20px;
}

.extended-grid {
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 12px;
}

.extended-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 8px;
    padding: 16px 12px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 12px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.extended-icon {
    font-size: 24px;
}

.extended-label {
    color: #999;
    font-size: 11px;
}

.extended-value {
    color: #fff;
    font-size: 18px;
    font-weight: 600;
}

.extended-unit {
    color: #666;
    font-size: 10px;
}

.extended-level {
    font-size: 12px;
    font-weight: 500;
}

/* 花粉监控 */
.pollen-section {
    margin-bottom: 20px;
}

.pollen-section h5 {
    margin: 0 0 12px;
    color: #fff;
    font-size: 15px;
    font-weight: 500;
}

.pollen-grid {
    display: grid;
    grid-template-columns: repeat(6, 1fr);
    gap: 10px;
}

.pollen-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 6px;
    padding: 12px 8px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 10px;
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.pollen-icon {
    font-size: 20px;
}

.pollen-name {
    color: #999;
    font-size: 11px;
}

.pollen-value {
    font-size: 13px;
    font-weight: 600;
}

/* 图表 */
.aqi-chart {
    margin-bottom: 20px;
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
    font-size: 14px;
    font-weight: 500;
}

.chart-tabs {
    display: flex;
    gap: 8px;
}

.chart-tab {
    padding: 5px 14px;
    background: rgba(255, 255, 255, 0.1);
    border: none;
    border-radius: 8px;
    color: #999;
    font-size: 12px;
    cursor: pointer;
    transition: all 0.2s;
}

.chart-tab.active {
    background: #1890ff;
    color: #fff;
}

.chart-container {
    width: 100%;
    height: 180px;
}

/* 等级条 */
.aqi-scale {
    margin-bottom: 16px;
}

.scale-track {
    height: 8px;
    border-radius: 4px;
    display: flex;
    overflow: hidden;
    position: relative;
}

.scale-segment {
    height: 100%;
}

.scale-marker {
    position: absolute;
    top: -4px;
    width: 16px;
    height: 16px;
    background: #fff;
    border-radius: 50%;
    transform: translateX(-50%);
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3);
    transition: left 0.5s ease;
}

.scale-labels {
    display: flex;
    justify-content: space-between;
    margin-top: 8px;
}

.scale-labels span {
    color: #666;
    font-size: 10px;
}

/* 健康建议 */
.health-advice {
    display: flex;
    gap: 16px;
    padding: 16px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 12px;
    border: 1px solid;
    margin-bottom: 16px;
}

.advice-icon {
    font-size: 32px;
}

.advice-content {
    flex: 1;
}

.advice-content h6 {
    margin: 0 0 8px;
    color: #fff;
    font-size: 14px;
    font-weight: 600;
}

.advice-content p {
    margin: 0;
    color: rgba(255, 255, 255, 0.7);
    font-size: 13px;
    line-height: 1.6;
}

/* 底部 */
.aqi-footer {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
}

.update-time {
    color: #666;
    font-size: 12px;
    display: flex;
    align-items: center;
    gap: 6px;
}

.time-icon {
    font-size: 14px;
}

.toggle-extended {
    padding: 6px 16px;
    background: rgba(255, 255, 255, 0.1);
    border: none;
    border-radius: 8px;
    color: #1890ff;
    font-size: 12px;
    cursor: pointer;
    transition: all 0.2s;
}

.toggle-extended:hover {
    background: rgba(255, 255, 255, 0.15);
}

/* 数据来源 */
.data-source {
    text-align: center;
    padding: 10px;
    background: rgba(255, 255, 255, 0.02);
    border-radius: 10px;
}

.source-label {
    color: #666;
    font-size: 11px;
}

.source-link {
    color: #1890ff;
    font-size: 11px;
    text-decoration: none;
    margin: 0 6px;
}

.source-link:hover {
    text-decoration: underline;
}

@media (max-width: 768px) {
    .aqi-radar-section {
        flex-direction: column;
    }

    .radar-chart-wrapper {
        flex: none;
        display: flex;
        justify-content: center;
    }

    .aqi-main-metrics {
        grid-template-columns: 1fr;
    }

    .extended-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .pollen-grid {
        grid-template-columns: repeat(3, 1fr);
    }
}
</style>
