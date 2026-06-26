<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="region-selector">
    <el-select v-model="selectedRegionId" placeholder="选择监测区域" size="small" style="width: 180px" @change="handleChange"
      clearable>
      <el-option v-if="showAll" label="全部区域" value="" />
      <el-option v-for="region in regions" :key="region.regionId" :label="region.name" :value="region.regionId">
        <span>{{ region.name }}</span>
        <span style="color: #999; font-size: 12px; margin-left: 8px">
          {{ formatCoord(region.centerLng) }}, {{ formatCoord(region.centerLat) }}
        </span>
      </el-option>
    </el-select>
  </div>
</template>

<script setup>
/* eslint-disable no-undef */
import { ref, computed, onMounted, watch } from 'vue'
import { useRegionStore } from '@/stores/region'

const props = defineProps({
  modelValue: {
    type: String,
    default: ''
  },
  showAll: {
    type: Boolean,
    default: true
  },
  useDefault: {
    type: Boolean,
    default: true
  }
})

const emit = defineEmits(['update:modelValue', 'change'])

const regionStore = useRegionStore()
const selectedRegionId = ref(props.modelValue)

// 计算属性
const regions = computed(() => regionStore.regions)

// 获取默认区域ID
const getDefaultRegionId = () => {
  if (!props.useDefault) return ''

  // 从 localStorage 读取用户设置
  const useDefaultRegion = localStorage.getItem('useDefaultRegion')
  if (useDefaultRegion === 'false') return ''

  // 返回第一个区域
  if (regions.value.length > 0) {
    return regions.value[0].regionId
  }
  return ''
}

// 初始化
onMounted(async () => {
  if (regionStore.regions.length === 0) {
    await regionStore.fetchAll()
  }

  // 如果没有传入值，使用默认区域
  if (!props.modelValue && props.useDefault) {
    const defaultId = getDefaultRegionId()
    selectedRegionId.value = defaultId
    emit('update:modelValue', defaultId)
    emit('change', defaultId, getRegionById(defaultId))
  }
})

// 监听外部值变化
watch(() => props.modelValue, (newVal) => {
  selectedRegionId.value = newVal
})

// 获取区域信息
const getRegionById = (id) => {
  return regions.value.find(r => r.regionId === id) || null
}

// 格式化坐标
const formatCoord = (val) => {
  if (val == null) return '--'
  return Number(val).toFixed(2)
}

// 处理变化
const handleChange = (value) => {
  const region = getRegionById(value)
  emit('update:modelValue', value)
  emit('change', value, region)
}

// 获取当前选中的区域
const getSelectedRegion = () => {
  return getRegionById(selectedRegionId.value)
}

// 暴露方法
defineExpose({
  getSelectedRegion,
  getDefaultRegionId
})
</script>

<style scoped>
.region-selector {
  display: inline-flex;
  align-items: center;
}

.region-selector :deep(.el-select) {
  --el-select-border-color-hover: var(--theme-accent, #409eff);
}
</style>
