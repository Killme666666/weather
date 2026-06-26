<!-- eslint-disable vue/multi-word-component-names -->
<template>
  <div class="us-panel">
    <el-scrollbar height="100%">
      <div class="us-sections">
        <!-- 头像 -->
        <div class="us-section">
          <h4>头像</h4>
          <div class="us-avatar-row">
            <div class="us-avatar" @click="previewAvatar">
              <img v-if="userStore.profile && userStore.profile.avatar" :src="avatarUrl" />
              <el-icon v-else size="48">
                <User />
              </el-icon>
            </div>
            <el-upload :show-file-list="false" :before-upload="handleAvatarSelect" accept="image/*">
              <el-button size="small" type="primary" :loading="avatarLoading">上传头像</el-button>
            </el-upload>
            <span class="us-avatar-tip">点击头像可预览大图</span>
          </div>
        </div>

        <!-- 昵称 -->
        <div class="us-section">
          <h4>昵称</h4>
          <div class="us-row">
            <el-input v-model="username" placeholder="请输入昵称" style="width:100%;max-width:280px" size="small" />
            <el-button size="small" type="primary" @click="saveName" :loading="nameLoading">保存</el-button>
          </div>
        </div>

        <!-- 密码 -->
        <div class="us-section">
          <h4>修改密码</h4>
          <!-- step 1: 发送验证码 -->
          <template v-if="pwdStep === 0">
            <p class="us-step-hint">验证码将发送至 {{ maskEmail(userStore.profile && userStore.profile.email) }}</p>
            <div class="us-row">
              <el-button size="small" @click="sendPwdCode" :loading="pwdSendLoading" :disabled="pwdCountdown > 0">
                {{ pwdCountdown > 0 ? `${pwdCountdown}s后重发` : '发送验证码' }}
              </el-button>
              <el-input v-model="pwdCode" placeholder="输入验证码" size="small" style="width:140px" maxlength="6" />
              <el-button size="small" type="primary" @click="verifyPwdCode" :loading="pwdVerifyLoading">下一步</el-button>
            </div>
          </template>
          <!-- step 2: 输入新密码 -->
          <template v-else>
            <p class="us-step-hint" style="color:#67c23a">验证码已通过，请输入新密码</p>
            <div class="us-row" style="flex-direction:column;align-items:flex-start;gap:8px">
              <el-input v-model="newPassword" type="password" placeholder="新密码 (至少6位)"
                style="width:100%;max-width:280px" size="small" show-password />
              <el-input v-model="newPassword2" type="password" placeholder="确认新密码" style="width:100%;max-width:280px"
                size="small" show-password />
              <div style="display:flex;gap:8px">
                <el-button size="small" type="primary" @click="savePassword" :loading="pwdLoading">修改密码</el-button>
                <el-button size="small" @click="pwdStep = 0">返回</el-button>
              </div>
            </div>
          </template>
        </div>

        <!-- 账户信息 -->
        <div class="us-section">
          <h4>账户信息</h4>
          <p style="font-size:13px;color:rgba(255,255,255,.5)">邮箱: {{ userEmail }}</p>
          <p style="font-size:13px;color:rgba(255,255,255,.5)">角色: {{ userRole }}</p>
          <p style="font-size:13px;color:rgba(255,255,255,.5)">注册时间: {{ fmtDate(userCreatedAt) }}</p>
          <p style="font-size:13px;color:rgba(255,255,255,.5)">最后登录: {{ fmtDate(userLastLogin) }}</p>
        </div>

        <!-- 显示设置 -->
        <div class="us-section">
          <h4>显示设置</h4>
          <div class="us-row" style="flex-direction:column;align-items:flex-start;gap:12px">
            <div style="display:flex;align-items:center;gap:12px">
              <el-switch v-model="useDefaultRegion" @change="saveUseDefaultRegion" />
              <span style="font-size:13px;color:rgba(255,255,255,.7)">默认加载订阅区域</span>
              <el-tooltip content="开启后，各监测页面默认显示第一个订阅区域的数据" placement="right">
                <el-icon style="color:rgba(255,255,255,.4)">
                  <QuestionFilled />
                </el-icon>
              </el-tooltip>
            </div>
            <p style="font-size:12px;color:rgba(255,255,255,.4);margin:0">
              {{ useDefaultRegion ? '已开启：各页面将默认加载第一个订阅区域' : '已关闭：各页面默认显示全部区域数据' }}
            </p>
          </div>
        </div>

        <!-- 主题设置 -->
        <div class="us-section">
          <div class="theme-header">
            <h4>主题设置</h4>
            <el-button type="primary" size="small" @click="confirmTheme" :disabled="!themeChanged">
              确认配置
            </el-button>
          </div>
          <div class="us-row" style="flex-direction:column;align-items:center;gap:16px">
            <span style="font-size:13px;color:rgba(255,255,255,.7)">选择背景颜色预览效果</span>

            <!-- 圆形色轮选择器 -->
            <div class="color-wheel-container">
              <canvas ref="colorWheelRef" class="color-wheel" width="220" height="220" @click="onColorWheelClick"
                @mousedown="onColorWheelMouseDown" @mousemove="onColorWheelMouseMove" @mouseup="onColorWheelMouseUp"
                @mouseleave="onColorWheelMouseUp">
              </canvas>
              <!-- 选中颜色指示器 -->
              <div class="wheel-indicator" :style="indicatorStyle"></div>
              <!-- 亮度滑块 -->
              <div class="brightness-slider-container">
                <input type="range" v-model.number="brightness" min="15" max="85" class="brightness-slider"
                  @input="onBrightnessChange" />
                <span class="brightness-label">亮度</span>
              </div>
            </div>

            <!-- 最近使用 -->
            <div v-if="recentColors.length > 0" class="recent-section">
              <span class="recent-label">最近使用</span>
              <div class="color-palette">
                <div v-for="(color, index) in recentColors" :key="'recent-' + index" class="color-item"
                  :class="{ active: previewColor === color }" :style="{ background: color }"
                  @click="previewTheme(color)" :title="color">
                  <el-icon v-if="previewColor === color" class="color-check">
                    <Check />
                  </el-icon>
                </div>
              </div>
            </div>

            <!-- 颜色预览 -->
            <div class="us-row" style="gap:12px;justify-content:center">
              <div class="color-preview-box" :style="{ background: previewColor || currentTheme }"></div>
              <span style="font-size:12px;color:rgba(255,255,255,.6)">{{ previewColorName }}</span>
              <el-button size="small" @click="resetTheme">恢复默认</el-button>
            </div>

            <p style="font-size:12px;color:rgba(255,255,255,.4);margin:0;text-align:center">
              选择颜色后点击"确认配置"应用主题
            </p>
          </div>
        </div>
      </div>
    </el-scrollbar>

    <!-- 头像预览对话框 -->
    <el-dialog v-model="previewVisible" width="auto" center :append-to-body="true" :show-close="false"
      class="avatar-preview-dialog">
      <div class="avatar-preview-wrapper">
        <img :src="avatarUrl" class="avatar-preview-img" />
        <el-button class="avatar-preview-close" circle @click="previewVisible = false">
          <el-icon>
            <Close />
          </el-icon>
        </el-button>
      </div>
    </el-dialog>

    <!-- 头像裁剪对话框 -->
    <el-dialog v-model="cropperVisible" title="裁剪头像" width="500px" :close-on-click-modal="false" :append-to-body="true"
      @close="onCropperClose">
      <div class="cropper-container">
        <vue-cropper ref="cropperRef" :img="cropperImg" :output-size="1" :output-type="'png'" :info="true" :full="true"
          :can-move="true" :can-move-box="true" :original="false" :auto-crop="true" :auto-crop-width="200"
          :auto-crop-height="200" :fixed-box="true" :fixed="true" :fixed-number="[1, 1]" :center-box="true"
          :info-true="true" :high="true" />
      </div>
      <template #footer>
        <el-button @click="cropperVisible = false">取消</el-button>
        <el-button type="primary" @click="cropAndUpload" :loading="avatarLoading">确认上传</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { User, Close, QuestionFilled, Check } from '@element-plus/icons-vue'
