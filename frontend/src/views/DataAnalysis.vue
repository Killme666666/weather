<template>
  <div class="analysis-container">
    <!-- 顶部指标统计卡片 -->
    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <div class="stat-card glass-card">
          <div class="icon-box blue"><el-icon>
              <Location />
            </el-icon></div>
          <div class="info">
            <span class="label">监测站点总数</span>
            <span class="value">{{ stationCount }}/10</span>
          </div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card glass-card">
          <div class="icon-box red"><el-icon>
              <Warning />
            </el-icon></div>
          <div class="info">
            <span class="label">实时预警数量</span>
            <span class="value glow-text-red">{{ alerts.length }}</span>
          </div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card glass-card">
          <div class="icon-box orange"><el-icon>
              <Odometer />
            </el-icon></div>
          <div class="info">
            <span class="label">全国最高气温</span>
            <span class="value">{{ peakTemp.val }} °C <span class="sub-city">({{ peakTemp.city }})</span></span>
          </div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card glass-card">
          <div class="icon-box green"><el-icon>
              <WindPower />
            </el-icon></div>
          <div class="info">
            <span class="label">全国最大风速</span>
            <span class="value">{{ peakWind.val }} m/s <span class="sub-city">({{ peakWind.city }})</span></span>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 中部主内容布局 -->
    <el-row :gutter="20" class="main-row">
      <!-- 左侧：控制中心与 Flink 实时预警 -->
      <el-col :span="8" class="flex-col">
        <!-- 控制中心 -->
        <div class="glass-card control-card card-padding">
          <div class="card-title">
            <el-icon>
              <Setting />
            </el-icon>
            <span>Flink 数据采集控制</span>
          </div>

          <div class="control-status">
            <span class="status-label">采集器状态：</span>
            <el-tag :type="status.running ? 'success' : 'danger'" effect="dark">
              {{ status.running ? '数据传输中(Kafka)' : '已停止' }}
            </el-tag>
          </div>
          <div class="control-status">
            <span class="status-label">HBase 连接中</span>
            <el-tag :type="status.hbaseReady ? 'success' : 'warning'" effect="dark">
              {{ status.hbaseReady ? '已就绪' : '后台连接中..' }}
            </el-tag>
          </div>

          <div class="control-btns">
            <el-button :type="status.running ? 'danger' : 'primary'" class="control-btn" @click="toggleSimulator">
              {{ status.running ? '停止数据采集' : '开启数据采集' }}
            </el-button>

            <div class="test-mode-section">
              <span class="status-label">异常天气注入测试</span>
              <el-switch v-model="status.testAlertMode" active-text="注入" inactive-text="正常" @change="toggleTestMode"
                :disabled="!status.running" />
            </div>
            <p class="helper-text">
              * 开启数据采集后，后端将通过实时天气 API 抓取各城市数据并推送到 Kafka；开启“异常天气注入”可随机注入极端温度或风速以测试 Flink 的实时告警链路。 </p>
          </div>
        </div>

        <!-- Flink 实时预警 -->
        <div class="glass-card alerts-card card-padding flex-1">
          <div class="card-title glow-red">
            <el-icon class="pulse-icon">
              <WarningFilled />
            </el-icon>
            <span>Flink 实时极端天气预警日志</span>
          </div>
          <div class="alert-list-container">
            <div v-for="item in alerts" :key="item.timestamp + '_' + item.stationId + '_' + item.alertType"
              class="alert-item">
              <div class="alert-header">
                <span class="alert-badge"
                  :class="item.alertType === '高温告警' ? 'high-temp' : item.alertType === '大风告警' ? 'high-wind' : 'low-temp'">
                  {{ item.alertType }}
                </span>
                <span class="alert-time">{{ formatTime(item.timestamp) }}</span>
              </div>
              <div class="alert-body">{{ item.message }}</div>
            </div>
            <div v-if="alerts.length === 0" class="no-alerts">
              <el-icon size="40">
                <CircleCheck />
              </el-icon>
              <p>暂无异常天气告警，一切正常</p>
            </div>
          </div>
        </div>
      </el-col>

      <!-- 右侧：站点观测列表与趋势图-->
      <el-col :span="16" class="flex-col">
        <!-- 实时站点表-->
        <div class="glass-card monitor-card card-padding flex-1">
          <div class="card-title">
            <el-icon>
              <Monitor />
            </el-icon>
            <span>气象监测站实时数据(HBase 实时</span>
            <span class="update-pulse" v-if="status.running">● Live</span>
          </div>

          <el-table :data="realtimeData" class="glass-table" row-key="stationId" height="260" highlight-current-row
            @row-click="handleSelectCity" v-loading="loading">
            <el-table-column prop="stationId" label="站点ID" width="90" />
            <el-table-column prop="cityName" label="城市" width="110" />
            <el-table-column prop="temperature" label="气温 (°C)" width="120">
              <template #default="scope">
                <span :class="getTempClass(scope.row.temperature)">
                  {{ scope.row.temperature }} °C
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="windSpeed" label="风速(m/s)" width="120">
              <template #default="scope">
                <span :class="{ 'warning-text': scope.row.windSpeed >= 20.0 }">
                  {{ scope.row.windSpeed }} m/s
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="humidity" label="湿度 (%)" width="110">
              <template #default="scope">
                {{ scope.row.humidity }} %
              </template>
            </el-table-column>
            <el-table-column prop="pressure" label="气压 (hPa)" />
            <el-table-column label="最新更新" width="100">
              <template #default="scope">
                {{ formatTimeShort(scope.row.timestamp) }}
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 实时气象趋势图(动态SVG) -->
        <div class="glass-card chart-card card-padding">
          <div class="card-title between-title">
            <div>
              <el-icon>
                <TrendCharts />
              </el-icon>
              <span>实时气温趋势({{ activeCityName }})</span>
            </div>
            <span class="sub-label">实时显示最近15 次抓取的气温走势 (双击图表可清空历史</span>
          </div>

          <div class="trend-chart-container" @dblclick="clearChartHistory">
            <svg class="trend-svg" viewBox="0 0 600 160">
              <!-- 网格线-->
              <line x1="40" y1="20" x2="580" y2="20" stroke="rgba(255,255,255,0.05)" />
              <line x1="40" y1="55" x2="580" y2="55" stroke="rgba(255,255,255,0.05)" />
              <line x1="40" y1="90" x2="580" y2="90" stroke="rgba(255,255,255,0.05)" />
              <line x1="40" y1="125" x2="580" y2="125" stroke="rgba(255,255,255,0.05)" />

              <!-- 刻度标签 -->
              <text x="15" y="25" fill="rgba(255,255,255,0.4)" font-size="10">45°C</text>
              <text x="15" y="60" fill="rgba(255,255,255,0.4)" font-size="10">25°C</text>
              <text x="15" y="95" fill="rgba(255,255,255,0.4)" font-size="10">5°C</text>
              <text x="10" y="130" fill="rgba(255,255,255,0.4)" font-size="10">-15°C</text>

              <!-- 折线图区域-->
              <g v-if="chartPoints.length > 1">
                <!-- 渐变阴影区域 -->
                <path :d="areaPath" fill="url(#blue-grad)" />
                <!-- 主体折线 -->
                <path :d="linePath" fill="none" stroke="#409EFF" stroke-width="2.5" stroke-linecap="round" />
                <!-- 折线节点 -->
                <circle v-for="(p, idx) in chartPoints" :key="idx" :cx="p.x" :cy="p.y" r="4" fill="#fff"
                  stroke="#409EFF" stroke-width="2" />
                <!-- 数值标注-->
                <text v-for="(p, idx) in chartPoints" :key="'t-' + idx" :x="p.x - 10" :y="p.y - 8" fill="#fff"
                  font-size="9">
                  {{ p.val }}°
                </text>
              </g>
              <g v-else>
                <text x="300" y="80" fill="rgba(255,255,255,0.3)" font-size="12" text-anchor="middle">
                  等待数据流入绘图区.. (请在上方表格点击具体城市进行追踪)
                </text>
              </g>

              <defs>
                <linearGradient id="blue-grad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#409EFF" stop-opacity="0.3" />
                  <stop offset="100%" stop-color="#409EFF" stop-opacity="0.0" />
                </linearGradient>
              </defs>
            </svg>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
/* global defineProps */
import { computed, onMounted, onUnmounted, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import {
  Location,
  Warning,
  Odometer,
  WindPower,
  Setting,
  WarningFilled,
  Monitor,
  TrendCharts,
  CircleCheck
} from '@element-plus/icons-vue';
import request from '@/utils/request';

const props = defineProps({
  active: {
    type: Boolean,
    default: true
  }
});

// 数据状态
const loading = ref(true);
const stationCount = ref(0);
const status = ref({ running: false, testAlertMode: false, hbaseReady: false });
const realtimeData = ref([]);
const alerts = ref([]);

// 追踪城市走势
const activeCity = ref('BJ');
const activeCityName = ref('北京');
const historyData = ref({});
const historyMeta = ref({});

let pollTimer = null;
let destroyed = false;
let fetching = false;
const pollIntervalMs = ref(8000);
const alertsSignature = ref('');
const realtimeSignature = ref('');

const normalizeNumber = (value, fallback = null) => {
  if (value === undefined || value === null || value === '') return fallback;
  const num = Number(value);
  return Number.isFinite(num) ? num : fallback;
};

const normalizeRecord = (item) => ({
  stationId: item.stationId || '--',
  cityName: item.cityName || '--',
  temperature: normalizeNumber(item.temperature, '--'),
  windSpeed: normalizeNumber(item.windSpeed, '--'),
  humidity: normalizeNumber(item.humidity, '--'),
  pressure: normalizeNumber(item.pressure, '--'),
  timestamp: normalizeNumber(item.timestamp, 0)
});

const updateHistory = (records) => {
  records.forEach(item => {
    const cityId = item.stationId;
    const temp = normalizeNumber(item.temperature);
    const ts = normalizeNumber(item.timestamp, 0);
    if (!cityId || temp === null || !ts) return;

    if (!historyData.value[cityId]) {
      historyData.value[cityId] = [];
    }

    const lastTimestamp = historyMeta.value[cityId];
    if (lastTimestamp === ts) return;

    const hist = historyData.value[cityId];
    hist.push(temp);
    if (hist.length > 15) {
      hist.shift();
    }
    historyMeta.value[cityId] = ts;
  });
};

const mergeRealtimeData = (records) => {
  const sorted = [...records]
    .map(normalizeRecord)
    .sort((a, b) => a.stationId.localeCompare(b.stationId));

  const nextSig = sorted
    .map(item => `${item.stationId}:${item.temperature}:${item.windSpeed}:${item.humidity}:${item.pressure}:${item.timestamp}`)
    .join('|');

  if (nextSig === realtimeSignature.value) return;
  realtimeSignature.value = nextSig;

  const oldMap = new Map(realtimeData.value.map(item => [item.stationId, item]));
  const merged = sorted.map(item => {
    const old = oldMap.get(item.stationId);
    if (!old) return item;
    Object.assign(old, item);
    return old;
  });

  realtimeData.value = merged;
  stationCount.value = merged.length;
  updateHistory(merged);

  if (merged.length > 0 && !merged.some(item => item.stationId === activeCity.value)) {
    activeCity.value = merged[0].stationId;
    activeCityName.value = merged[0].cityName;
  }
};

const updateAlerts = (items) => {
  const normalized = [...items]
    .map(item => ({
      stationId: item.stationId || '--',
      cityName: item.cityName || '--',
      timestamp: normalizeNumber(item.timestamp, 0),
      alertType: item.alertType || '未知告警',
      alertValue: normalizeNumber(item.alertValue),
      message: item.message || '暂无详细信息'
    }))
    .sort((a, b) => b.timestamp - a.timestamp)
    .slice(0, 20);

  const nextSignature = normalized
    .map(item => `${item.timestamp}_${item.stationId}_${item.alertType}_${item.alertValue}`)
    .join('|');

  if (nextSignature !== alertsSignature.value) {
    alerts.value = normalized;
    alertsSignature.value = nextSignature;
  }
};

const scheduleNextPoll = () => {
  if (destroyed || !props.active) return;
  if (pollTimer) clearTimeout(pollTimer);
  const delay = document.hidden ? Math.max(pollIntervalMs.value, 15000) : pollIntervalMs.value;
  pollTimer = setTimeout(() => {
    fetchDashboard();
  }, delay);
};

const fetchDashboard = async (showLoading = false) => {
  if (fetching || destroyed || !props.active) return;
  fetching = true;
  if (showLoading) {
    loading.value = true;
  }

  try {
    const res = await request.get('/weather/hbase/dashboard');
    status.value = { ...status.value, ...(res.status || {}) };
    mergeRealtimeData(res.realtime || []);
    updateAlerts(res.alerts || []);
    pollIntervalMs.value = res.recommendedPollIntervalMs || (status.value.running ? 8000 : 15000);
  } catch (e) {
    console.error('加载数据分析看板失败', e);
    pollIntervalMs.value = Math.max(pollIntervalMs.value, 15000);
  } finally {
    loading.value = false;
    fetching = false;
    scheduleNextPoll();
  }
};

// 开关闭 模拟数据抓取
const toggleSimulator = async () => {
  const targetState = !status.value.running;
  try {
    const res = await request.post(`/api/weather/hbase/simulator/toggle?enable=${targetState}`);
    if (res.success) {
      status.value.running = res.running;
      ElMessage.success(res.message);
      if (!res.running) {
        status.value.testAlertMode = false;
      }
      await fetchDashboard();
    }
  } catch (e) {
    ElMessage.error('切换数据采集状态失败');
  }
};

// 开关闭 测试告警注入模式
const toggleTestMode = async (val) => {
  try {
    const res = await request.post(`/api/weather/hbase/simulator/testmode?enable=${val}`);
    if (res.success) {
      status.value.testAlertMode = res.testAlertMode;
      ElMessage.success(res.message);
      await fetchDashboard();
    }
  } catch (e) {
    ElMessage.error('切换测试模式失败');
  }
};

// 选择追踪的城市
const handleSelectCity = (row) => {
  if (row) {
    activeCity.value = row.stationId;
    activeCityName.value = row.cityName;
  }
};

// 双击清空趋势图历史
const clearChartHistory = () => {
  historyData.value = {};
  historyMeta.value = {};
  ElMessage({ message: '已清空历史趋势数据图表', type: 'info' });
};

// 统计指标计算
const peakTemp = computed(() => {
  if (realtimeData.value.length === 0) return { val: '--', city: '--' };
  let max = -999;
  let city = '--';
  realtimeData.value.forEach(item => {
    if (item.temperature > max) {
      max = item.temperature;
      city = item.cityName;
    }
  });
  return { val: max === -999 ? '--' : max, city };
});

const peakWind = computed(() => {
  if (realtimeData.value.length === 0) return { val: '--', city: '--' };
  let max = -1;
  let city = '--';
  realtimeData.value.forEach(item => {
    if (item.windSpeed > max) {
      max = item.windSpeed;
      city = item.cityName;
    }
  });
  return { val: max === -1 ? '--' : max, city };
});

// 计算温度警报样式类
const getTempClass = (temp) => {
  if (temp >= 40.0) return 'danger-text glow-red-text';
  if (temp <= -20.0) return 'info-text glow-blue-text';
  return 'normal-text';
};

// 格式化时间戳
const formatTime = (ts) => {
  if (!ts) return '';
  const d = new Date(ts);
  return d.toLocaleTimeString('zh-CN', { hour12: false });
};

const formatTimeShort = (ts) => {
  if (!ts) return '--';
  const d = new Date(ts);
  const m = String(d.getMinutes()).padStart(2, '0');
  const s = String(d.getSeconds()).padStart(2, '0');
  return `${m}:${s}`;
};

// 动态计算 SVG 折线图路径// SVG viewBox 是宽 600, 高 160
// X 轴范围 40 到 580.
// Y 轴范围 气温 45 到 -15. 高度映射: y = 20 + (45 - temp) * (105 / 60)
// 105 是 y 轴总跨度(125-20), 60 是气温跨度(45 - (-15))
const chartPoints = computed(() => {
  const temps = historyData.value[activeCity.value] || [];
  if (temps.length === 0) return [];

  const count = temps.length;
  const xStart = 40;
  const xEnd = 580;
  const yStart = 20;
  const ySpan = 105;
  const tempMin = -15;
  const tempMax = 45;
  const tempSpan = tempMax - tempMin;

  return temps.map((temp, index) => {
    // 匀称分配横坐标
    const x = count > 1 ? xStart + (index / (count - 1)) * (xEnd - xStart) : xStart + (xEnd - xStart) / 2;
    // 映射纵坐标
    const clampedTemp = Math.max(tempMin, Math.min(tempMax, temp));
    const y = yStart + ((tempMax - clampedTemp) / tempSpan) * ySpan;
    return { x, y, val: temp };
  });
});

const linePath = computed(() => {
  const pts = chartPoints.value;
  if (pts.length < 2) return '';
  return pts.map((p, idx) => (idx === 0 ? `M ${p.x} ${p.y}` : `L ${p.x} ${p.y}`)).join(' ');
});

const areaPath = computed(() => {
  const pts = chartPoints.value;
  if (pts.length < 2) return '';
  const first = pts[0];
  const last = pts[pts.length - 1];
  const path = pts.map((p, idx) => (idx === 0 ? `M ${p.x} ${p.y}` : `L ${p.x} ${p.y}`)).join(' ');
  return `${path} L ${last.x} 125 L ${first.x} 125 Z`;
});

// 定时循环刷新数据
const handleVisibilityChange = () => {
  if (!document.hidden && props.active) {
    fetchDashboard();
  }
};

watch(() => props.active, (active) => {
  if (!active) {
    if (pollTimer) {
      clearTimeout(pollTimer);
      pollTimer = null;
    }
    return;
  }
  fetchDashboard(true);
});

onMounted(() => {
  destroyed = false;
  document.addEventListener('visibilitychange', handleVisibilityChange);
  if (props.active) {
    fetchDashboard(true);
  }
});

onUnmounted(() => {
  destroyed = true;
  document.removeEventListener('visibilitychange', handleVisibilityChange);
  if (pollTimer) clearTimeout(pollTimer);
});
</script>

<style scoped>
.analysis-container {
  padding: 10px;
  display: flex;
  flex-direction: column;
  height: calc(100vh - 120px);
  gap: 15px;
  overflow-y: auto;
}

/* 玻璃卡片底层样式 */
.glass-card {
  background: var(--theme-sidebar-bg, rgba(20, 30, 50, 0.85));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--radius-xl, 16px);
  transform: translateZ(0);
  contain: layout style paint;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.06), 0 8px 32px rgba(0, 0, 0, 0.15);
}

.glass-card:hover {
  border-color: rgba(var(--theme-accent-rgb), 0.15);
}

.card-padding {
  padding: 16px;
}

/* 顶部统计卡片 */
.stat-row {
  flex-shrink: 0;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 15px;
  padding: 15px;
}

.icon-box {
  width: 48px;
  height: 48px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24px;
}

.icon-box.blue {
  background: rgba(var(--theme-accent-rgb), 0.12);
  color: var(--theme-accent, #409EFF);
  border: 1px solid rgba(var(--theme-accent-rgb), 0.25);
}

.icon-box.red {
  background: rgba(245, 108, 108, 0.15);
  color: #F56C6C;
  border: 1px solid rgba(245, 108, 108, 0.3);
}

.icon-box.orange {
  background: rgba(230, 162, 60, 0.15);
  color: #E6A23C;
  border: 1px solid rgba(230, 162, 60, 0.3);
}

.icon-box.green {
  background: rgba(103, 194, 58, 0.15);
  color: #67C23A;
  border: 1px solid rgba(103, 194, 58, 0.3);
}

.info {
  display: flex;
  flex-direction: column;
}

.info .label {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
  margin-bottom: 4px;
}

.info .value {
  font-size: 18px;
  font-weight: bold;
}

.sub-city {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.4);
  font-weight: normal;
}

/* 主区域布局 */
.main-row {
  flex: 1;
  min-height: 0;
  display: flex;
}

.flex-col {
  display: flex;
  flex-direction: column;
  gap: 15px;
  height: 100%;
}

.flex-1 {
  flex: 1;
  min-height: 0;
}

.card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: bold;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  padding-bottom: 10px;
  margin-bottom: 15px;
}

