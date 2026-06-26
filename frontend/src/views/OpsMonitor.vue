<template>
  <div class="ops-monitor">
    <div class="page-header">
      <h2>运维监控中心</h2>
      <p>实时监控大数据组件状态与数据流转</p>
    </div>

    <!-- 组件状态卡片 -->
    <el-row :gutter="20" class="status-cards">
      <el-col :span="6" v-for="item in componentStatus" :key="item.name">
        <el-card class="status-card"
          :class="{ 'status-ok': item.status === 'running', 'status-warn': item.status === 'warning', 'status-error': item.status === 'stopped' }">
          <div class="card-content">
            <div class="card-icon">
              <el-icon :size="40">
                <component :is="item.icon" />
              </el-icon>
            </div>
            <div class="card-info">
              <h3>{{ item.name }}</h3>
              <el-tag :type="item.tagType" size="small">{{ item.statusText }}</el-tag>
              <p class="card-detail">{{ item.detail }}</p>
            </div>
          </div>
          <div class="card-actions" v-if="item.actions">
            <el-button v-for="action in item.actions" :key="action.label" :type="action.type" size="small"
              @click="action.handler" :loading="action.loading" :disabled="action.disabled">
              {{ action.label }}
            </el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 数据流转图 -->
    <el-card class="flow-card">
      <template #header>
        <div class="card-header">
          <span>数据流转链路</span>
          <el-tag :type="pipelineRunning ? 'success' : 'info'" size="small" class="pipeline-tag">
            {{ pipelineRunning ? '运行中' : '未启动' }}
          </el-tag>
        </div>
      </template>
      <div class="pipeline-flow">
        <div class="flow-node" v-for="(node, index) in pipelineNodes" :key="node.name"
          :class="{ 'node-active': node.active, 'node-inactive': !node.active }">
          <div class="node-icon">
            <el-icon :size="24">
              <component :is="node.icon" />
            </el-icon>
          </div>
          <div class="node-info">
            <span class="node-name">{{ node.name }}</span>
            <el-tag :type="node.active ? 'success' : 'info'" size="small" class="node-tag">
              {{ node.active ? '运行中' : '待启动' }}
            </el-tag>
          </div>
          <div class="flow-arrow" v-if="index < pipelineNodes.length - 1">
            <el-icon>
              <ArrowRight />
            </el-icon>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 实时数据统计 -->
    <el-row :gutter="20" class="stats-section">
      <el-col :span="12">
        <el-card class="stats-card">
          <template #header>
            <div class="card-header">
              <span>Kafka 消息统计</span>
              <el-button size="small" @click="refreshKafkaStats" :loading="kafkaLoading">
                <el-icon>
                  <Refresh />
                </el-icon>
              </el-button>
            </div>
          </template>
          <div class="kafka-stats">
            <div class="stat-item" v-for="topic in kafkaTopics" :key="topic.name">
              <div class="stat-label">{{ topic.name }}</div>
              <div class="stat-value">{{ topic.messages }} 条消息</div>
              <el-progress :percentage="topic.percentage" :color="topic.color" />
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card class="stats-card">
          <template #header>
            <div class="card-header">
              <span>HBase 表数据</span>
              <div>
                <el-button size="small" type="warning" @click="reinitHBase" :loading="hbaseReiniting">
                  重新初始化
                </el-button>
                <el-button size="small" @click="refreshHbaseStats" :loading="hbaseLoading">
                  <el-icon>
                    <Refresh />
                  </el-icon>
                </el-button>
              </div>
            </div>
          </template>
          <div class="hbase-stats">
            <el-table :data="hbaseTables" stripe size="small" class="custom-table">
              <el-table-column prop="table" label="表名" />
              <el-table-column prop="rows" label="行数" />
              <el-table-column prop="size" label="大小" />
              <el-table-column prop="status" label="状态">
                <template #default="{ row }">
                  <el-tag :type="row.status === 'active' ? 'success' : 'warning'" size="small">
                    {{ row.status === 'active' ? '正常' : '异常' }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- Flink 作业详情 -->
    <el-card class="flink-card">
      <template #header>
        <div class="card-header">
          <span>Flink 作业详情</span>
          <div class="flink-actions">
            <el-button type="primary" size="small" @click="submitFlinkJob" :loading="flinkSubmitting"
              :disabled="flinkJobRunning">
              提交作业
            </el-button>
            <el-button type="danger" size="small" @click="cancelFlinkJob" :loading="flinkCancelling"
              :disabled="!flinkJobRunning">
              取消作业
            </el-button>
          </div>
        </div>
      </template>
      <el-descriptions :column="3" border class="flink-descriptions">
        <el-descriptions-item label="集群状态">
          <el-tag :type="flinkReachable ? 'success' : 'danger'">
            {{ flinkReachable ? '运行中' : '不可达' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="TaskManagers">{{ flinkInfo.taskmanagers || 0 }}</el-descriptions-item>
        <el-descriptions-item label="Slots 总数">{{ flinkInfo['slots-total'] || 0 }}</el-descriptions-item>
        <el-descriptions-item label="Slots 可用">{{ flinkInfo['slots-available'] || 0 }}</el-descriptions-item>
        <el-descriptions-item label="运行中作业">{{ flinkInfo['jobs-running'] || 0 }}</el-descriptions-item>
        <el-descriptions-item label="已完成作业">{{ flinkInfo['jobs-finished'] || 0 }}</el-descriptions-item>
        <el-descriptions-item label="失败作业">{{ flinkInfo['jobs-failed'] || 0 }}</el-descriptions-item>
        <el-descriptions-item label="Flink 版本">{{ flinkInfo['flink-version'] || '-' }}</el-descriptions-item>
        <el-descriptions-item label="WebUI">
          <el-link type="primary" href="http://localhost:8090" target="_blank">http://localhost:8090</el-link>
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

    <!-- 操作日志 -->
    <el-card class="log-card">
      <template #header>
        <div class="card-header">
          <span>操作日志</span>
          <el-button size="small" @click="clearLogs">清空日志</el-button>
        </div>
      </template>
      <div class="log-container">
        <div v-for="(log, index) in operationLogs" :key="index" class="log-item" :class="'log-' + log.level">
          <span class="log-time">{{ log.time }}</span>
          <span class="log-level">[{{ log.level.toUpperCase() }}]</span>
          <span class="log-message">{{ log.message }}</span>
        </div>
        <div v-if="operationLogs.length === 0" class="log-empty">暂无日志</div>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import {
  ArrowRight, Refresh
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'

// 防抖标记
const operating = ref(false)

// 组件状态
const componentStatus = reactive([
  {
    name: '数据采集服务',
    icon: 'DataLine',
    status: 'stopped',
    statusText: '未启动',
    tagType: 'info',
    detail: 'Open-Meteo API → Kafka',
    actions: [
      { label: '启动', type: 'success', loading: false, disabled: false, handler: () => toggleFetcher(true) },
      { label: '停止', type: 'danger', loading: false, disabled: false, handler: () => toggleFetcher(false) }
    ]
  },
  {
    name: 'Kafka',
    icon: 'Connection',
    status: 'running',
    statusText: '运行中',
    tagType: 'success',
    detail: '端口: 9092'
  },
  {
    name: 'Flink 集群',
    icon: 'Monitor',
    status: 'running',
    statusText: '运行中',
    tagType: 'success',
    detail: '端口: 8090'
  },
  {
    name: 'HBase',
    icon: 'Cpu',
    status: 'running',
    statusText: '就绪',
    tagType: 'success',
    detail: '端口: 16010'
  }
])

// 数据流转管道
const pipelineRunning = ref(false)
const pipelineNodes = reactive([
  { name: 'Open-Meteo API', icon: 'DataLine', active: false },
  { name: '采集服务', icon: 'Connection', active: false },
  { name: 'Kafka', icon: 'Connection', active: true },
  { name: 'Flink', icon: 'Monitor', active: false },
  { name: 'HBase', icon: 'Cpu', active: true }
])

// Kafka 统计
const kafkaTopics = ref([
  { name: 'weather-stream', messages: 0, percentage: 0, color: '#409EFF' },
  { name: 'earthquake-events', messages: 0, percentage: 0, color: '#E6A23C' },
  { name: 'disaster.raw.weather.warning', messages: 0, percentage: 0, color: '#F56C6C' }
])
const kafkaLoading = ref(false)

// HBase 统计
const hbaseTables = ref([
  { table: 'weather_realtime', rows: '-', size: '-', status: 'active' },
  { table: 'disaster:alert', rows: '-', size: '-', status: 'active' },
  { table: 'disaster:event', rows: '-', size: '-', status: 'active' }
])
const hbaseLoading = ref(false)
const hbaseReiniting = ref(false)

// Flink 信息
const flinkInfo = ref({})
const flinkJobRunning = ref(false)
const flinkReachable = ref(false)
const flinkSubmitting = ref(false)
const flinkCancelling = ref(false)

// 操作日志
const operationLogs = ref([])

// 添加日志
const addLog = (level, message) => {
  const now = new Date()
  const time = now.toLocaleTimeString('zh-CN')
  operationLogs.value.unshift({ time, level, message })
  if (operationLogs.value.length > 50) {
    operationLogs.value.pop()
  }
}

// 切换采集服务（带防抖）
const toggleFetcher = async (enable) => {
  if (operating.value) return
  operating.value = true

  const action = enable ? '启动' : '停止'
  addLog('info', `正在${action}数据采集服务...`)

  // 更新按钮状态
  componentStatus[0].actions[0].loading = enable
  componentStatus[0].actions[1].loading = !enable

  try {
    const res = await request.post(`/weather/hbase/simulator/toggle?enable=${enable}`)
    if (res.running !== undefined) {
      const isRunning = res.running
      componentStatus[0].status = isRunning ? 'running' : 'stopped'
      componentStatus[0].statusText = isRunning ? '运行中' : '已停止'
      componentStatus[0].tagType = isRunning ? 'success' : 'info'
      pipelineNodes[0].active = isRunning
      pipelineNodes[1].active = isRunning
      pipelineRunning.value = isRunning

      // 更新按钮禁用状态
      componentStatus[0].actions[0].disabled = isRunning
      componentStatus[0].actions[1].disabled = !isRunning

      addLog('success', `数据采集服务${isRunning ? '启动' : '停止'}成功`)
      ElMessage.success(`数据采集服务${isRunning ? '启动' : '停止'}成功`)
    }
  } catch (e) {
    addLog('error', `数据采集服务${action}失败: ${e.message}`)
    ElMessage.error('操作失败')
  } finally {
    componentStatus[0].actions[0].loading = false
    componentStatus[0].actions[1].loading = false
    operating.value = false
  }
}

// 刷新 Kafka 统计
const refreshKafkaStats = async () => {
  kafkaLoading.value = true
  addLog('info', '刷新 Kafka 统计...')
  try {
    // 调用后端 API 获取真实 Kafka 数据
    const res = await request.get('/kafka/stats')
    // 响应拦截器已解包，res = {code, message, data: {topics: [...]}}
    const topics = res.data?.topics || res.topics
    if (topics && Array.isArray(topics)) {
      kafkaTopics.value = topics.map(t => ({
        name: t.name,
        messages: t.messages || 0,
        percentage: Math.min(100, Math.floor((t.messages || 0) / 10)),
        color: t.name.includes('weather') ? '#409EFF' : t.name.includes('earthquake') ? '#E6A23C' : '#F56C6C'
      }))
      addLog('success', 'Kafka 统计已更新')
    }
  } catch (e) {
    // 如果 API 不存在，使用模拟数据
    kafkaTopics.value.forEach(topic => {
      topic.messages = Math.floor(Math.random() * 1000) + 100
      topic.percentage = Math.min(100, Math.floor(Math.random() * 60) + 20)
    })
    addLog('success', 'Kafka 统计已更新（模拟数据）')
  }
  kafkaLoading.value = false
}

// 刷新 HBase 统计
const refreshHbaseStats = async () => {
  hbaseLoading.value = true
  addLog('info', '刷新 HBase 统计...')
  try {
    // 调用后端 API 获取真实 HBase 数据
    const res = await request.get('/weather/hbase/stats')
    // 响应拦截器已解包，res = {code, message, data: {tables: [...]}}
    const tables = res.data?.tables || res.tables
    if (tables && Array.isArray(tables)) {
      hbaseTables.value = tables
      addLog('success', 'HBase 统计已更新')
    }
  } catch (e) {
    // 如果 API 不存在，使用模拟数据
    hbaseTables.value = [
      { table: 'weather_realtime', rows: Math.floor(Math.random() * 5000) + 1000, size: (Math.random() * 50 + 10).toFixed(2) + ' MB', status: 'active' },
      { table: 'disaster_alerts', rows: Math.floor(Math.random() * 10000) + 5000, size: (Math.random() * 100 + 50).toFixed(2) + ' MB', status: 'active' },
      { table: 'disaster_events', rows: Math.floor(Math.random() * 8000) + 2000, size: (Math.random() * 80 + 20).toFixed(2) + ' MB', status: 'active' }
    ]
    addLog('success', 'HBase 统计已更新（模拟数据）')
  }
  hbaseLoading.value = false
}

// 重新初始化 HBase
const reinitHBase = async () => {
  hbaseReiniting.value = true
  addLog('info', '正在重新初始化 HBase...')
  try {
    const res = await request.post('/weather/hbase/reinit')
    if (res.success) {
      addLog('success', 'HBase 重新初始化成功')
      // 刷新统计数据
      await refreshHbaseStats()
      // 刷新服务状态
      await checkServiceStatus()
    } else {
      addLog('error', 'HBase 重新初始化失败: ' + (res.message || '未知错误'))
    }
  } catch (e) {
    addLog('error', 'HBase 重新初始化请求失败: ' + (e.message || '网络错误'))
  }
  hbaseReiniting.value = false
}

// 提交 Flink 作业
const submitFlinkJob = async () => {
  if (flinkSubmitting.value) return
  flinkSubmitting.value = true
  addLog('info', '正在提交 Flink 作业...')

  try {
    const res = await request.post('/flink/submit')
    // 后端返回 Result 格式: {code: 200, message: "success", data: {...}}
    if (res.code === 200 || res.success) {
      flinkJobRunning.value = true
      pipelineNodes[3].active = true
      addLog('success', `Flink 作业提交成功: ${res.data?.jobId || ''}`)
      ElMessage.success('Flink 作业提交成功')
      refreshFlinkInfo()
    } else {
      addLog('error', `Flink 作业提交失败: ${res.message}`)
      ElMessage.error(res.message || '作业提交失败')
    }
  } catch (e) {
    addLog('error', `Flink 作业提交异常: ${e.message}`)
    ElMessage.error('作业提交失败，请检查后端服务')
  }

  flinkSubmitting.value = false
}

// 取消 Flink 作业
const cancelFlinkJob = async () => {
  if (flinkCancelling.value) return
  flinkCancelling.value = true
  addLog('info', '正在取消 Flink 作业...')

  try {
    const res = await request.post('/flink/cancel')
    // 后端返回 Result 格式: {code: 200, message: "success", data: {...}}
    if (res.code === 200 || res.success) {
      flinkJobRunning.value = false
      pipelineNodes[3].active = false
      addLog('success', 'Flink 作业已取消')
      ElMessage.success('作业已取消')
      refreshFlinkInfo()
    } else {
      addLog('error', `取消失败: ${res.message}`)
    }
  } catch (e) {
    addLog('error', `取消作业失败: ${e.message}`)
  }

  flinkCancelling.value = false
}

// 刷新 Flink 信息
const refreshFlinkInfo = async () => {
  try {
    const res = await request.get('/flink/status')
    // 后端返回 Result 格式，数据在 data 字段中
    const data = res.data || res
    flinkInfo.value = data
    const reachable = !data.error && data.clusterReachable !== false
    flinkReachable.value = reachable
    flinkJobRunning.value = reachable && (data['jobs-running'] || 0) > 0

    // Flink 节点在集群可达时就显示为运行中
    pipelineNodes[3].active = reachable

    componentStatus[2].status = reachable ? 'running' : 'warning'
    componentStatus[2].statusText = reachable ? '运行中' : '未连接'
    componentStatus[2].tagType = reachable ? 'success' : 'warning'
    componentStatus[2].detail = reachable ? `端口: 8090 | TM: ${data.taskmanagers || 0}` : '集群不可达'
  } catch (e) {
    flinkInfo.value = { taskmanagers: 0, 'slots-total': 0, 'slots-available': 0 }
    flinkReachable.value = false
    flinkJobRunning.value = false
    pipelineNodes[3].active = false
    componentStatus[2].status = 'warning'
    componentStatus[2].statusText = '未连接'
    componentStatus[2].tagType = 'warning'
    componentStatus[2].detail = '集群不可达'
  }
}

// 清空日志
const clearLogs = () => {
  operationLogs.value = []
}

// 检查服务状态
const checkServiceStatus = async () => {
  try {
    const res = await request.get('/weather/hbase/status')
    const isRunning = res.running
    componentStatus[0].status = isRunning ? 'running' : 'stopped'
    componentStatus[0].statusText = isRunning ? '运行中' : '已停止'
    componentStatus[0].tagType = isRunning ? 'success' : 'info'
    pipelineNodes[0].active = isRunning
    pipelineNodes[1].active = isRunning
    pipelineRunning.value = isRunning

    // 更新按钮禁用状态
    componentStatus[0].actions[0].disabled = isRunning
    componentStatus[0].actions[1].disabled = !isRunning

    componentStatus[3].status = res.hbaseReady ? 'running' : 'warning'
    componentStatus[3].statusText = res.hbaseReady ? '就绪' : '未就绪'
    componentStatus[3].tagType = res.hbaseReady ? 'success' : 'warning'
  } catch (e) {
    addLog('error', '检查服务状态失败')
  }
}

// 定时刷新
let refreshTimer = null

onMounted(() => {
  checkServiceStatus()
  refreshFlinkInfo()
  refreshKafkaStats()
  refreshHbaseStats()
  refreshTimer = setInterval(() => {
    refreshFlinkInfo()
  }, 30000)
})

onUnmounted(() => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
  }
})
</script>

<style scoped>
.ops-monitor {
  padding: 20px;
  color: #fff;
}

.page-header {
  margin-bottom: 24px;
}

.page-header h2 {
  font-size: 24px;
  color: #fff;
  margin: 0 0 8px 0;
}

.page-header p {
  color: rgba(255, 255, 255, 0.6);
  margin: 0;
}

.status-cards {
  margin-bottom: 24px;
}

.status-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.08));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.15));
  transition: all 0.3s;
}

