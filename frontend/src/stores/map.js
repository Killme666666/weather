import { defineStore } from 'pinia'

const BAIDU_AK = 'YOUR_BAIDU_MAP_AK_HERE'

export const useMapStore = defineStore('map', {
  state: () => ({
    type: 'leaflet',
    center: [35, 105],
    zoom: 5,
    baiduLoaded: false
  }),
  actions: {
    toggleType() {
      this.type = this.type === 'leaflet' ? 'baidu' : 'leaflet'
    },
    setCenter(lat, lng) {
      this.center = [lat, lng]
    },
    setZoom(zoom) {
      this.zoom = zoom
    },
    loadBaiduMap() {
      return new Promise((resolve, reject) => {
        if (window.BMapGL) {
          this.baiduLoaded = true
          resolve(window.BMapGL)
          return
        }
        const script = document.createElement('script')
        script.src = `https://api.map.baidu.com/api?v=3.0&type=webgl&ak=${BAIDU_AK}&callback=onBMapCallback`
        window.onBMapCallback = () => {
          this.baiduLoaded = true
          resolve(window.BMapGL)
        }
        script.onerror = reject
        document.head.appendChild(script)
      })
    }
  }
})