.between-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
}

.sub-label {
  font-size: 10px;
  font-weight: normal;
  color: rgba(255, 255, 255, 0.4);
}

.card-title .el-icon {
  font-size: 18px;
}

/* 控制中心 */
.control-status {
  margin-bottom: 15px;
  display: flex;
  align-items: center;
}

.status-label {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.7);
}

.control-btns {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.control-btn {
  width: 100%;
  border-radius: 8px;
}

.test-mode-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  background: rgba(255, 255, 255, 0.03);
  border-radius: 8px;
  border: 1px solid rgba(255, 255, 255, 0.05);
}

.helper-text {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.35);
  line-height: 1.4;
  margin: 0;
}

/* 实时预警 */
.alerts-card {
  display: flex;
  flex-direction: column;
}

.glow-red {
  color: #F56C6C;
  border-bottom-color: rgba(245, 108, 108, 0.2);
}


.alert-list-container {
  flex: 1;
  overflow-y: auto;
  padding-right: 5px;
}

.alert-item {
  background: rgba(245, 108, 108, 0.06);
  border: 1px solid rgba(245, 108, 108, 0.15);
  border-radius: 8px;
  padding: 10px;
  margin-bottom: 10px;
}

.alert-item:hover {
  background: rgba(245, 108, 108, 0.1);
  border-color: rgba(245, 108, 108, 0.3);
}