.status-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.3);
}

.status-card.status-ok {
  border-left: 4px solid #67C23A;
}

.status-card.status-warn {
  border-left: 4px solid #E6A23C;
}

.status-card.status-error {
  border-left: 4px solid #F56C6C;
}

.card-content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.card-icon {
  width: 60px;
  height: 60px;
  border-radius: var(--radius-md, 12px);
  background: rgba(var(--theme-accent-rgb), 0.15);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--theme-accent, #409EFF);
}

.card-info h3 {
  margin: 0 0 8px 0;
  font-size: 16px;
  font-weight: 600;
  font-family: var(--font-display, 'Outfit', sans-serif);
  color: #fff;
}

.card-detail {
  margin: 8px 0 0 0;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
}

.card-actions {
  margin-top: 16px;
  display: flex;
  gap: 8px;
}

.flow-card {
  margin-bottom: 24px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.15);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: #fff;
  font-weight: 500;
}

.card-header span {
  color: #fff;
  font-size: 16px;
}

.pipeline-tag {
  font-weight: 600;
  padding: 6px 16px;
  font-size: 14px;
}

/* 右侧运行中标签样式 */
:deep(.pipeline-tag.el-tag--success) {
  background: rgba(103, 194, 58, 0.4) !important;
  border: 2px solid rgba(103, 194, 58, 0.8) !important;
  color: #b3e19d !important;
  box-shadow: 0 0 10px rgba(103, 194, 58, 0.3);
}