import { VueCropper } from 'vue-cropper'
import 'vue-cropper/dist/index.css'

const userStore = useUserStore()
const username = ref('')
const avatarLoading = ref(false)
const nameLoading = ref(false)
const previewVisible = ref(false)

// 默认区域设置
const useDefaultRegion = ref(localStorage.getItem('useDefaultRegion') !== 'false')

// 主题设置
const defaultBgColor = '#0a1628'
const currentTheme = ref(localStorage.getItem('userTheme') || defaultBgColor)
const previewColor = ref('') // 当前预览的颜色
const themeChanged = ref(false) // 是否有未确认的更改
const savedTheme = ref(currentTheme.value) // 已确认保存的主题

// 最近使用的颜色（从localStorage读取）
const recentColors = computed(() => {
  try {
    const saved = JSON.parse(localStorage.getItem('recentThemeColors') || '[]')
    return saved.slice(0, 20) // 最多显示20个（约两行）
  } catch {
    return []
  }
})

// 色轮相关
const colorWheelRef = ref(null)
const brightness = ref(30)
const isDragging = ref(false)
const wheelAngle = ref(0)
const wheelDistance = ref(0)

// 预览颜色名称
const previewColorName = computed(() => {
  return previewColor.value || currentTheme.value
})

// 指示器位置
const indicatorStyle = computed(() => {
  const radius = 100 // 色轮半径
  const x = radius + Math.cos(wheelAngle.value * Math.PI / 180) * wheelDistance.value * radius
  const y = radius + Math.sin(wheelAngle.value * Math.PI / 180) * wheelDistance.value * radius
  return {
    left: x + 'px',
    top: y + 'px',
    background: previewColor.value || currentTheme.value
  }
})

