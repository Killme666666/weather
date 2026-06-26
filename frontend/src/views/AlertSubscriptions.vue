<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="as-panel">
    <div class="as-toolbar">
      <div class="as-left">
        <el-button type="primary" size="small" @click="showAddDialog">
          <el-icon>
            <Plus />
          </el-icon> 新增订阅
        </el-button>
        <span style="font-size:12px;color:rgba(255,255,255,.35);margin-left:10px">共 {{ subs.length }} 个订阅</span>
      </div>
      <div class="as-right">
        <el-select v-model="filterType" placeholder="筛选类型" size="small" clearable style="width:130px">
          <el-option label="地震" value="EARTHQUAKE" />
          <el-option label="台风" value="TYPHOON" />
          <el-option label="气象预警" value="WARNING" />
          <el-option label="天气指数" value="INDEX" />
        </el-select>
      </div>
    </div>

    <div class="as-list">
      <el-empty v-if="!filteredSubs.length" description="暂无预警订阅" />
      <el-row :gutter="12">
        <el-col :span="8" v-for="s in filteredSubs" :key="s.id" style="margin-bottom:12px">
          <div class="as-card" :class="{ disabled: !s.enabled }">
            <div class="asc-header">
              <div class="asc-title">
                <span class="asc-icon">{{ getTypeIcon(s.alertType) }}</span>
                <span class="asc-name">{{ s.name }}</span>
              </div>
              <el-switch v-model="s.enabled" size="small" @change="toggleSub(s)" />
            </div>
            <div class="asc-body">
              <el-tag :type="typeColor(s.alertType)" size="small">{{ typeLabel(s.alertType) }}</el-tag>
              <div class="asc-info">
                <div class="asci-item">
                  <label>坐标</label>
                  <span>{{ formatCoord(s.latitude) }}, {{ formatCoord(s.longitude) }}</span>
                </div>
                <div class="asci-item">
                  <label>半径</label>
                  <span>{{ s.radiusKm || '-' }} km</span>
                </div>
                <div class="asci-item" v-if="s.magnitudeThreshold">
                  <label>震级</label>
                  <span>M{{ s.magnitudeThreshold }}+</span>
                </div>
                <div class="asci-item" v-if="s.windThreshold">
                  <label>风速</label>
                  <span>{{ s.windThreshold }}m/s+</span>
                </div>
                <div class="asci-item" v-if="s.severityThreshold">
                  <label>等级</label>
                  <el-tag :type="sevColor(s.severityThreshold)" size="small">{{ sevLabel(s.severityThreshold)
                  }}</el-tag>
                </div>
              </div>
            </div>
            <div class="asc-actions">
              <el-button size="small" text @click="editSub(s)">
                <el-icon>
                  <Edit />
                </el-icon> 编辑
              </el-button>
              <el-button size="small" text type="danger" @click="deleteSub(s.id)">
                <el-icon>
                  <Delete />
                </el-icon> 删除
              </el-button>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 编辑对话框 -->
    <el-dialog v-model="showDialog" :title="editingId ? '编辑订阅' : '新增订阅'" width="520px">
      <el-form :model="form" label-position="top" size="small">
        <el-form-item label="订阅名称">
          <el-input v-model="form.name" placeholder="如：北京地震预警" />
        </el-form-item>
        <el-form-item label="监测类型">
          <el-select v-model="form.alertType" style="width:100%" @change="onTypeChange">
            <el-option label="地震" value="EARTHQUAKE" />
            <el-option label="台风" value="TYPHOON" />
            <el-option label="气象预警" value="WARNING" />
            <el-option label="天气指数" value="INDEX" />
          </el-select>
        </el-form-item>

        <!-- 城市搜索 -->
        <el-form-item label="位置搜索">
          <el-input v-model="searchCity" placeholder="输入城市名搜索" @keyup.enter="searchLocation">
            <template #append>
              <el-button @click="searchLocation" :loading="cityLoading">搜索</el-button>
            </template>
          </el-input>
          <div class="city-results" v-if="cityResults.length">
            <div v-for="c in cityResults" :key="c.id" class="city-item" @click="selectCity(c)">
              <span>{{ c.name }}</span>
              <span class="city-loc">{{ c.adm1 }} {{ c.adm2 }}</span>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="中心坐标">
          <div style="display:flex;gap:8px">
            <el-input-number v-model="form.latitude" :min="-90" :max="90" :step="0.01" placeholder="纬度"
              style="flex:1" />
            <el-input-number v-model="form.longitude" :min="-180" :max="180" :step="0.01" placeholder="经度"
              style="flex:1" />
          </div>
        </el-form-item>
        <el-form-item label="监测半径 (km)">
          <el-input-number v-model="form.radiusKm" :min="1" :max="5000" style="width:100%" />
        </el-form-item>
        <el-form-item v-if="form.alertType === 'EARTHQUAKE'" label="震级阈值">
          <el-input-number v-model="form.magnitudeThreshold" :min="0" :max="10" :step="0.5" style="width:100%" />
        </el-form-item>
        <el-form-item v-if="form.alertType === 'TYPHOON'" label="风速阈值 (m/s)">
          <el-input-number v-model="form.windThreshold" :min="10" :max="100" style="width:100%" />
        </el-form-item>
        <el-form-item label="预警等级">
          <el-select v-model="form.severityThreshold" style="width:100%">
            <el-option label="红色" value="RED" />
            <el-option label="橙色" value="ORANGE" />
            <el-option label="黄色" value="YELLOW" />
            <el-option label="蓝色" value="BLUE" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showDialog = false">取消</el-button>
        <el-button type="primary" @click="saveSub" :loading="saving">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted } from 'vue'