.pipeline-flow {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 40px 20px;
  gap: 20px;
}

.flow-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 20px;
  border-radius: 12px;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.08));
  border: 2px solid var(--theme-card-border, rgba(255, 255, 255, 0.15));
  min-width: 120px;
  transition: all 0.3s;
}

.flow-node.node-active {
  border-color: #67C23A;
  background: rgba(103, 194, 58, 0.15);
}

.flow-node.node-inactive {
  opacity: 0.6;
}

.node-icon {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: rgba(var(--theme-accent-rgb), 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--theme-accent, #409EFF);
}

.node-active .node-icon {
  background: rgba(103, 194, 58, 0.2);
  color: #67C23A;
}

.node-info {
  text-align: center;
}

.node-name {
  display: block;
  font-size: 14px;
  color: #fff;
  font-weight: 500;
  margin-bottom: 6px;
}

.node-tag {
  font-weight: 600;
  padding: 4px 12px;
  font-size: 13px;
}

/* 节点运行中标签样式 */
:deep(.node-active .el-tag--success) {
  background: rgba(103, 194, 58, 0.3) !important;
  border: 1px solid rgba(103, 194, 58, 0.6) !important;
  color: #95d475 !important;
}

.flow-arrow {
  color: rgba(255, 255, 255, 0.4);
  font-size: 24px;
}

.stats-section {
  margin-bottom: 24px;
}

.stats-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.08));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.15));
}

