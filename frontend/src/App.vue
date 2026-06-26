<template>
  <router-view></router-view>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRegionStore } from './stores/region'
import { useUserStore } from './stores/user'

const regionStore = useRegionStore()
const userStore = useUserStore()

// 主题颜色映射（基础色 -> 各组件派生色）
const themeColorMap = {
  '#0a1628': { card: 'rgba(255,255,255,0.04)', border: 'rgba(255,255,255,0.08)', sidebar: 'rgba(20,30,50,0.9)' },
  '#1a1a2e': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(26,26,46,0.9)' },
  '#16213e': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(22,33,62,0.9)' },
  '#0f3460': { card: 'rgba(255,255,255,0.06)', border: 'rgba(255,255,255,0.12)', sidebar: 'rgba(15,52,96,0.9)' },
  '#1b262c': { card: 'rgba(255,255,255,0.04)', border: 'rgba(255,255,255,0.08)', sidebar: 'rgba(27,38,44,0.9)' },
  '#2c3e50': { card: 'rgba(255,255,255,0.06)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(44,62,80,0.9)' },
  '#1a1a1a': { card: 'rgba(255,255,255,0.06)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(26,26,26,0.9)' },
  '#2d132c': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(45,19,44,0.9)' },
  '#1e1e30': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(30,30,48,0.9)' },
  '#0d1b2a': { card: 'rgba(255,255,255,0.04)', border: 'rgba(255,255,255,0.08)', sidebar: 'rgba(13,27,42,0.9)' },
  '#001f3f': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(0,31,63,0.9)' },
  '#0b3d0b': { card: 'rgba(255,255,255,0.05)', border: 'rgba(255,255,255,0.1)', sidebar: 'rgba(11,61,11,0.9)' }
}

// 加载用户主题
const loadUserTheme = () => {
  const email = userStore.profile?.email || 'default'
  const saved = localStorage.getItem('userTheme_' + email) || localStorage.getItem('userTheme')
  if (saved) {
    applyTheme(saved)
  }
}

// 动态计算主题强调色（基于背景色的互补高亮色）
const computeAccentColor = (hex) => {
  const rgb = hexToRgb(hex).split(',').map(Number)
  const r = rgb[0], g = rgb[1], b = rgb[2]
  // 计算亮度
  const luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255
  // 深色背景用青色/蓝绿强调，浅色背景用深蓝强调
  if (luminance < 0.3) {
    // 根据色相偏移：给不同底色配不同的强调色
    const maxC = Math.max(r, g, b)
    if (r === maxC && r > g + 20) return '#4dd0e1'      // 偏红底 → 青色强调
    if (g === maxC && g > r + 20) return '#64b5f6'      // 偏绿底 → 蓝色强调
    return '#5eead4'                                      // 默认深色底 → 薄荷绿
  }
  return '#2563eb'
}

// 应用主题到CSS变量
const applyTheme = (color) => {
  const root = document.documentElement
  root.style.setProperty('--theme-bg', color)
  root.style.setProperty('--theme-bg-rgb', hexToRgb(color))

  // 获取派生色（如果是自定义颜色，动态计算）
  const derived = themeColorMap[color] || generateDerivedColors(color)
  root.style.setProperty('--theme-card-bg', derived.card)
  root.style.setProperty('--theme-card-border', derived.border)
  root.style.setProperty('--theme-sidebar-bg', derived.sidebar)

  // 计算并设置主题强调色
  const accent = computeAccentColor(color)
  root.style.setProperty('--theme-accent', accent)
  root.style.setProperty('--theme-accent-rgb', hexToRgb(accent))
  root.style.setProperty('--theme-accent-glow', accent + '33')
  root.style.setProperty('--theme-accent-hover', accent + '22')

  // 直接设置背景
  document.body.style.background = color
  const appEl = document.getElementById('app')
  if (appEl) appEl.style.background = color

  // 向earth iframe发送主题变化消息
  notifyEarthIframeThemeChange(color, derived)
}

// 通知earth iframe主题变化
const notifyEarthIframeThemeChange = (color, derived) => {
  try {
    const iframes = document.querySelectorAll('iframe[src*="earth"]')
    iframes.forEach(iframe => {
      if (iframe.contentWindow) {
        iframe.contentWindow.postMessage({
          type: 'themeChanged',
          themeBg: color,
          sidebarBg: derived.sidebar,
          cardBorder: derived.border
        }, '*')
      }
    })
  } catch (e) {
    console.warn('通知earth iframe失败:', e)
  }
}

// 根据主色生成派生色
const generateDerivedColors = (hex) => {
  const rgb = hexToRgb(hex).split(',')
  const r = parseInt(rgb[0])
  const g = parseInt(rgb[1])
  const b = parseInt(rgb[2])

  // 生成稍亮的卡片背景和边框
  const lighten = (val, amount) => Math.min(255, val + amount)

  return {
    card: `rgba(${lighten(r, 30)},${lighten(g, 30)},${lighten(b, 30)},0.15)`,
    border: `rgba(${lighten(r, 50)},${lighten(g, 50)},${lighten(b, 50)},0.2)`,
    sidebar: `rgba(${r},${g},${b},0.95)`
  }
}

// 颜色转换工具
const hexToRgb = (hex) => {
  const result = /^#?([a-f\d]{2})([a-f\d]{2})([a-f\d]{2})$/i.exec(hex)
  return result ? `${parseInt(result[1], 16)},${parseInt(result[2], 16)},${parseInt(result[3], 16)}` : '10,22,40'
}