// 绘制色轮
const drawColorWheel = () => {
  const canvas = colorWheelRef.value
  if (!canvas) return

  const ctx = canvas.getContext('2d')
  const centerX = canvas.width / 2
  const centerY = canvas.height / 2
  const radius = Math.min(centerX, centerY) - 10

  // 清空画布
  ctx.clearRect(0, 0, canvas.width, canvas.height)

  // 绘制色轮
  for (let angle = 0; angle < 360; angle++) {
    const startAngle = (angle - 1) * Math.PI / 180
    const endAngle = (angle + 1) * Math.PI / 180

    // 创建渐变
    const gradient = ctx.createRadialGradient(centerX, centerY, 0, centerX, centerY, radius)
    gradient.addColorStop(0, `hsl(${angle}, 10%, ${brightness.value}%)`)
    gradient.addColorStop(0.5, `hsl(${angle}, 70%, ${brightness.value}%)`)
    gradient.addColorStop(1, `hsl(${angle}, 100%, ${brightness.value}%)`)

    ctx.beginPath()
    ctx.moveTo(centerX, centerY)
    ctx.arc(centerX, centerY, radius, startAngle, endAngle)
    ctx.closePath()
    ctx.fillStyle = gradient
    ctx.fill()
  }

  // 添加中心遮罩（让中心更暗）
  const centerGradient = ctx.createRadialGradient(centerX, centerY, 0, centerX, centerY, radius * 0.15)
  centerGradient.addColorStop(0, `rgba(0,0,0,0.3)`)
  centerGradient.addColorStop(1, 'transparent')
  ctx.beginPath()
  ctx.arc(centerX, centerY, radius * 0.15, 0, Math.PI * 2)
  ctx.fillStyle = centerGradient
  ctx.fill()
}

// 获取点击位置的颜色
const getColorAtPosition = (x, y) => {
  const canvas = colorWheelRef.value
  if (!canvas) return null

  const centerX = canvas.width / 2
  const centerY = canvas.height / 2
  const radius = Math.min(centerX, centerY) - 10

  const dx = x - centerX
  const dy = y - centerY
  const distance = Math.sqrt(dx * dx + dy * dy)

  if (distance > radius || distance < 5) return null

  // 计算角度
  let angle = Math.atan2(dy, dx) * 180 / Math.PI
  if (angle < 0) angle += 360

  // 计算饱和度（基于距离中心的远近）
  const saturation = Math.min(100, (distance / radius) * 100)

  // 更新状态
  wheelAngle.value = angle
  wheelDistance.value = distance / radius

  // 转换为HSL颜色，然后转为hex
  return hslToHex(angle, saturation, brightness.value)
}

