import { defineStore } from 'pinia'
import { useAlertsStore } from './alerts'
import { useEarthquakeStore } from './earthquake'
import { useTyphoonStore } from './typhoon'
import { showAlertNotification } from '../utils/alert'

let ws = null
let reconnectTimer = null

export const useWebSocketStore = defineStore('websocket', {
  state: () => ({
    connected: false,
    messages: [],
    lastEarthquakeAlert: null,
    lastTyphoonAlert: null
  }),
  actions: {
    connect() {
      if (ws && ws.readyState === WebSocket.OPEN) return
      const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:'
      const url = `${protocol}//${location.host}/ws/alerts`

      ws = new WebSocket(url)
      ws.onopen = () => {
        this.connected = true
        console.log('[WS] 已连接')
        if (reconnectTimer) { clearInterval(reconnectTimer); reconnectTimer = null }
      }
      ws.onclose = () => {
        this.connected = false
        console.log('[WS] 已断开，5秒后重连')
        if (!reconnectTimer) {
          reconnectTimer = setInterval(() => this.connect(), 5000)
        }
      }
      ws.onerror = () => { this.connected = false }
      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data)
          this.messages.unshift(msg)
          if (this.messages.length > 100) this.messages.pop()

          const alertsStore = useAlertsStore()
          switch (msg.type) {
            case 'ALERT_NEW':
              alertsStore.pushAlert(msg.data)
              showAlertNotification(msg.data)
              break
            case 'ALERT_UPDATE':
              alertsStore.pushAlert(msg.data)
              showAlertNotification(msg.data)
              break
            case 'ALERT_CANCEL':
              alertsStore.removeAlert(msg.data?.alertId)
              break
            case 'EARTHQUAKE_NEW': {
              const eqStore = useEarthquakeStore()
              const eq = msg.data
              if (eq?.eventId) {
                const exists = eqStore.events.find(e => e.eventId === eq.eventId)
                if (!exists) {
                  eqStore.events.unshift(eq)
                  if (eqStore.events.length > 200) eqStore.events.pop()
                }
              }
              this.lastEarthquakeAlert = eq
              showAlertNotification({
                alertType: '地震速报',
                severity: eq?.severity || 'ORANGE',
                title: `地震 ${eq?.metrics?.magnitude || ''}级 - ${eq?.location?.name || ''}`,
                message: `深度${eq?.metrics?.depth || '?'}km`,
                alertTime: eq?.occurrenceTime
              })
              break
            }
            case 'TYPHOON_UPDATE': {
              const tyStore = useTyphoonStore()
              const ty = msg.data
              if (ty?.eventId) {
                const idx = tyStore.typhoons.findIndex(t => t.eventId === ty.eventId)
                if (idx >= 0) tyStore.typhoons[idx] = ty
                else tyStore.typhoons.unshift(ty)
              }
              this.lastTyphoonAlert = ty
              break
            }
          }
        } catch (e) {
          console.warn('[WS] 解析消息失败:', e)
        }
      }
    },
    disconnect() {
      if (reconnectTimer) { clearInterval(reconnectTimer); reconnectTimer = null }
      if (ws) { ws.close(); ws = null }
      this.connected = false
    }
  }
})
