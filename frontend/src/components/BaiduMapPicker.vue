<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <el-dialog
    v-model="visible"
    title="选择位置"
    width="800px"
    :close-on-click-modal="false"
    @close="handleClose"
    @opened="initMap"
  >
    <div class="map-picker-content">
      <!-- 搜索框 -->
      <div class="search-bar">
        <el-input
          v-model="searchKeyword"
          placeholder="搜索地点..."
          size="default"
          @keyup.enter="searchPlace"
          clearable
        >
          <template #append>
            <el-button @click="searchPlace" :loading="searchLoading">
              <el-icon><Search /></el-icon>
            </el-button>
          </template>
        </el-input>
        <el-button type="primary" @click="locateCurrent" :loading="locating">
          <el-icon><Aim /></el-icon> 定位当前位置
        </el-button>
      </div>

      <!-- 搜索结果 -->
      <div class="search-results" v-if="searchResults.length">
        <div
          v-for="(item, index) in searchResults"
          :key="index"
          class="search-result-item"
          @click="selectSearchResult(item)"
        >
          <el-icon><Location /></el-icon>
          <div class="result-info">
            <span class="result-name">{{ item.name }}</span>
            <span class="result-address">{{ item.address }}</span>
          </div>
        </div>
      </div>

      <!-- 地图容器 -->
      <div ref="mapContainer" class="map-container"></div>

      <!-- 坐标信息 -->
      <div class="coord-info">
        <div class="coord-row">
          <span class="coord-label">纬度:</span>
          <el-input-number
            v-model="selectedLat"
            :precision="6"
            :step="0.01"
            size="small"
            style="width: 160px"
          />
          <span class="coord-label" style="margin-left: 16px">经度:</span>
          <el-input-number
            v-model="selectedLng"
            :precision="6"
            :step="0.01"
            size="small"
            style="width: 160px"
          />
        </div>
        <div class="coord-address" v-if="selectedAddress">
          <el-icon><Location /></el-icon>
          <span>{{ selectedAddress }}</span>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" @click="confirmSelect">确认选择</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/* eslint-disable no-undef */
import { ref, watch, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Aim, Location } from '@element-plus/icons-vue'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  initialLat: {
    type: Number,
    default: 34.02
  },
  initialLng: {
    type: Number,
    default: 113.83
  }
})

const emit = defineEmits(['update:modelValue', 'confirm'])

// 状态
const visible = ref(props.modelValue)
const mapContainer = ref(null)
const searchKeyword = ref('')
const searchLoading = ref(false)
const locating = ref(false)
const searchResults = ref([])

// 选中的坐标
const selectedLat = ref(props.initialLat)
const selectedLng = ref(props.initialLng)
const selectedAddress = ref('')

// 地图实例
let map = null
let marker = null
let geocoder = null

// 监听外部值变化
watch(() => props.modelValue, (newVal) => {
  visible.value = newVal
})

watch(visible, (newVal) => {
  emit('update:modelValue', newVal)
  // 当对话框打开时，更新选中的坐标为初始值
  if (newVal) {
    selectedLat.value = props.initialLat
    selectedLng.value = props.initialLng
    selectedAddress.value = ''
    searchResults.value = []
    searchKeyword.value = ''
    // 延迟初始化地图
    setTimeout(() => initMap(), 100)
  }
})

// 初始化地图
const initMap = async () => {
  await nextTick()
  
  if (!mapContainer.value) return
  
  // 加载百度地图 SDK
  if (!window.BMapGL) {
    await loadBaiduMapSDK()
  }
  
  const BMapGL = window.BMapGL
  
  // 销毁旧地图实例
  if (map) {
    map.destroy()
    map = null
  }
  
  // 创建地图实例
  map = new BMapGL.Map(mapContainer.value)
  
  // 设置中心点
  const point = new BMapGL.Point(selectedLng.value, selectedLat.value)
  map.centerAndZoom(point, 12)
  
  // 启用滚轮缩放
  map.enableScrollWheelZoom(true)
  
  // 添加控件
  map.addControl(new BMapGL.NavigationControl())
  map.addControl(new BMapGL.ScaleControl())
  map.addControl(new BMapGL.MapTypeControl())
  
  // 创建标记
  marker = new BMapGL.Marker(point)
  map.addOverlay(marker)
  
  // 创建地理编码器
  geocoder = new BMapGL.Geocoder()
  
  // 获取初始地址
  getAddress(selectedLng.value, selectedLat.value)
  
  // 点击地图事件
  map.addEventListener('click', (e) => {
    const lng = e.latlng.lng
    const lat = e.latlng.lat
    
    selectedLng.value = lng
    selectedLat.value = lat
    
    // 移动标记
    marker.setPosition(new BMapGL.Point(lng, lat))
    
    // 获取地址
    getAddress(lng, lat)
  })
}