// HSL转Hex
const hslToHex = (h, s, l) => {
  s /= 100
  l /= 100
  const a = s * Math.min(l, 1 - l)
  const f = n => {
    const k = (n + h / 30) % 12
    const color = l - a * Math.max(Math.min(k - 3, 9 - k, 1), -1)
    return Math.round(255 * color).toString(16).padStart(2, '0')
  }
  return `#${f(0)}${f(8)}${f(4)}`
}

// 色轮点击事件
const onColorWheelClick = (e) => {
  const rect = e.target.getBoundingClientRect()
  const x = e.clientX - rect.left
  const y = e.clientY - rect.top
  const color = getColorAtPosition(x, y)
  if (color) {
    previewTheme(color)
  }
}

// 鼠标按下事件
const onColorWheelMouseDown = (e) => {
  isDragging.value = true
  onColorWheelClick(e)
}

// 鼠标移动事件
const onColorWheelMouseMove = (e) => {
  if (!isDragging.value) return
  const rect = e.target.getBoundingClientRect()
  const x = e.clientX - rect.left
  const y = e.clientY - rect.top
  const color = getColorAtPosition(x, y)
  if (color) {
    previewTheme(color)
  }
}

// 鼠标释放事件
const onColorWheelMouseUp = () => {
  isDragging.value = false
}

// 亮度变化
const onBrightnessChange = () => {
  drawColorWheel()
  // 根据当前角度和距离重新计算颜色
  const color = hslToHex(wheelAngle.value, wheelDistance.value * 100, brightness.value)
  if (color) {
    previewTheme(color)
  }
}

// 初始化主题 - 如果没有保存过，应用默认主题
const initTheme = () => {
  const saved = localStorage.getItem('userTheme')
  if (saved) {
    currentTheme.value = saved
    applyTheme(saved)
  } else {
    applyTheme(defaultBgColor)
  }
}

// 账户信息计算属性（避免模板中使用可选链）
const userEmail = computed(() => userStore.profile ? userStore.profile.email || '-' : '-')
const userRole = computed(() => userStore.profile ? userStore.profile.role || '-' : '-')
const userCreatedAt = computed(() => userStore.profile ? userStore.profile.createdAt : null)
const userLastLogin = computed(() => userStore.profile ? userStore.profile.lastLoginAt : null)

// 保存默认区域设置
const saveUseDefaultRegion = (val) => {
  localStorage.setItem('useDefaultRegion', String(val))
  ElMessage.success(val ? '已开启默认加载订阅区域' : '已关闭默认加载订阅区域')
}

// 主题设置方法
// 预览主题（不保存）
const previewTheme = (color) => {
  previewColor.value = color
  themeChanged.value = true
  applyTheme(color) // 临时应用预览
}

// 确认配置主题
const confirmTheme = () => {
  const color = previewColor.value || currentTheme.value
  currentTheme.value = color
  savedTheme.value = color
  applyTheme(color)
  saveTheme(color)
  themeChanged.value = false
  previewColor.value = ''
  addRecentColor(color)
  ElMessage.success('主题已配置')
}

// 添加到最近使用
const addRecentColor = (color) => {
  try {
    let recent = JSON.parse(localStorage.getItem('recentThemeColors') || '[]')
    // 去重并添加到开头
    recent = recent.filter(c => c !== color)
    recent.unshift(color)
    // 最多保存20个
    recent = recent.slice(0, 20)
    localStorage.setItem('recentThemeColors', JSON.stringify(recent))
  } catch { /* ignore */ }
}

const resetTheme = () => {
  currentTheme.value = defaultBgColor
  savedTheme.value = defaultBgColor
  previewColor.value = ''
  themeChanged.value = false
  applyTheme(defaultBgColor)
  saveTheme(defaultBgColor)
  ElMessage.success('已恢复默认主题')
}

// 主题颜色映射（与App.vue保持一致）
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

