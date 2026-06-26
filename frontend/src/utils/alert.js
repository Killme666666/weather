import { ElNotification } from 'element-plus'
import { h } from 'vue'

let audioCtx = null
export function playAlertSound(severity) {
  try {
    if (!audioCtx) audioCtx = new (window.AudioContext || window.webkitAudioContext)()
    const oscillator = audioCtx.createOscillator()
    const gain = audioCtx.createGain()
    oscillator.connect(gain)
    gain.connect(audioCtx.destination)
    const freq = severity === 'RED' ? 880 : severity === 'ORANGE' ? 660 : 440
    oscillator.frequency.value = freq
    oscillator.type = 'square'
    gain.gain.value = 0.08
    oscillator.start()
    oscillator.stop(audioCtx.currentTime + 0.25)
  } catch (e) { /* 静默降级 */ }
}

export function showAlertNotification(alert) {
  ElNotification({
    title: `${alert.alertType || alert.disasterCategory}`,
    message: h('div', [
      h('p', { style: 'font-weight:bold;margin:0 0 4px' }, alert.title || alert.message),
      h('p', { style: 'font-size:12px;color:#999;margin:0' },
        (alert.location?.name || '') + '  ' + (alert.alertTime || ''))
    ]),
    type: alert.severity === 'RED' ? 'error' : alert.severity === 'ORANGE' ? 'warning' : 'info',
    duration: 8000,
    position: 'top-right'
  })
  if (alert.severity === 'RED' || alert.severity === 'ORANGE') {
    playAlertSound(alert.severity)
  }
}