.alert-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 5px;
}

.alert-badge {
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 4px;
  font-weight: bold;
}

.alert-badge.high-temp {
  background: rgba(245, 108, 108, 0.2);
  color: #F56C6C;
  border: 1px solid #F56C6C;
}

.alert-badge.high-wind {
  background: rgba(230, 162, 60, 0.2);
  color: #E6A23C;
  border: 1px solid #E6A23C;
}

.alert-badge.low-temp {
  background: rgba(var(--theme-accent-rgb), 0.15);
  color: var(--theme-accent, #409EFF);
  border: 1px solid var(--theme-accent, #409EFF);
}

.alert-time {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.4);
}

.alert-body {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.85);
  line-height: 1.4;
}

.no-alerts {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 140px;
  color: rgba(255, 255, 255, 0.3);
  gap: 10px;
}

.no-alerts p {
  margin: 0;
  font-size: 12px;
}

/* 监控站列表表格*/
.monitor-card {
  display: flex;
  flex-direction: column;
}

.update-pulse {
  font-size: 11px;
  color: #67C23A;
  margin-left: 10px;
}

.glass-table {
  background: transparent !important;
  color: #fff !important;
  --el-table-border-color: rgba(255, 255, 255, 0.05);
  --el-table-header-bg-color: rgba(255, 255, 255, 0.03);
  --el-table-row-hover-bg-color: rgba(255, 255, 255, 0.08);
  contain: layout style paint;
}