// 颜色转换工具
const hexToRgb = (hex) => {
  const result = /^#?([a-f\d]{2})([a-f\d]{2})([a-f\d]{2})$/i.exec(hex)
  return result ? `${parseInt(result[1], 16)},${parseInt(result[2], 16)},${parseInt(result[3], 16)}` : '10,22,40'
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

const applyTheme = (color) => {
  const root = document.documentElement
  root.style.setProperty('--theme-bg', color)
  root.style.setProperty('--theme-bg-rgb', hexToRgb(color))

  // 获取派生色（如果是自定义颜色，动态计算）
  const derived = themeColorMap[color] || generateDerivedColors(color)
  root.style.setProperty('--theme-card-bg', derived.card)
  root.style.setProperty('--theme-card-border', derived.border)
  root.style.setProperty('--theme-sidebar-bg', derived.sidebar)

  // 直接设置背景
  document.body.style.background = color
  const appEl = document.getElementById('app')
  if (appEl) appEl.style.background = color
}

const saveTheme = (color) => {
  const email = userStore.profile?.email || 'default'
  localStorage.setItem('userTheme_' + email, color)
  localStorage.setItem('userTheme', color)
}

const loadTheme = () => {
  const email = userStore.profile?.email || 'default'
  const saved = localStorage.getItem('userTheme_' + email) || localStorage.getItem('userTheme')
  if (saved) {
    currentTheme.value = saved
    applyTheme(saved)
  }
}

// 裁剪相关
const cropperVisible = ref(false)
const cropperRef = ref(null)
const cropperImg = ref('')

// 计算头像URL - 使用store中的时间戳避免缓存
const avatarUrl = computed(() => {
  const avatar = userStore.profile?.avatar
  if (!avatar) return ''
  // 如果已经是完整URL则直接返回
  if (avatar.startsWith('http')) return avatar + '?t=' + userStore.avatarTimestamp
  // 确保路径以 / 开头，不添加 /api 前缀（静态资源直接由后端提供）
  const url = avatar.startsWith('/') ? avatar : '/' + avatar
  return url + '?t=' + userStore.avatarTimestamp
})

// 预览头像
const previewAvatar = () => {
  if (userStore.profile?.avatar) {
    previewVisible.value = true
  }
}

// 选择头像文件后打开裁剪框
const handleAvatarSelect = (file) => {
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('文件不能超过10MB')
    return false
  }

  // 读取文件为 base64
  const reader = new FileReader()
  reader.onload = (e) => {
    cropperImg.value = e.target.result
    cropperVisible.value = true
  }
  reader.readAsDataURL(file)
  return false // 阻止 el-upload 自动上传
}

// 裁剪完成后上传
const cropAndUpload = () => {
  if (!cropperRef.value) return
  avatarLoading.value = true

  cropperRef.value.getCropBlob((blob) => {
    // 将 blob 转为 File 对象
    const file = new File([blob], 'avatar.png', { type: 'image/png' })
    uploadAvatarFile(file)
  })
}

// 上传头像文件
const uploadAvatarFile = async (file) => {
  try {
    const r = await userStore.uploadAvatar(file)
    ElMessage.success(r.message || '头像已更新')
    cropperVisible.value = false
  } catch {
    ElMessage.error('上传失败')
  } finally {
    avatarLoading.value = false
  }
}

// 裁剪框关闭时清理
const onCropperClose = () => {
  cropperImg.value = ''
}

// 密码修改
const pwdStep = ref(0)
const pwdCode = ref('')
const newPassword = ref('')
const newPassword2 = ref('')
const pwdSendLoading = ref(false)
const pwdVerifyLoading = ref(false)
const pwdLoading = ref(false)
const pwdCountdown = ref(0)
let pwdTimer = null

onMounted(async () => {
  await userStore.fetchProfile()
  username.value = userStore.profile?.username || ''
  loadTheme()
  initTheme()
  // 绘制色轮
  setTimeout(() => {
    drawColorWheel()
  }, 100)
})

// 离开页面时恢复已保存的主题
onUnmounted(() => {
  if (themeChanged.value) {
    // 有未确认的更改，恢复到已保存的主题
    applyTheme(savedTheme.value)
  }
})

