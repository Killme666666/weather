<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="reg-panel">
    <div class="reg-toolbar">
      <div class="reg-left">
        <span style="color:rgba(255,255,255,.5);font-size:12px">监控区域：{{ regions.length }} 个</span>
        <el-input v-model="searchKeyword" placeholder="搜索城市..." size="small" style="width:180px;margin-left:16px"
          @keyup.enter="searchCity" clearable>
          <template #append>
            <el-button @click="searchCity" :loading="searchLoading">
              <el-icon>
                <Search />
              </el-icon>
            </el-button>
          </template>
        </el-input>
      </div>
      <el-button type="primary" size="small" @click="showAdd">
        <el-icon>
          <Plus />
        </el-icon> 添加区域
      </el-button>
    </div>

    <!-- 搜索结果 -->
    <div class="search-results" v-if="searchResults.length">
      <div class="sr-header">
        <span>搜索结果</span>
        <el-button text size="small" @click="searchResults = []">关闭</el-button>
      </div>
      <div class="sr-list">
        <div v-for="r in searchResults" :key="r.id" class="sr-item" @click="selectSearchResult(r)">
          <span class="sr-name">{{ r.name }}</span>
          <span class="sr-loc">{{ r.adm1 }} {{ r.adm2 }}</span>
          <span class="sr-coord">{{ r.lat }}, {{ r.lon }}</span>
        </div>
      </div>
    </div>

    <!-- 区域列表 -->
    <el-row :gutter="12">
      <el-col :span="6" v-for="r in regions" :key="r.regionId" style="margin-bottom:12px">
        <div class="reg-card">
          <div class="rc-header">
            <span class="rc-name">{{ r.name }}</span>
            <div class="rc-actions">
              <el-button type="primary" link size="small" @click="viewWeather(r)">
                <el-icon>
                  <Cloudy />
                </el-icon>
              </el-button>
              <el-button type="danger" link size="small" @click="delRegion(r.regionId)">
                <el-icon>
                  <Delete />
                </el-icon>
              </el-button>
            </div>
          </div>
          <div class="rc-info">
            <div class="rc-row">
              <label>坐标</label>
              <span>{{ r.centerLng.toFixed(2) }}, {{ r.centerLat.toFixed(2) }}</span>
            </div>
            <div class="rc-row">
              <label>半径</label>
              <span>{{ r.radiusKm }} km</span>
            </div>
            <div class="rc-row" v-if="r.description">
              <label>描述</label>
              <span>{{ r.description }}</span>
            </div>
          </div>
          <!-- 实时天气预览 -->
          <div class="rc-weather" v-if="r._weather">
            <span class="rcw-temp">{{ r._weather.temp }}°C</span>
            <span class="rcw-text">{{ r._weather.text }}</span>
            <span class="rcw-wind">{{ r._weather.windDir }} {{ r._weather.windScale }}级</span>
          </div>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!regions.length" description="暂无监控区域" />

    <!-- 添加区域对话框 -->
    <el-dialog v-model="dlg" title="添加监控区域" width="480px">
      <el-form :model="form" label-width="80px" size="small">
        <el-form-item label="城市搜索">
          <el-input v-model="form.keyword" placeholder="输入城市名自动填充坐标" @keyup.enter="searchForForm">
            <template #append>
              <el-button @click="searchForForm" :loading="formSearchLoading">搜索</el-button>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item label="区域名称">
          <el-input v-model="form.name" placeholder="如：北京监测区" />
        </el-form-item>
        <el-form-item label="经度">
          <el-input-number v-model="form.centerLng" :min="-180" :max="180" :step="0.01" style="width:100%" />
        </el-form-item>
        <el-form-item label="纬度">
          <el-input-number v-model="form.centerLat" :min="-90" :max="90" :step="0.01" style="width:100%" />
        </el-form-item>
        <el-form-item label="半径(km)">
          <el-input-number v-model="form.radiusKm" :min="1" :max="5000" style="width:100%" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save" :loading="saving">确定</el-button>
      </template>
    </el-dialog>

    <!-- 天气详情对话框 -->
    <el-dialog v-model="weatherDlg" :title="weatherCity + ' 天气'" width="500px">
      <div class="weather-detail" v-loading="weatherLoading">
        <template v-if="weatherInfo">
          <div class="wd-main">
            <img v-if="weatherInfo.icon" :src="`https://a.hecdn.net/img/plugin/${weatherInfo.icon}.png`"
              class="wd-icon" />
            <div class="wd-temp">{{ weatherInfo.temp }}°</div>
            <div class="wd-text">{{ weatherInfo.text }}</div>
          </div>
          <div class="wd-grid">
            <div class="wd-item"><label>体感温度</label><span>{{ weatherInfo.feelsLike }}°</span></div>
            <div class="wd-item"><label>湿度</label><span>{{ weatherInfo.humidity }}%</span></div>
            <div class="wd-item"><label>风向</label><span>{{ weatherInfo.windDir }}</span></div>
            <div class="wd-item"><label>风速</label><span>{{ weatherInfo.windSpeed }} km/h</span></div>
            <div class="wd-item"><label>气压</label><span>{{ weatherInfo.pressure }} hPa</span></div>
            <div class="wd-item"><label>能见度</label><span>{{ weatherInfo.vis }} km</span></div>
          </div>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, onMounted } from 'vue'
