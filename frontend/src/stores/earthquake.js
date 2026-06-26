import { defineStore } from 'pinia'
import axios from 'axios'

const api = axios.create({ baseURL: '/api/v1' })
api.interceptors.response.use(r => r, err => { console.warn('[API]', err.config?.url, err.message); return Promise.resolve({ data: { data: [] } }) })

export const useEarthquakeStore = defineStore('earthquake', {
  state: () => ({
    events: [],
    loading: false,
    totalCount: 0,
    metadata: null,
    catalogs: [],
    contributors: [],
    // GeoServe 结果
    geoservePlaces: [],
    geoserveRegion: null,
    // NSHMP 危害结果
    hazardData: null,
    deaggData: null,
    // Seismic Design
    designData: null
  }),

  actions: {
    // ========== FDSN 查询 ==========

    /** 完整查询 - 支持全部 FDSN 参数 */
    async query(params = {}) {
      this.loading = true
      try {
        const res = await api.get('/earthquakes/query', { params })
        this.events = res.data.data || []
        return this.events
      } finally {
        this.loading = false
      }
    },

    /** 统计地震数量 */
    async count(params = {}) {
      const res = await api.get('/earthquakes/count', { params })
      this.totalCount = res.data.data?.count || 0
      return this.totalCount
    },

    /** 获取详情 */
    async fetchDetail(eventId) {
      const res = await api.get(`/earthquakes/${eventId}`)
      return res.data.data || null
    },

    // 兼容旧接口
    async fetchRealtime(params = {}) {
      this.loading = true
      try {
        const res = await api.get('/earthquakes/realtime', { params })
        this.events = res.data.data || []
      } finally {
        this.loading = false
      }
    },

    // ========== 元数据 ==========

    async fetchMetadata() {
      const res = await api.get('/earthquakes/metadata')
      this.metadata = res.data.data || {}
      return this.metadata
    },

    async fetchCatalogs() {
      const res = await api.get('/earthquakes/catalogs')
      this.catalogs = res.data.data || []
      return this.catalogs
    },

    async fetchContributors() {
      const res = await api.get('/earthquakes/contributors')
      this.contributors = res.data.data || []
      return this.contributors
    },

    // ========== GeoServe ==========

    async fetchGeoservePlaces(lat, lng, maxradiuskm = 100, limit = 5) {
      const res = await api.get('/earthquakes/geoserve/places', {
        params: { latitude: lat, longitude: lng, maxradiuskm, limit }
      })
      this.geoservePlaces = res.data.data || []
      return this.geoservePlaces
    },

    async fetchGeoserveRegion(lat, lng, type = 'fe') {
      const res = await api.get('/earthquakes/geoserve/regions', {
        params: { latitude: lat, longitude: lng, type }
      })
      this.geoserveRegion = res.data.data || null
      return this.geoserveRegion
    },

    // ========== NSHMP 危害 ==========

    async fetchHazard(lng, lat, edition = 'E2014', region = 'WUS', imt = 'PGA', vs30 = 760) {
      const res = await api.get('/earthquakes/hazard', {
        params: { longitude: lng, latitude: lat, edition, region, imt, vs30 }
      })
      this.hazardData = res.data.data || null
      return this.hazardData
    },

    async fetchDeagg(lng, lat, edition = 'E2014', region = 'WUS', imt = 'PGA', vs30 = 760, returnPeriod = 2475) {
      const res = await api.get('/earthquakes/deagg', {
        params: { longitude: lng, latitude: lat, edition, region, imt, vs30, returnPeriod }
      })
      this.deaggData = res.data.data || null
      return this.deaggData
    },

    // ========== Seismic Design ==========

    async fetchSeismicDesign(code, lat, lng, siteClass, riskCategory) {
      const res = await api.get(`/earthquakes/design/${code}`, {
        params: { latitude: lat, longitude: lng, siteClass, riskCategory }
      })
      this.designData = res.data.data || null
      return this.designData
    }
  }
})
