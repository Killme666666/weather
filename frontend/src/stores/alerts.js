import { defineStore } from 'pinia'
import axios from 'axios'

const api = axios.create({ baseURL: '/api/v1' })
api.interceptors.response.use(r => r, err => { console.warn('[API]', err.config?.url, err.message); return Promise.resolve({ data: { data: [] } }) })

export const useAlertsStore = defineStore('alerts', {
  state: () => ({
    alerts: [],
    loading: false
  }),
  actions: {
    async fetchActive(params = {}) {
      this.loading = true
      try {
        const res = await api.get('/alerts/active', { params })
        this.alerts = res.data.data || []
      } catch { /* ignore */ }
      finally { this.loading = false }
    },
    async fetchHistory(params = {}) {
      try {
        const res = await api.get('/alerts/history', { params })
        return res.data.data || []
      } catch { return [] }
    },
    async acknowledge(alertId) {
      try {
        const res = await api.post(`/alerts/${alertId}/acknowledge`)
        if (res.data.code === 200) {
          this.alerts = this.alerts.map(a => a.alertId === alertId ? { ...a, status: 'ACKNOWLEDGED' } : a)
        }
        return res.data
      } catch { return { code: 500 } }
    },
    pushAlert(alert) {
      const idx = this.alerts.findIndex(a => a.alertId === alert.alertId)
      if (idx >= 0) this.alerts[idx] = alert
      else this.alerts.unshift(alert)
    },
    removeAlert(alertId) {
      this.alerts = this.alerts.filter(a => a.alertId !== alertId)
    }
  }
})