// 加载百度地图 SDK
const loadBaiduMapSDK = () => {
  return new Promise((resolve, reject) => {
    if (window.BMapGL) {
      resolve()
      return
    }
    
    const script = document.createElement('script')
    script.src = 'https://api.map.baidu.com/api?v=1.0&type=webgl&ak=E4805d16520de693a3fe707cdc962045'
    script.onload = () => {
      setTimeout(resolve, 500)
    }
    script.onerror = reject
    document.head.appendChild(script)
  })
}

// 获取地址
const getAddress = (lng, lat) => {
  if (!geocoder) return
  
  const BMapGL = window.BMapGL
  const point = new BMapGL.Point(lng, lat)
  
  geocoder.getLocation(point, (result) => {
    if (result) {
      selectedAddress.value = result.address
    }
  })
}

// 搜索地点
const searchPlace = async () => {
  if (!searchKeyword.value.trim()) {
    ElMessage.warning('请输入搜索关键词')
    return
  }
  
  searchLoading.value = true
  searchResults.value = []
  
  try {
    const BMapGL = window.BMapGL
    const local = new BMapGL.LocalSearch(map, {
      renderOptions: { map: map },
      pageCapacity: 5
    })
    
    local.search(searchKeyword.value)
    
    // 获取搜索结果
    local.setSearchCompleteCallback((results) => {
      searchLoading.value = false
      
      if (results && results.Br) {
        searchResults.value = results.Br.map(item => ({
          name: item.title,
          address: item.address,
          lat: item.point.lat,
          lng: item.point.lng
        }))
      }
    })
  } catch (err) {
    searchLoading.value = false
    ElMessage.error('搜索失败')
  }
}

// 选择搜索结果
const selectSearchResult = (item) => {
  const BMapGL = window.BMapGL
  
  selectedLat.value = item.lat
  selectedLng.value = item.lng
  selectedAddress.value = item.name + ' ' + (item.address || '')
  
  // 移动地图和标记
  if (map && marker) {
    const point = new BMapGL.Point(item.lng, item.lat)
    map.centerAndZoom(point, 15)
    marker.setPosition(point)
  }
  
  searchResults.value = []
  searchKeyword.value = ''
}

// 定位当前位置
const locateCurrent = () => {
  if (!navigator.geolocation) {
    ElMessage.error('浏览器不支持定位功能')
    return
  }
  
  locating.value = true
  
  navigator.geolocation.getCurrentPosition(
    (position) => {
      locating.value = false
      
      const lat = position.coords.latitude
      const lng = position.coords.longitude
      
      selectedLat.value = lat
      selectedLng.value = lng
      
      if (map && marker) {
        const BMapGL = window.BMapGL
        const point = new BMapGL.Point(lng, lat)
        map.centerAndZoom(point, 15)
        marker.setPosition(point)
        getAddress(lng, lat)
      }
      
      ElMessage.success('定位成功')
    },
    (error) => {
      locating.value = false
      ElMessage.error('定位失败: ' + error.message)
    }
  )
}

// 确认选择
const confirmSelect = () => {
  emit('confirm', {
    lat: selectedLat.value,
    lng: selectedLng.value,
    address: selectedAddress.value
  })
  visible.value = false
}

// 关闭对话框
const handleClose = () => {
  searchResults.value = []
  searchKeyword.value = ''
}
</script>

<style scoped>
.map-picker-content {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.search-bar {
  display: flex;
  gap: 12px;
}

.search-results {
  max-height: 200px;
  overflow-y: auto;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
}

.search-result-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.search-result-item:hover {
  background-color: #f5f7fa;
}

.result-info {
  display: flex;
  flex-direction: column;
}

.result-name {
  font-size: 14px;
  color: #303133;
}

.result-address {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.map-container {
  height: 400px;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
}

.coord-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.coord-row {
  display: flex;
  align-items: center;
}

.coord-label {
  font-size: 14px;
  color: #606266;
  margin-right: 8px;
}

.coord-address {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: #909399;
}
</style>