import { Plus, Edit, Delete } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import axios from 'axios'

const api = axios.create({ baseURL: '/api/v1' })
const subs = ref([])
const showDialog = ref(false)
const editingId = ref(null)
const saving = ref(false)
const filterType = ref('')
const searchCity = ref('')
const cityLoading = ref(false)
const cityResults = ref([])

const form = ref({
  name: '',
  alertType: 'WARNING',
  latitude: 39.92,
  longitude: 116.46,
  radiusKm: 100,
  magnitudeThreshold: 5.0,
  windThreshold: null,
  severityThreshold: 'ORANGE'
})

const filteredSubs = computed(() => {
  if (!filterType.value) return subs.value
  return subs.value.filter(s => s.alertType === filterType.value)
})

const typeColor = t => ({ EARTHQUAKE: 'danger', TYPHOON: 'warning', WARNING: 'primary', INDEX: 'success' }[t] || '')
const typeLabel = t => ({ EARTHQUAKE: '地震', TYPHOON: '台风', WARNING: '气象预警', INDEX: '天气指数' }[t] || t)
const getTypeIcon = t => ({ EARTHQUAKE: '🔴', TYPHOON: '🌀', WARNING: '⚠️', INDEX: '🌤' }[t] || '📌')

const sevColor = s => ({ RED: 'danger', ORANGE: 'warning', YELLOW: 'warning', BLUE: '' }[s] || 'info')
const sevLabel = s => ({ RED: '红色', ORANGE: '橙色', YELLOW: '黄色', BLUE: '蓝色' }[s] || s || '未知')

const formatCoord = (v) => {
  if (!v) return '-'
  return v.toFixed(2)
}

const onTypeChange = () => {
  form.value.magnitudeThreshold = null
  form.value.windThreshold = null
}

const searchLocation = async () => {
  if (!searchCity.value.trim()) return
  cityLoading.value = true
  try {
    const r = await api.get('/weather/geo/city', { params: { location: searchCity.value, number: 5 } })
    if (r.data && r.data.code === 200 && r.data.data && r.data.data.location) {
      cityResults.value = r.data.data.location
    } else {
      cityResults.value = []
    }
  } catch {
    cityResults.value = []
  } finally {
    cityLoading.value = false
  }
}