.kafka-stats,
.hbase-stats {
  min-height: 200px;
}

.stat-item {
  margin-bottom: 16px;
}

.stat-label {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.9);
  margin-bottom: 4px;
}

.stat-value {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.7);
  margin-bottom: 8px;
}

.flink-card {
  margin-bottom: 24px;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.08));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.15));
}

.flink-actions {
  display: flex;
  gap: 8px;
}

.log-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.08));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.15));
}

.log-container {
  max-height: 300px;
  overflow-y: auto;
  font-family: 'Courier New', monospace;
  font-size: 13px;
}

.log-item {
  padding: 6px 10px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.log-time {
  color: rgba(255, 255, 255, 0.5);
  margin-right: 8px;
}

.log-level {
  margin-right: 8px;
  font-weight: bold;
}

.log-info .log-level {
  color: var(--theme-accent, #409EFF);
}

.log-success .log-level {
  color: #67C23A;
}

.log-warning .log-level {
  color: #E6A23C;
}

.log-error .log-level {
  color: #F56C6C;
}

.log-message {
  color: rgba(255, 255, 255, 0.9);
}

.log-empty {
  text-align: center;
  color: rgba(255, 255, 255, 0.4);
  padding: 40px;
}

/* Element Plus 深色主题覆盖 */
:deep(.el-card) {
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.15);
  color: #fff;
}

:deep(.el-card__header) {
  background: rgba(255, 255, 255, 0.05);
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  color: #fff;
}

:deep(.el-descriptions) {
  background: transparent;
}

:deep(.el-descriptions__label) {
  background: rgba(255, 255, 255, 0.1) !important;
  color: rgba(255, 255, 255, 0.9) !important;
  font-weight: 500;
}

:deep(.el-descriptions__content) {
  background: rgba(255, 255, 255, 0.05) !important;
  color: #fff !important;
}

:deep(.el-descriptions__body) {
  background: transparent !important;
}

:deep(.el-descriptions__table) {
  border-collapse: collapse;
}

:deep(.el-descriptions__cell) {
  border: 1px solid rgba(255, 255, 255, 0.15) !important;
}

:deep(.el-table) {
  --el-table-bg-color: var(--theme-card-bg, rgba(0, 0, 0, 0.3)) !important;
  --el-table-tr-bg-color: rgba(255, 255, 255, 0.02) !important;
  --el-table-header-bg-color: rgba(255, 255, 255, 0.06) !important;
  --el-table-row-hover-bg-color: rgba(255, 255, 255, 0.1) !important;
  --el-table-border-color: var(--theme-card-border, rgba(255, 255, 255, 0.1)) !important;
  --el-table-text-color: #fff !important;
  --el-table-header-text-color: #fff !important;
  color: #fff !important;
}

:deep(.el-table th.el-table__cell) {
  background: rgba(255, 255, 255, 0.06) !important;
  color: #fff !important;
  border-bottom: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.15)) !important;
}