import { Search, Plus, Delete, Cloudy } from '@element-plus/icons-vue'
import request from '@/utils/request'
import { ElMessage, ElMessageBox } from 'element-plus'

const regions = ref([])
const dlg = ref(false)
const saving = ref(false)
const searchKeyword = ref('')
const searchLoading = ref(false)
const searchResults = ref([])
const formSearchLoading = ref(false)

const weatherDlg = ref(false)
const weatherLoading = ref(false)
const weatherCity = ref('')
const weatherInfo = ref(null)

const form = ref({
  keyword: '',
  name: '',
  centerLng: 116.46,
  centerLat: 39.92,
  radiusKm: 100,
  description: ''
})

const load = async () => {
  try {
    const r = await request.get('/v1/regions')
    regions.value = r.data || []
    // 加载每个区域的实时天气
    regions.value.forEach(r => loadRegionWeather(r))
  } catch { /* ignore */ }
}

const loadRegionWeather = async (region) => {
  try {
    const res = await request.get('/v1/weather/now', {
      params: { location: `${region.centerLng},${region.centerLat}` }
    })
    if (res.data && res.data.now) {
      region._weather = res.data.now
    }
  } catch { /* ignore */ }
}

const searchCity = async () => {
  if (!searchKeyword.value.trim()) return
  searchLoading.value = true
  try {
    const r = await request.get('/v1/weather/geo/city', {
      params: { location: searchKeyword.value, number: 20 }
    })
    if (r.data && r.data.location) {
      searchResults.value = r.data.location
    } else {
      searchResults.value = []
      ElMessage.warning('未找到相关城市')
    }
  } catch {
    ElMessage.error('搜索失败')
  } finally {
    searchLoading.value = false
  }
}

const selectSearchResult = (r) => {
  form.value.name = r.name
  form.value.centerLng = parseFloat(r.lon)
  form.value.centerLat = parseFloat(r.lat)
  form.value.keyword = r.name
  searchResults.value = []
  dlg.value = true
}

const searchForForm = async () => {
  if (!form.value.keyword) return
  formSearchLoading.value = true
  try {
    const r = await request.get('/v1/weather/geo/city', {
      params: { location: form.value.keyword, number: 1 }
    })
    if (r.data && r.data.location && r.data.location[0]) {
      const loc = r.data.location[0]
      form.value.centerLng = parseFloat(loc.lon)
      form.value.centerLat = parseFloat(loc.lat)
      form.value.name = form.value.name || loc.name
      ElMessage.success('已定位')
    } else {
      ElMessage.warning('未找到')
    }
  } catch {
    ElMessage.error('查询失败')
  } finally {
    formSearchLoading.value = false
  }
}

const showAdd = () => {
  form.value = { keyword: '', name: '', centerLng: 116.46, centerLat: 39.92, radiusKm: 100, description: '' }
  dlg.value = true
}

