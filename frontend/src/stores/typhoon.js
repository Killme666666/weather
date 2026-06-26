import { defineStore } from 'pinia'
import axios from 'axios'

const api = axios.create({ baseURL: '/api/v1' })
api.interceptors.response.use(r => r, err => { console.warn('[API]', err.config?.url, err.message); return Promise.resolve({ data: { data: [] } }) })

export const useTyphoonStore = defineStore('typhoon', {
  state: () => ({
    typhoons: [],
    tracks: {},
    loading: false,
    lastUpdated: null
  }),
  actions: {
    async fetchActive() {
      this.loading = true
      try {
        const res = await api.get('/typhoons/active')
        this.typhoons = res.data.data || []
        this.lastUpdated = new Date().toISOString()
      } catch { /* ignore */ }
      finally { this.loading = false }
    },
    async fetchTrack(typhoonId, includeForecast = false) {
      try {
        const res = await api.get(`/typhoons/${typhoonId}/track`, {
          params: { includeForecast: includeForecast ? 'true' : 'false' }
        })
        this.tracks[typhoonId] = res.data.data || []
        return this.tracks[typhoonId]
      } catch { return [] }
    }
  }
})