const selectCity = (c) => {
  form.value.latitude = parseFloat(c.lat)
  form.value.longitude = parseFloat(c.lon)
  form.value.name = form.value.name || c.name
  cityResults.value = []
  searchCity.value = ''
}

onMounted(() => fetchSubs())

const fetchSubs = async () => {
  try {
    const r = await api.get('/alert-subscriptions')
    subs.value = r.data.data || []
  } catch { /* ignore */ }
}

const showAddDialog = () => {
  editingId.value = null
  form.value = {
    name: '',
    alertType: 'WARNING',
    latitude: 39.92,
    longitude: 116.46,
    radiusKm: 100,
    magnitudeThreshold: 5.0,
    windThreshold: null,
    severityThreshold: 'ORANGE'
  }
  showDialog.value = true
}

const toggleSub = async (s) => {
  try {
    await api.put(`/alert-subscriptions/${s.id}`, s)
  } catch {
    s.enabled = !s.enabled
  }
}

const editSub = (s) => {
  editingId.value = s.id
  form.value = {
    name: s.name,
    alertType: s.alertType,
    latitude: s.latitude,
    longitude: s.longitude,
    radiusKm: s.radiusKm,
    magnitudeThreshold: s.magnitudeThreshold,
    windThreshold: s.windThreshold,
    severityThreshold: s.severityThreshold
  }
  showDialog.value = true
}

const deleteSub = async (id) => {
  try {
    await ElMessageBox.confirm('确定删除该订阅？', '提示', { type: 'warning' })
    await api.delete(`/alert-subscriptions/${id}`)
    ElMessage.success('已删除')
    fetchSubs()
  } catch { /* ignore */ }
}

const saveSub = async () => {
  if (!form.value.name) {
    ElMessage.warning('请输入订阅名称')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await api.put(`/alert-subscriptions/${editingId.value}`, form.value)
    } else {
      await api.post('/alert-subscriptions', form.value)
    }
    ElMessage.success('已保存')
    showDialog.value = false
    fetchSubs()
  } catch {
    ElMessage.error('保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.as-panel {
  height: 100%;
  padding: 12px;
  display: flex;
  flex-direction: column;
}

.as-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-shrink: 0;
}

.as-left {
  display: flex;
  align-items: center;
}

.as-list {
  flex: 1;
  overflow: auto;
}

.as-card {
  background: rgba(255, 255, 255, .03);
  border: 1px solid rgba(255, 255, 255, .06);
  border-radius: var(--radius-md, 10px);
  padding: 14px;
  height: 100%;
  display: flex;
  flex-direction: column;
  transition: all 0.25s;
}

.as-card:hover {
  border-color: rgba(var(--theme-accent-rgb), .25);
  background: rgba(255, 255, 255, .05);
}

.as-card.disabled {
  opacity: 0.6;
}

.asc-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.asc-title {
  display: flex;
  align-items: center;
  gap: 8px;
}

.asc-icon {
  font-size: 20px;
}

.asc-name {
  font-size: 15px;
  font-weight: 500;
  color: rgba(255, 255, 255, .85);
}

.asc-body {
  flex: 1;
}

.asc-info {
  margin-top: 10px;
}

.asci-item {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 12px;
}

.asci-item label {
  color: rgba(255, 255, 255, .4);
  min-width: 36px;
}

.asci-item span {
  color: rgba(255, 255, 255, .6);
}

.asc-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid rgba(255, 255, 255, .06);
}

.city-results {
  margin-top: 8px;
  background: rgba(255, 255, 255, .05);
  border: 1px solid rgba(255, 255, 255, .1);
  border-radius: 6px;
  max-height: 150px;
  overflow: auto;
}

.city-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  cursor: pointer;
  transition: background 0.2s;
}

.city-item:hover {
  background: rgba(var(--theme-accent-rgb), .08);
}

.city-loc {
  font-size: 11px;
  color: rgba(255, 255, 255, .4);
}
</style>
