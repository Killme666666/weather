const { defineConfig } = require('@vue/cli-service')

// 判断是否为内网穿透环境
const isPublicNetwork = process.env.VUE_APP_PUBLIC_NETWORK === 'true'

module.exports = defineConfig({
  publicPath: '/',
  transpileDependencies: true,
  devServer: {
    host: '0.0.0.0',
    port: 8081,
    allowedHosts: 'all',
    // 彻底禁用客户端脚本，解决内网穿透下的 hot-update.json 404 和连接重置问题
    client: false,
    // 禁用热更新和实时重载
    hot: false,
    liveReload: false,
    proxy: {
      // 所有 /api 请求代理到后端 8080 端口
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // AJ-Captcha 验证码接口
      '/captcha': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // 3D 地球气象数据 (后端 WeatherResourceController 从文件系统提供)
      '/earth/data/weather': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // 头像文件 (后端提供 /uploads/**)
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // WebSocket 代理（仅 /ws/alerts，避免拦截 dev server 自身心跳）
      '/ws/alerts': {
        target: 'ws://localhost:8080',
        ws: true,
        changeOrigin: true
      }
    }
  },
  // // 注入环境变量到前端
  // chainWebpack: config => {
  //   config.plugin('define').tap(args => {
  //     args[0]['process.env.VUE_APP_API_BASE'] = isPublicNetwork
  //       ? JSON.stringify('YOUR_PUBLIC_API_BASE_URL_HERE')
  //       : JSON.stringify('')
  //     return args
  //   })
  // }
})