watch(() => userStore.profile, (p) => {
  if (p) username.value = p.username || ''
})

const maskEmail = (e) => { if (!e) return ''; const p = e.split('@'); return p[0].substring(0, Math.min(3, p[0].length)) + '***@' + p[1] }
const fmtDate = (d) => { if (!d) return '-'; try { return d.substring(0, 10) } catch { return d } }

const saveName = async () => {
  if (!username.value.trim()) return ElMessage.warning('昵称不能为空')
  nameLoading.value = true
  try { const r = await userStore.updateUsername(username.value.trim()); ElMessage.success(r.message || '已更新') }
  catch { ElMessage.error('更新失败') }
  finally { nameLoading.value = false }
}

// ========== 密码流程 ==========
const startCountdown = (ref, timer) => {
  ref.value = 60
  if (timer) clearInterval(timer)
  return setInterval(() => { ref.value--; if (ref.value <= 0) clearInterval(timer) }, 1000)
}

const sendPwdCode = async () => {
  pwdSendLoading.value = true
  try {
    const r = await userStore.sendVerifyCode('CHANGE_PASSWORD')
    ElMessage.success(r.data?.message || '验证码已发送')
    pwdTimer = startCountdown(pwdCountdown, pwdTimer)
  } catch { ElMessage.error('发送失败') }
  finally { pwdSendLoading.value = false }
}

const verifyPwdCode = async () => {
  if (!pwdCode.value) return ElMessage.warning('请输入验证码')
  pwdVerifyLoading.value = true
  try {
    await userStore.verifyCode(pwdCode.value, 'CHANGE_PASSWORD')
    pwdStep.value = 1
    ElMessage.success('验证通过')
  } catch { ElMessage.error('验证码错误') }
  finally { pwdVerifyLoading.value = false }
}

const savePassword = async () => {
  if (!newPassword.value || newPassword.value.length < 6) return ElMessage.warning('密码至少6位')
  if (newPassword.value !== newPassword2.value) return ElMessage.warning('两次密码不一致')
  pwdLoading.value = true
  try {
    await userStore.updatePassword(pwdCode.value, newPassword.value)
    ElMessage.success('密码已修改')
    pwdStep.value = 0; pwdCode.value = ''; newPassword.value = ''; newPassword2.value = ''
  } catch { ElMessage.error('修改失败') }
  finally { pwdLoading.value = false }
}
</script>

<style scoped>
.us-panel {
  height: 100%;
  padding: 20px;
  box-sizing: border-box;
  background: radial-gradient(circle at 50% 50%,
      rgba(var(--theme-bg-rgb, 10, 22, 40), 0.8) 0%,
      var(--theme-bg, #0a1628) 100%);
}

.us-sections {
  display: flex;
  flex-direction: column;
  gap: 24px;
  max-width: 600px;
  padding-bottom: 20px;
}

.us-section {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  backdrop-filter: var(--stitch-glass-blur, blur(10px));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--stitch-radius, 16px);
  padding: 20px 24px;
  transition: all 0.3s ease;
}

.us-section:hover {
  border-color: rgba(255, 255, 255, 0.18);
  box-shadow: 0 0 20px rgba(var(--theme-bg-rgb, 10, 22, 40), 0.3);
}

.us-section h4 {
  margin: 0 0 16px;
  font-family: var(--font-display, 'Outfit', sans-serif);
  font-size: 14px;
  font-weight: 600;
  color: var(--stitch-text-primary, #EAECF0);
  letter-spacing: 0.05em;
  text-transform: uppercase;
}

.us-avatar-row {
  display: flex;
  align-items: center;
  gap: 20px
}

.us-avatar {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: rgba(0, 221, 221, 0.1);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all 0.3s ease;
  border: 2px solid rgba(0, 255, 255, 0.3);
}

.us-avatar:hover {
  transform: scale(1.05);
  border-color: rgba(0, 255, 255, 0.5);
  box-shadow: 0 0 20px rgba(0, 221, 221, 0.2);
}

.us-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover
}

.us-avatar-tip {
  font-size: 12px;
  color: var(--stitch-text-tertiary, rgba(255, 255, 255, 0.5));
}

.us-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap
}

