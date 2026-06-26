<template>
    <div class="historical-compare-card">
        <div class="compare-header">
            <div class="compare-icon">📊</div>
            <div class="compare-title">
                <h4>历史对比</h4>
                <p class="compare-subtitle">与去年同期天气对比</p>
            </div>
            <div class="compare-tabs">
                <button v-for="tab in tabs" :key="tab.key" :class="['tab-btn', { active: activeTab === tab.key }]"
                    @click="activeTab = tab.key">
                    {{ tab.label }}
                </button>
            </div>
        </div>

        <div class="compare-summary" v-if="summary">
            <div class="summary-item">
                <span class="summary-label">今年均温</span>
                <span class="summary-value current">{{ summary.currentAvg?.toFixed(1) || '--' }}°C</span>
            </div>
            <div class="summary-item">
                <span class="summary-label">去年均温</span>
                <span class="summary-value">{{ summary.lastYearAvg?.toFixed(1) || '--' }}°C</span>
            </div>
            <div class="summary-item">
                <span class="summary-label">温差</span>
                <span class="summary-value" :class="diffClass">{{ summary.diff?.toFixed(1) || '--' }}°C</span>
            </div>
        </div>

        <div ref="chartRef" class="chart-container"></div>

        <div class="compare-legend">
            <span class="legend-item">
                <span class="legend-dot" style="background: #1890ff"></span>
                今年
            </span>
            <span class="legend-item">
                <span class="legend-dot" style="background: #faad14"></span>
                去年同期
            </span>
        </div>
    </div>
</template>

<script setup>
import { ref, computed, onMounted, watch, nextTick } from 'vue';
import * as echarts from 'echarts';

const props = defineProps({
    currentData: { type: Object, default: null },
    lastYearData: { type: Object, default: null }
});

const chartRef = ref(null);
let chart = null;
const activeTab = ref('temp');

const tabs = [
    { key: 'temp', label: '温度' },
    { key: 'precip', label: '降水' },
    { key: 'wind', label: '风速' }
];

const summary = computed(() => {
    if (!props.currentData?.tempMax || !props.lastYearData?.tempMax) return null;

    const currentAvg = props.currentData.tempMax.reduce((a, b) => a + b, 0) / props.currentData.tempMax.length;
    const lastYearAvg = props.lastYearData.tempMax.reduce((a, b) => a + b, 0) / props.lastYearData.tempMax.length;

    return {
        currentAvg,
        lastYearAvg,
        diff: currentAvg - lastYearAvg
    };
});

const diffClass = computed(() => {
    if (!summary.value?.diff) return '';
    return summary.value.diff > 0 ? 'warmer' : 'cooler';
});

const initChart = () => {
    if (!chartRef.value) return;

    chart = echarts.init(chartRef.value);
    updateChart();
};

const updateChart = () => {
    if (!chart) return;

    const current = props.currentData;
    const lastYear = props.lastYearData;

    if (!current || !lastYear) return;

    let currentSeries, lastYearSeries, yAxisName;

    switch (activeTab.value) {
        case 'temp':
            currentSeries = current.tempMax;
            lastYearSeries = lastYear.tempMax;
            yAxisName = '温度(°C)';
            break;
        case 'precip':
            currentSeries = current.precipitation;
            lastYearSeries = lastYear.precipitation;
            yAxisName = '降水(mm)';
            break;
        case 'wind':
            currentSeries = current.windMax;
            lastYearSeries = lastYear.windMax;
            yAxisName = '风速(km/h)';
            break;
    }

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
            data: current.dates?.map(d => {
                const date = new Date(d);
                return `${date.getMonth() + 1}/${date.getDate()}`;
            }) || [],
            axisLine: { lineStyle: { color: 'rgba(255,255,255,0.2)' } },
            axisLabel: { color: '#999' }
        },
        yAxis: {
            type: 'value',
            name: yAxisName,
            nameTextStyle: { color: '#999' },
            axisLine: { show: false },
            splitLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } },
            axisLabel: { color: '#999' }
        },
        series: [
            {
                name: '今年',
                type: 'line',
                data: currentSeries,
                smooth: true,
                symbol: 'circle',
                symbolSize: 6,
                lineStyle: { width: 2, color: '#1890ff' },
                itemStyle: { color: '#1890ff' }
            },
            {
                name: '去年同期',
                type: 'line',
                data: lastYearSeries,
                smooth: true,
                symbol: 'circle',
                symbolSize: 6,
                lineStyle: { width: 2, color: '#faad14', type: 'dashed' },
                itemStyle: { color: '#faad14' }
            }
        ]
    };

    chart.setOption(option, true);
};

watch(activeTab, () => {
    updateChart();
});

watch(() => [props.currentData, props.lastYearData], () => {
    nextTick(() => updateChart());
}, { deep: true });

onMounted(() => {
    nextTick(() => initChart());
    window.addEventListener('resize', () => chart?.resize());
});
</script>

<style scoped>
.historical-compare-card {
    background: rgba(255, 255, 255, 0.05);
    border-radius: 16px;
    padding: 20px;
    backdrop-filter: blur(10px);
    border: 1px solid rgba(255, 255, 255, 0.1);
}

.compare-header {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 16px;
}

.compare-icon {
    font-size: 32px;
}

.compare-title {
    flex: 1;
}

.compare-title h4 {
    margin: 0;
    color: #fff;
    font-size: 16px;
}

.compare-subtitle {
    margin: 4px 0 0;
    color: #999;
    font-size: 12px;
}

.compare-tabs {
    display: flex;
    gap: 8px;
}

.tab-btn {
    padding: 6px 12px;
    background: rgba(255, 255, 255, 0.1);
    border: none;
    border-radius: 6px;
    color: #999;
    cursor: pointer;
    font-size: 12px;
    transition: all 0.3s;
}

.tab-btn.active {
    background: #1890ff;
    color: #fff;
}

.compare-summary {
    display: flex;
    gap: 20px;
    margin-bottom: 16px;
    padding: 12px;
    background: rgba(255, 255, 255, 0.03);
    border-radius: 8px;
}

.summary-item {
    flex: 1;
    text-align: center;
}

.summary-label {
    display: block;
    color: #999;
    font-size: 12px;
    margin-bottom: 4px;
}

.summary-value {
    color: #fff;
    font-size: 16px;
    font-weight: 600;
}

.summary-value.current {
    color: #1890ff;
}

.summary-value.warmer {
    color: #f5222d;
}

.summary-value.cooler {
    color: #52c41a;
}

.chart-container {
    width: 100%;
    height: 250px;
}

.compare-legend {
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
