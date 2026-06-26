import { defineStore } from 'pinia'
import request from '@/utils/request'

export const useRegionStore = defineStore('region', {
  state: () => ({
    regions: [],
    loading: false
  }),
  getters: {
    // 第一个区域作为默认区域
    defaultRegion(state) {
      return state.regions.length > 0 ? state.regions[0] : null
    },
    defaultLocation() {
      const r = this.defaultRegion
      if (!r) return '116.41,39.92' // 北京 fallback
      return r.centerLng + ',' + r.centerLat
    }
  },
  actions: {
    async fetchAll() {
      this.loading = true
      try {
        const res = await request.get('/v1/regions')
        // request 拦截器返回 Result 对象 {code, message, data}
        this.regions = res.data || []
        // 保存默认区域到 localStorage
        if (this.regions.length > 0) {
          const first = this.regions[0]
          localStorage.setItem('defaultRegion', JSON.stringify({
            regionId: first.regionId,
            name: first.name,
            centerLat: first.centerLat,
            centerLng: first.centerLng
          }))
        }
      } catch (e) {
        console.warn('加载区域列表失败:', e)
      } finally {
        this.loading = false
      }
    },
    async add(region) {
      const res = await request.post('/v1/regions', region)
      if (res && res.code === 200) {
        await this.fetchAll()
      }
      return res
    },
    async remove(regionId) {
      const res = await request.delete(`/v1/regions/${regionId}`)
      if (res && res.code === 200) {
        this.regions = this.regions.filter(r => r.regionId !== regionId)
      }
      return res
    },
    // 获取默认区域位置（供其他页面使用）
    getDefaultLocation() {
      // 优先从 store 内存获取
      if (this.defaultLocation) return this.defaultLocation
      // fallback: 从 localStorage 获取
      try {
        const saved = JSON.parse(localStorage.getItem('defaultRegion') || '{}')
        if (saved.centerLng && saved.centerLat) {
          return saved.centerLng + ',' + saved.centerLat
        }
      } catch { /* ignore */ }
      return '116.41,39.92' // 北京
    },

    // 获取用户是否启用默认区域
    getUseDefaultRegion() {
      const val = localStorage.getItem('useDefaultRegion')
      return val !== 'false' // 默认为 true
    },

    // 设置用户是否启用默认区域
    setUseDefaultRegion(value) {
      localStorage.setItem('useDefaultRegion', String(value))
    },

    // 获取第一个区域ID
    getFirstRegionId() {
      if (this.regions.length > 0) {
        return this.regions[0].regionId
      }
      return ''
    },

    // 根据ID获取区域
    getRegionById(regionId) {
      return this.regions.find(r => r.regionId === regionId) || null
    }
  }
})