// 应用启动时加载区域列表，确保localStorage有默认区域数据
onMounted(async () => {
  const token = localStorage.getItem('token')
  // 只有已登录用户才调用需要认证的API
  if (token) {
    if (!regionStore.regions.length) {
      await regionStore.fetchAll()
    }
    // 尝试加载用户信息和主题
    try {
      await userStore.fetchProfile()
      loadUserTheme()
    } catch { /* 未登录时忽略 */ }
  }
})
</script>

<style>
:root {
  --theme-bg: #0a1628;
  --theme-bg-rgb: 10, 22, 40;
  --theme-card-bg: rgba(255, 255, 255, 0.04);
  --theme-card-border: rgba(255, 255, 255, 0.08);
  --theme-sidebar-bg: rgba(20, 30, 50, 0.9);

  /* 主题强调色 - 随主题背景动态变化 */
  --theme-accent: #5eead4;
  --theme-accent-rgb: 94, 234, 212;
  --theme-accent-glow: rgba(94, 234, 212, 0.2);
  --theme-accent-hover: rgba(94, 234, 212, 0.13);

  /* WelcomeScreen 使用的变量 */
  --bg-primary: rgba(10, 10, 10, 0.85);
  --bg-secondary: rgba(20, 20, 20, 0.75);
  --bg-card: rgba(30, 30, 30, 0.65);
  --text-primary: rgba(234, 234, 234, 0.9);
  --text-secondary: rgba(180, 180, 180, 0.8);
  --accent-red: rgba(230, 25, 25, 0.9);
  --accent-cyan: rgba(0, 255, 255, 0.8);
  --accent-green: rgba(74, 246, 38, 0.8);
  --accent-blue: rgba(59, 130, 246, 0.8);
  --accent-purple: rgba(168, 85, 247, 0.8);
  --border-color: rgba(255, 255, 255, 0.08);

  /* Stitch设计系统变量 */
  --stitch-glass-bg: rgba(10, 18, 35, 0.7);
  --stitch-glass-border: rgba(0, 255, 255, 0.2);
  --stitch-glass-blur: blur(10px);
  --stitch-primary: #00dddd;
  --stitch-primary-glow: rgba(0, 221, 221, 0.3);
  --stitch-surface: #0d1515;
  --stitch-surface-container: #192121;
  --stitch-text-primary: #EAECF0;
  --stitch-text-secondary: rgba(255, 255, 255, 0.7);
  --stitch-text-tertiary: rgba(255, 255, 255, 0.5);
  --stitch-radius: 16px;

  /* 排版系统 */
  --font-display: 'Outfit', 'Geist', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
  --font-body: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
  --font-mono: 'JetBrains Mono', 'SF Mono', 'Fira Code', monospace;

  /* 层级系统 */
  --radius-sm: 8px;
  --radius-md: 12px;
  --radius-lg: 16px;
  --radius-xl: 20px;
}

html,
body {
  margin: 0;
  padding: 0;
  height: 100%;
  width: 100%;
  overflow: hidden;
  background: var(--theme-bg);
  font-family: var(--font-body);
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
}

#app {
  font-family: var(--font-body);
  -webkit-font-smoothing: antialiased;
  -moz-osx-font-smoothing: grayscale;
  color: var(--stitch-text-primary, #EAECF0);
  height: 100%;
  width: 100%;
  overflow: hidden;
  background: var(--theme-bg);
  position: relative;
}

/* 噪点纹理覆盖层 - 打破纯色的平面感 */
#app::before {
  content: '';
  position: fixed;
  inset: 0;
  opacity: 0.03;
  pointer-events: none;
  z-index: 9999;
  background-image: url("data:image/svg+xml,%3Csvg viewBox='0 0 256 256' xmlns='http://www.w3.org/2000/svg'%3E%3Cfilter id='noise'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23noise)'/%3E%3C/svg%3E");
  background-repeat: repeat;
  background-size: 256px 256px;
}

/* 全局滚动条样式 - 主题联动 */
::-webkit-scrollbar {
  width: 5px;
  height: 5px;
}

::-webkit-scrollbar-track {
  background: transparent;
}

::-webkit-scrollbar-thumb {
  background: rgba(var(--theme-accent-rgb, 94, 234, 212), 0.25);
  border-radius: 10px;
  transition: all 0.3s ease;
}

::-webkit-scrollbar-thumb:hover {
  background: rgba(var(--theme-accent-rgb, 94, 234, 212), 0.45);
}

::-webkit-scrollbar-corner {
  background: transparent;
}

/* 全局选择样式 */
::selection {
  background: rgba(var(--theme-accent-rgb, 94, 234, 212), 0.25);
  color: #fff;
}

/* 全局 heading 排版增强 */
h1,
h2,
h3,
h4,
h5,
h6 {
  font-family: var(--font-display);
  letter-spacing: -0.02em;
}

/* 平滑滚动 */
* {
  scroll-behavior: smooth;
}

/* Element Plus 全局暗色覆盖 - 强调色联动 */
.el-button--primary {
  --el-button-bg-color: var(--theme-accent, #5eead4) !important;
  --el-button-border-color: var(--theme-accent, #5eead4) !important;
  --el-button-hover-bg-color: var(--theme-accent, #5eead4) !important;
  --el-button-hover-border-color: var(--theme-accent, #5eead4) !important;
  color: var(--theme-bg, #0a1628) !important;
  font-weight: 600 !important;
}

.el-tag--success {
  --el-tag-bg-color: rgba(94, 234, 212, 0.15) !important;
  --el-tag-border-color: rgba(94, 234, 212, 0.3) !important;
  --el-tag-text-color: var(--theme-accent, #5eead4) !important;
}

/* 全局过渡动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.25s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