.us-step-hint {
  font-size: 12px;
  color: var(--stitch-text-tertiary, rgba(255, 255, 255, 0.5));
  margin: 0 0 12px
}

.avatar-preview-img {
  max-width: 80vw;
  max-height: 80vh;
  object-fit: contain;
  display: block;
  border-radius: var(--stitch-radius, 16px);
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.4);
}

/* 头像预览对话框样式 */
.avatar-preview-wrapper {
  position: relative;
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 10px;
}

.avatar-preview-close {
  position: absolute;
  top: -10px;
  right: -10px;
  z-index: 10;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  color: #fff;
  transition: all 0.3s ease;
}

.avatar-preview-close:hover {
  background: var(--theme-sidebar-bg, rgba(20, 30, 50, 0.9));
  border-color: rgba(255, 255, 255, 0.2);
  color: #fff;
  box-shadow: 0 0 15px rgba(var(--theme-bg-rgb, 10, 22, 40), 0.3);
}

/* 确保对话框内容居中 */
:deep(.el-dialog) {
  background: transparent;
  box-shadow: none;
  max-width: 90vw;
}

:deep(.el-dialog__header) {
  display: none;
}

:deep(.el-dialog__body) {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 0;
}

.cropper-container {
  width: 100%;
  height: 350px;
  background: var(--theme-bg, #0a1628);
  border-radius: var(--stitch-radius, 16px);
  overflow: hidden;
}

/* 调色盘样式 */
.color-palette {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding: 8px 0;
}

.color-item {
  width: 44px;
  height: 44px;
  border-radius: var(--radius-md, 10px);
  cursor: pointer;
  border: 2px solid transparent;
  transition: all 0.3s ease;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.color-item:hover {
  transform: scale(1.1);
  border-color: rgba(var(--theme-accent-rgb), 0.5);
  box-shadow: 0 0 15px rgba(var(--theme-accent-rgb), 0.3);
}

.color-item.active {
  border-color: var(--theme-accent, var(--stitch-primary, #00dddd));
  box-shadow: 0 0 0 2px rgba(var(--theme-accent-rgb), 0.3);
}

.color-check {
  color: #fff;
  font-size: 18px;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.5);
  filter: drop-shadow(0 0 4px rgba(0, 221, 221, 0.5));
}

/* 主题设置头部 */
.theme-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.theme-header h4 {
  margin: 0;
}

/* 最近使用区域 */
.recent-section {
  width: 100%;
}

.recent-label {
  font-size: 12px;
  color: var(--stitch-text-tertiary, rgba(255, 255, 255, 0.5));
  display: block;
  margin-bottom: 12px;
  font-weight: 500;
  letter-spacing: 0.05em;
  text-transform: uppercase;
}

/* 圆形色轮选择器样式 */
.color-wheel-container {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 20px;
}

.color-wheel {
  border-radius: 50%;
  cursor: crosshair;
  box-shadow: 0 0 30px rgba(0, 221, 221, 0.2);
  border: 2px solid rgba(0, 255, 255, 0.3);
  transition: all 0.3s ease;
}

.color-wheel:hover {
  transform: scale(1.02);
  box-shadow: 0 0 40px rgba(0, 221, 221, 0.3);
}

.wheel-indicator {
  position: absolute;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  border: 3px solid #fff;
  box-shadow: 0 0 10px rgba(0, 0, 0, 0.5), 0 0 20px rgba(0, 221, 221, 0.3);
  transform: translate(-50%, -50%);
  pointer-events: none;
  z-index: 10;
}

.brightness-slider-container {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  max-width: 240px;
}

.brightness-slider {
  flex: 1;
  -webkit-appearance: none;
  appearance: none;
  height: 8px;
  background: linear-gradient(to right,
      hsl(0, 0%, 15%),
      hsl(0, 0%, 50%),
      hsl(0, 0%, 85%));
  border-radius: 4px;
  outline: none;
  cursor: pointer;
  transition: all 0.3s ease;
}

.brightness-slider::-webkit-slider-thumb {
  -webkit-appearance: none;
  appearance: none;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #fff;
  border: 2px solid rgba(0, 0, 0, 0.2);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3), 0 0 10px rgba(0, 221, 221, 0.2);
  cursor: pointer;
  transition: all 0.3s ease;
}

.brightness-slider::-webkit-slider-thumb:hover {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3), 0 0 20px rgba(0, 221, 221, 0.3);
}

.brightness-slider::-moz-range-thumb {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #fff;
  border: 2px solid rgba(0, 0, 0, 0.2);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3), 0 0 10px rgba(0, 221, 221, 0.2);
  cursor: pointer;
  transition: all 0.3s ease;
}

