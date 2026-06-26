<template>
    <div class="multi-model-card">
        <div class="model-header">
            <div class="model-icon">🔄</div>
            <div class="model-title">
                <h4>多模型对比</h4>
                <p class="model-subtitle">不同气象模型预测对比</p>
            </div>
        </div>

        <div class="model-cards">
            <div v-for="model in models" :key="model.id" :class="['model-card', { active: activeModel === model.id }]"
                @click="activeModel = model.id">
                <div class="model-name">{{ model.name }}</div>
                <div class="model-source">{{ model.source }}</div>
                <div class="model-value">{{ model.value?.toFixed(1) || '--' }}°C</div>
            </div>
        </div>

        <div ref="chartRef" class="chart-container"></div>

        <div class="model-legend">
            <span v-for="model in models" :key="model.id" class="legend-item">
                <span class="legend-dot" :style="{ background: model.color }"></span>
                {{ model.name }}
            </span>
        </div>
    </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, nextTick } from 'vue';
import * as echarts from 'echarts';

const props = defineProps({
    forecastData: { type: Object, default: null }
});

const chartRef = ref(null);
let chart = null;
const activeModel = ref('gfs');

const models = computed(() => {
    if (!props.forecastData) return [];

    return [
        {
            id: 'gfs',
            name: 'GFS',
            source: 'NOAA 美国',
            color: '#1890ff',
            value: props.forecastData.gfs?.current
        },
        {
            id: 'icon',
            name: 'ICON',
            source: 'DWD 德国',
            color: '#52c41a',
            value: props.forecastData.icon?.current
        },
        {
            id: 'ecmwf',
            name: 'ECMWF',
            source: '欧洲中心',
            color: '#faad14',
            value: props.forecastData.ecmwf?.current
        }
    ];
});

const initChart = () => {
    if (!chartRef.value || !props.forecastData) return;

    chart = echarts.init(chartRef.value);
    updateChart();
};

const updateChart = () => {
    if (!chart || !props.forecastData) return;

    const times = props.forecastData.times || [];

    const option = {
        tooltip: {
            trigger: 'axis',
            backgroundColor: 'rgba(0, 0, 0, 0.8)',
            borderColor: 'transparent',
            textStyle: { color: '#fff' },
            formatter: function (params) {
                let html = `<div style="font-weight:bold;margin-bottom:5px">${params[0].axisValue}</div>`;
                params.forEach(p => {
                    html += `<div>${p.marker} ${p.seriesName}: ${p.value?.toFixed(1) || '--'}°C</div>`;
                });
                return html;
            }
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
            axisLabel: { color: '#999', interval: 2 }
        },
        yAxis: {
            type: 'value',
            name: '温度(°C)',
            nameTextStyle: { color: '#999' },
            axisLine: { show: false },
            splitLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } },
            axisLabel: { color: '#999' }
        },
        series: models.value.map(model => ({
            name: model.name,
            type: 'line',
            data: props.forecastData[model.id]?.hourly || [],
            smooth: true,
            symbol: 'none',
            lineStyle: {
                width: activeModel.value === model.id ? 3 : 1.5,
                color: model.color,
                opacity: activeModel.value === model.id ? 1 : 0.5
            },
            itemStyle: { color: model.color }
        }))
    };

    chart.setOption(option, true);
};

watch(activeModel, () => {
    updateChart();
});

watch(() => props.forecastData, () => {
    nextTick(() => updateChart());
}, { deep: true });

onMounted(() => {
    nextTick(() => initChart());
    window.addEventListener('resize', () => chart?.resize());
});
</script>

<style scoped>
.multi-model-card {
    background: rgba(255, 255, 255, 0.05);
    border-radius: 16px;
    padding: 20px;
    backdrop-filter: blur(10px);
    border: 1px solid rgba(255, 255, 255, 0.1);
}

.model-header {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 16px;
}

.model-icon {
    font-size: 32px;
}

.model-title h4 {
    margin: 0;
    color: #fff;
    font-size: 16px;
}

.model-subtitle {
    margin: 4px 0 0;
    color: #999;
    font-size: 12px;
}

.model-cards {
    display: flex;
    gap: 12px;
    margin-bottom: 16px;
}

.model-card {
    flex: 1;
    padding: 12px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 8px;
    cursor: pointer;
    transition: all 0.3s;
    border: 2px solid transparent;
}

.model-card:hover {
    background: rgba(255, 255, 255, 0.05);
}

.model-card.active {
    border-color: #1890ff;
    background: rgba(24, 144, 255, 0.1);
}

.model-name {
    color: #fff;
    font-size: 14px;
    font-weight: 600;
}

.model-source {
    color: #999;
    font-size: 11px;
    margin: 2px 0 8px;
}

.model-value {
    color: #fff;
    font-size: 20px;
    font-weight: 700;
}

.chart-container {
    width: 100%;
    height: 250px;
}

.model-legend {
    display: flex;
    justify-content: center;
    gap: 20px;
    margin-top: 12px;
}

.legend-item {
    display: flex;
    align-items: center;
    gap: 6px;
    color: #999;
    font-size: 12px;
}

.legend-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
}
</style>