const save = async () => {
  if (!form.value.name || !form.value.centerLng || !form.value.centerLat) {
    ElMessage.warning('请填写名称坐标')
    return
  }
  saving.value = true
  try {
    const r = await request.post('/v1/regions', {
      name: form.value.name,
      centerLng: form.value.centerLng,
      centerLat: form.value.centerLat,
      radiusKm: form.value.radiusKm || 100,
      description: form.value.description
    })
    ElMessage.success('已添加')
    dlg.value = false
    load()
  } catch {
    ElMessage.error('添加失败')
  } finally {
    saving.value = false
  }
}

const delRegion = async id => {
  try {
    await ElMessageBox.confirm('确定删除该监控区域？', '提示', { type: 'warning' })
    await request.delete(`/v1/regions/${id}`)
    ElMessage.success('已删除')
    load()
  } catch { /* ignore */ }
}

const viewWeather = async (region) => {
  weatherCity.value = region.name
  weatherInfo.value = region._weather || null
  weatherDlg.value = true

  if (!weatherInfo.value) {
    weatherLoading.value = true
    try {
      const res = await request.get('/v1/weather/now', {
        params: { location: `${region.centerLng},${region.centerLat}` }
      })
      if (res.data && res.data.now) {
        weatherInfo.value = res.data.now
      }
    } catch { /* ignore */ }
    finally { weatherLoading.value = false }
  }
}

onMounted(load)
</script>

<style scoped>
.reg-panel {
  height: 100%;
  padding: 12px;
}

.reg-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.reg-left {
  display: flex;
  align-items: center;
}

.search-results {
  background: rgba(255, 255, 255, .05);
  border: 1px solid rgba(255, 255, 255, .1);
  border-radius: 8px;
  margin-bottom: 16px;
  max-height: 200px;
  overflow: auto;
}

.sr-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  border-bottom: 1px solid rgba(255, 255, 255, .06);
  font-size: 13px;
  color: rgba(255, 255, 255, .7);
}

.sr-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 8px 12px;
  cursor: pointer;
  transition: background 0.2s;
}

.sr-item:hover {
  background: rgba(var(--theme-accent-rgb), .08);
}

.sr-name {
  font-size: 14px;
  color: rgba(255, 255, 255, .85);
  min-width: 80px;
}

.sr-loc {
  font-size: 12px;
  color: rgba(255, 255, 255, .5);
  flex: 1;
}

.sr-coord {
  font-size: 11px;
  color: rgba(255, 255, 255, .3);
}

.reg-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.03));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.06));
  border-radius: 10px;
  padding: 14px;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.rc-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.rc-name {
  font-size: 15px;
  font-weight: 500;
  color: rgba(255, 255, 255, .85);
}

.rc-actions {
  display: flex;
  gap: 4px;
}

.rc-info {
  flex: 1;
}

.rc-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 12px;
}

.rc-row label {
  color: rgba(255, 255, 255, .4);
  min-width: 36px;
}

.rc-row span {
  color: rgba(255, 255, 255, .6);
}

.rc-weather {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid rgba(255, 255, 255, .06);
}

.rcw-temp {
  font-size: 18px;
  font-weight: 600;
  color: #409eff;
}

.rcw-text {
  font-size: 13px;
  color: rgba(255, 255, 255, .7);
}

.rcw-wind {
  font-size: 11px;
  color: rgba(255, 255, 255, .4);
}

.weather-detail {
  min-height: 200px;
}

.wd-main {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 20px;
}

.wd-icon {
  width: 64px;
  height: 64px;
}

.wd-temp {
  font-size: 48px;
  font-weight: 700;
  color: rgba(255, 255, 255, .9);
}

.wd-text {
  font-size: 18px;
  color: rgba(255, 255, 255, .7);
}

.wd-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.wd-item {
  background: rgba(255, 255, 255, .03);
  border-radius: 6px;
  padding: 10px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.wd-item label {
  font-size: 12px;
  color: rgba(255, 255, 255, .4);
}

.wd-item span {
  font-size: 14px;
  color: rgba(255, 255, 255, .85);
}
</style>