.glass-table :deep(tr) {
  background-color: transparent !important;
}

.glass-table :deep(th.el-table__cell) {
  color: rgba(255, 255, 255, 0.6) !important;
  font-weight: bold;
}

.glass-table :deep(td.el-table__cell) {
  color: #fff !important;
  border-bottom: 1px solid rgba(255, 255, 255, 0.05) !important;
}

.glass-table :deep(.el-table__body tr.current-row > td.el-table__cell) {
  background-color: rgba(var(--theme-accent-rgb), 0.12) !important;
  border-bottom-color: rgba(var(--theme-accent-rgb), 0.25) !important;
}

/* 文字高亮 */
.warning-text {
  color: #E6A23C;
  font-weight: bold;
}

.danger-text {
  color: #F56C6C;
  font-weight: bold;
}

.info-text {
  color: var(--theme-accent, #409EFF);
  font-weight: bold;
}

.normal-text {
  color: #fff;
}

.glow-red-text {
  text-shadow: 0 0 5px rgba(245, 108, 108, 0.6);
}

.glow-blue-text {
  text-shadow: 0 0 5px rgba(var(--theme-accent-rgb), 0.5);
}

.glow-text-red {
  color: #F56C6C;
  text-shadow: 0 0 8px rgba(245, 108, 108, 0.8);
}

/* 实时趋势折线图*/
.chart-card {
  flex-shrink: 0;
}

.trend-chart-container {
  background: rgba(0, 0, 0, 0.2);
  border-radius: 12px;
  padding: 10px;
  border: 1px solid rgba(255, 255, 255, 0.03);
}

.trend-svg {
  width: 100%;
  height: 150px;
  display: block;
}

/* 动画过渡图*/
</style>
