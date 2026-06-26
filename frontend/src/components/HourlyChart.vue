<template>
    <div class="hourly-chart-container">
        <div class="chart-header">
            <h4>{{ title }}</h4>
            <div class="chart-legend">
                <span v-for="(item, index) in legendItems" :key="index" class="legend-item">
                    <span class="legend-dot" :style="{ backgroundColor: item.color }"></span>
                    {{ item.label }}
                </span>
            </div>
        </div>
        <div ref="chartRef" class="chart-body"></div>
    </div>
</template>

<script setup>
import { ref, onMounted, watch, nextTick } from 'vue';
import * as echarts from 'echarts';

const props = defineProps({
    title: { type: String, default: '24小时预报' },
    timeData: { type: Array, default: () => [] },
    series: {
        type: Array,
        default: () => []
        // [{ name: '温度', data: [], color: '#ff6b6b', unit: '°C' }]
    },
    height: { type: Number, default: 300 }
});

const chartRef = ref(null);
let chart = null;

const legendItems = ref([]);

const initChart = () => {
    if (!chartRef.value) return;

    chart = echarts.init(chartRef.value);

    const option = {
        tooltip: {
            trigger: 'axis',
            backgroundColor: 'rgba(0, 0, 0, 0.8)',
            borderColor: 'transparent',
            textStyle: { color: '#fff' },
            formatter: function (params) {
                let html = `<div style="font-weight:bold;margin-bottom:5px">${params[0].axisValue}</div>`;
                params.forEach(p => {
                    html += `<div>${p.marker} ${p.seriesName}: ${p.value}${props.series[p.seriesIndex]?.unit || ''}</div>`;
                });
                return html;
            }
        },
        grid: {
            left: '3%',
            right: '4%',
            bottom: '3%',
            top: '15%',
            containLabel: true
        },
        xAxis: {
            type: 'category',
            data: props.timeData.map(t => {
                const date = new Date(t);
                return `${date.getHours()}:00`;
            }),
            axisLine: { lineStyle: { color: '#rgba(255,255,255,0.2)' } },
            axisLabel: { color: '#999', interval: 2 }
        },
        yAxis: {
            type: 'value',
            axisLine: { show: false },
            splitLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } },
            axisLabel: { color: '#999' }
        },
        series: props.series.map(s => ({
            name: s.name,
            type: 'line',
            data: s.data,
            smooth: true,
            symbol: 'circle',
            symbolSize: 6,
            lineStyle: { width: 2, color: s.color },
            itemStyle: { color: s.color },
            areaStyle: {
                color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                    { offset: 0, color: s.color + '40' },
                    { offset: 1, color: s.color + '05' }
                ])
            }
        }))
    };

    chart.setOption(option);

    // 更新图例
    legendItems.value = props.series.map(s => ({
        label: s.name,
        color: s.color
    }));
};

watch(() => [props.timeData, props.series], () => {
    nextTick(() => {
        if (chart) {
            chart.dispose();
        }
        initChart();
    });
}, { deep: true });

onMounted(() => {
    nextTick(() => {
        initChart();
    });

    window.addEventListener('resize', () => {
        chart?.resize();
    });
});
</script>

<style scoped>
.hourly-chart-container {
    background: rgba(255, 255, 255, 0.05);
    border-radius: 12px;
    padding: 16px;
    backdrop-filter: blur(10px);
}

.chart-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
}

.chart-header h4 {
    margin: 0;
    color: #fff;
    font-size: 16px;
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

.legend-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
}

.chart-body {
    width: 100%;
    height: v-bind(height + 'px');
}
</style>