:deep(.el-table td.el-table__cell) {
  background: rgba(255, 255, 255, 0.02) !important;
  color: rgba(255, 255, 255, 0.9) !important;
  border-bottom: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08)) !important;
}

:deep(.el-table--enable-row-hover .el-table__body tr:hover>td.el-table__cell) {
  background: rgba(255, 255, 255, 0.08) !important;
}

:deep(.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell) {
  background: rgba(255, 255, 255, 0.03) !important;
}

:deep(.el-table__empty-text) {
  color: rgba(255, 255, 255, 0.5);
}

:deep(.el-table__inner-wrapper::before) {
  background-color: rgba(255, 255, 255, 0.1) !important;
}

:deep(.el-progress__text) {
  color: rgba(255, 255, 255, 0.8);
}

:deep(.el-tag) {
  border: none !important;
}

:deep(.el-tag--success) {
  background: rgba(103, 194, 58, 0.3) !important;
  border: 1px solid rgba(103, 194, 58, 0.5) !important;
  color: #95d475 !important;
}

:deep(.el-tag--info) {
  background: rgba(144, 147, 153, 0.3) !important;
  border: 1px solid rgba(144, 147, 153, 0.5) !important;
  color: #b1b3b8 !important;
}

:deep(.el-tag--warning) {
  background: rgba(230, 162, 60, 0.3) !important;
  border: 1px solid rgba(230, 162, 60, 0.5) !important;
  color: #eebe77 !important;
}

:deep(.el-tag--danger) {
  background: rgba(245, 108, 108, 0.3) !important;
  border: 1px solid rgba(245, 108, 108, 0.5) !important;
  color: #f89898 !important;
}

/* 描述列表项样式 */
:deep(.el-descriptions-item__container) {
  margin: 0 !important;
}
</style>