.brightness-slider::-moz-range-thumb:hover {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.3), 0 0 20px rgba(0, 221, 221, 0.3);
}

.brightness-label {
  font-size: 12px;
  color: var(--stitch-text-secondary, rgba(255, 255, 255, 0.7));
  min-width: 30px;
  font-weight: 500;
}

/* 颜色预览框 */
.color-preview-box {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  border: 2px solid rgba(0, 255, 255, 0.3);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.3), 0 0 15px rgba(0, 221, 221, 0.2);
  transition: all 0.3s ease;
}

/* 表单元素深色玻璃态样式 */
:deep(.el-input__wrapper) {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  backdrop-filter: var(--stitch-glass-blur, blur(10px));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: 10px;
  box-shadow: none;
  transition: all 0.3s ease;
}

:deep(.el-input__wrapper:hover) {
  border-color: rgba(255, 255, 255, 0.2);
  box-shadow: 0 0 10px rgba(var(--theme-bg-rgb, 10, 22, 40), 0.2);
}

:deep(.el-input__wrapper.is-focus) {
  border-color: var(--stitch-primary, #00dddd);
  box-shadow: 0 0 15px rgba(var(--theme-bg-rgb, 10, 22, 40), 0.3);
}

:deep(.el-input__inner) {
  color: var(--stitch-text-primary, #EAECF0);
  font-family: 'Inter', sans-serif;
}

:deep(.el-input__inner::placeholder) {
  color: var(--stitch-text-tertiary, rgba(255, 255, 255, 0.5));
}

:deep(.el-button) {
  font-family: 'Inter', sans-serif;
  font-weight: 500;
  letter-spacing: 0.05em;
  transition: all 0.3s ease;
}

:deep(.el-button--primary) {
  background: var(--stitch-primary, #00dddd);
  border-color: var(--stitch-primary, #00dddd);
  color: var(--stitch-surface, #0d1515);
}

:deep(.el-button--primary:hover) {
  background: rgba(0, 221, 221, 0.9);
  border-color: rgba(0, 221, 221, 0.9);
  box-shadow: 0 0 20px rgba(0, 221, 221, 0.3);
}

:deep(.el-button--primary:active) {
  transform: scale(0.98);
}

:deep(.el-button--default) {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  color: var(--stitch-text-primary, #EAECF0);
}

:deep(.el-button--default:hover) {
  border-color: rgba(255, 255, 255, 0.2);
  color: var(--stitch-primary, #00dddd);
}

:deep(.el-switch) {
  --el-switch-on-color: var(--stitch-primary, #00dddd);
  --el-switch-off-color: rgba(255, 255, 255, 0.1);
}

:deep(.el-switch__core) {
  border-color: var(--theme-card-border, rgba(255, 255, 255, 0.08));
}

:deep(.el-upload) {
  display: inline-block;
}

:deep(.el-dialog) {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.04));
  backdrop-filter: var(--stitch-glass-blur, blur(10px));
  border: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  border-radius: var(--stitch-radius, 16px);
}

:deep(.el-dialog__header) {
  border-bottom: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  padding: 20px 24px;
  margin: 0;
}

:deep(.el-dialog__title) {
  color: var(--stitch-text-primary, #EAECF0);
  font-family: 'Inter', sans-serif;
  font-weight: 600;
}

:deep(.el-dialog__body) {
  padding: 24px;
}

:deep(.el-dialog__footer) {
  border-top: 1px solid var(--theme-card-border, rgba(255, 255, 255, 0.08));
  padding: 16px 24px;
}

:deep(.el-tooltip__trigger) {
  outline: none;
}
</style>
