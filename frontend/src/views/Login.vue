<template>
  <div class="auth-container">
    <!-- 粒子背景层 -->
    <canvas ref="particlesCanvas" class="particles-canvas"></canvas>

    <!-- 地球背景层 -->
    <div class="earth-background" @mousemove="handleMouseMove" @mouseleave="handleMouseLeave">
      <div ref="earthContainer" class="earth-container"></div>
      <div class="earth-glow"></div>
    </div>

    <!-- 扫描线效果 -->
    <div class="scanline-overlay"></div>

    <!-- 登录注册卡片 -->
    <transition name="rotate-fade" mode="out-in">
      <div :key="isLogin ? 'login' : 'register'" class="auth-box">
        <div class="glass-card">
          <div class="card-content">
            <div class="auth-header">
              <div class="header-main">
                <img :src="isLogin ? '/天气图标/太阳可爱晴天.gif' : '/天气图标/天气预报.gif'" alt="Logo" class="side-logo" />
                <h2 class="title">{{ isLogin ? '登录平台' : '新用户注册' }}</h2>
              </div>
              <p class="subtitle">{{ isLogin ? '气象数据可视化分析系统' : '加入我们，探索大气奥秘' }}</p>
            </div>

            <el-form :model="form" :rules="rules" ref="formRef" label-width="90px" label-position="left"
              hide-required-asterisk>
              <el-form-item label="邮箱" prop="email">
                <el-input v-model="form.email" placeholder="请输入邮箱" :prefix-icon="Message"></el-input>
              </el-form-item>

              <el-form-item label="密码" prop="password">
                <el-input v-model="form.password" type="password" placeholder="请输入密码" :prefix-icon="Lock"
                  show-password></el-input>
              </el-form-item>

              <el-form-item v-if="!isLogin" label="确认密码" prop="confirmPassword">
                <el-input v-model="form.confirmPassword" type="password" placeholder="请再次输入" :prefix-icon="Lock"
                  show-password></el-input>
              </el-form-item>

              <el-form-item v-if="!isLogin" label="验证码" prop="code">
                <div class="code-row">
                  <el-input v-model="form.code" placeholder="验证码" :prefix-icon="Key"></el-input>
                  <el-button @click="handleSendCode" :disabled="sending" class="code-btn">
                    {{ sending ? `${count}s` : '发送' }}
                  </el-button>
                </div>
              </el-form-item>

              <el-form-item label="安全验证" prop="captchaVerification">
                <div class="captcha-row">
                  <el-button type="primary" plain @click="showCaptcha = true" class="captcha-btn" size="small">
                    点击验证
                  </el-button>
                  <span v-if="form.captchaVerification" class="verified-tag">
                    <el-icon>
                      <SuccessFilled />
                    </el-icon>
                  </span>
                </div>
              </el-form-item>

              <div class="form-actions">
                <el-button type="primary" @click="handleSubmit" :loading="submitting" class="submit-btn">
                  {{ isLogin ? '立即登录' : '立即注册' }}
                </el-button>
              </div>

              <div class="switch-mode">
                <div class="mode-left">
                  <el-link type="primary" @click="toggleMode" :underline="false">
                    {{ isLogin ? '立即注册' : '返回登录' }}
                  </el-link>
                </div>
                <el-link v-if="isLogin" type="info" @click="router.push('/forgot-password')" :underline="false"
                  class="forgot-link">
                  忘记密码
                </el-link>
              </div>
            </el-form>
          </div>
        </div>
      </div>
    </transition>

    <!-- Captcha 弹窗 -->
    <el-dialog v-model="showCaptcha" title="安全验证" width="380px" center destroy-on-close>
      <div class="captcha-container-real">
        <div v-if="captchaLoading" class="captcha-loading">
          <el-icon class="is-loading">
            <Loading />
          </el-icon> 加载中...
        </div>
        <div v-else class="captcha-content">
          <div class="captcha-image-box">
            <img :src="'data:image/png;base64,' + captchaData.originalImageBase64" class="bg-img" />
            <img :src="'data:image/png;base64,' + captchaData.jigsawImageBase64" class="slider-img"
              :style="{ left: sliderLeft + 'px' }" />
          </div>
          <div class="slider-track" ref="trackRef">
            <div class="slider-bar" :style="{ width: sliderLeft + 'px' }"></div>
            <div class="slider-button" :style="{ left: sliderLeft + 'px' }" @mousedown="startDrag"
              @touchstart="startDrag">
              <el-icon>
                <ArrowRightBold />
              </el-icon>
            </div>
            <span class="slider-text" v-if="!isDragging && sliderLeft === 0">向右滑动完成验证</span>
          </div>
        </div>
        <div class="captcha-footer">
          <el-button link @click="fetchCaptcha">刷新验证码</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script>
export default {
  name: 'UserAuth'
};
</script>

<script setup>
/* eslint-disable */
import { ref, reactive, watch, computed, onMounted, onUnmounted, nextTick } from 'vue';
import { ElMessage } from 'element-plus';
import { Message, Lock, Key, SuccessFilled, Loading, ArrowRightBold } from '@element-plus/icons-vue';
import { login, register, sendCode, getCaptcha, checkCaptcha } from '@/api/auth';
import { useRouter } from 'vue-router';

const router = useRouter();
const isLogin = ref(true);
const showCaptcha = ref(false);
const submitting = ref(false);
const formRef = ref(null);
let popstateHandler = null;

// ============================================================
// 背景：D3地球 + 粒子效果
// ============================================================
const earthContainer = ref(null)
const particlesCanvas = ref(null)

// d3 v3 使用全局变量方式加载
let d3 = null
let topojson = null

// 动态加载 d3 v3 和 topojson
const loadD3 = async () => {
  return new Promise((resolve) => {
    if (window.d3) {
      d3 = window.d3
      topojson = window.topojson
      resolve()
      return
    }

    // 加载 d3 v3
    const d3Script = document.createElement('script')
    d3Script.src = 'https://d3js.org/d3.v3.min.js'
    d3Script.onload = () => {
      d3 = window.d3
      // 加载 topojson
      const topoScript = document.createElement('script')
      topoScript.src = 'https://d3js.org/topojson.v1.min.js'
      topoScript.onload = () => {
        topojson = window.topojson
        resolve()
      }
      document.head.appendChild(topoScript)
    }
    document.head.appendChild(d3Script)
  })
}

// 地球相关
let projection, path, svg, graticule
let mouseX = 0, mouseY = 0
let targetRotation = [0, 0]
let currentRotation = [0, 0]
let autoRotate = false
let isEarthReady = false

// 北京坐标 [经度, 纬度]
const beijingCoord = [116.4, 39.9]
let beijingMarker = null
let beijingLabel = null

// 粒子效果
let particleAnimationId = null

// 鼠标事件处理 - 中国朝向鼠标
const handleMouseMove = (e) => {
  mouseX = e.clientX
  mouseY = e.clientY

  if (isEarthReady && earthContainer.value) {
    const rect = earthContainer.value.getBoundingClientRect()
    const dx = mouseX - (rect.left + rect.width / 2)
    const dy = mouseY - (rect.top + rect.height / 2)

    // 鼠标角度（从中心到鼠标的方位角）
    const mouseAngle = Math.atan2(dx, -dy) * 180 / Math.PI

    // 计算目标旋转角度，让中国指向鼠标方向
    const targetLon = mouseAngle - beijingCoord[0]
    const targetLat = -beijingCoord[1] + (dy / rect.height) * 60

    targetRotation = [targetLon, targetLat]
  }
}

const handleMouseLeave = () => {
  // 鼠标离开时不做特殊处理
}

// 初始化粒子效果
const initParticles = () => {
  const canvas = particlesCanvas.value
  if (!canvas) return

  // 立即设置canvas尺寸
  canvas.width = window.innerWidth
  canvas.height = window.innerHeight

  const gl = canvas.getContext('webgl', { alpha: true, depth: false })
  if (!gl) {
    console.warn('WebGL not supported, using fallback')
    return
  }

  // 顶点着色器
  const vertexShaderSource = `
    attribute vec3 position;
    attribute vec4 random;
    attribute vec3 color;
    
    uniform mat4 modelMatrix;
    uniform mat4 viewMatrix;
    uniform mat4 projectionMatrix;
    uniform float uTime;
    uniform float uSpread;
    uniform float uBaseSize;
    uniform float uSizeRandomness;
    
    varying vec4 vRandom;
    varying vec3 vColor;
    
    void main() {
      vRandom = random;
      vColor = color;
      
      vec3 pos = position * uSpread;
      pos.z *= 10.0;
      
      vec4 mPos = modelMatrix * vec4(pos, 1.0);
      float t = uTime;
      mPos.x += sin(t * random.z + 6.28 * random.w) * mix(0.1, 1.5, random.x);
      mPos.y += sin(t * random.y + 6.28 * random.x) * mix(0.1, 1.5, random.w);
      mPos.z += sin(t * random.w + 6.28 * random.y) * mix(0.1, 1.5, random.z);
      
      vec4 mvPos = viewMatrix * mPos;

      if (uSizeRandomness == 0.0) {
        gl_PointSize = uBaseSize;
      } else {
        gl_PointSize = (uBaseSize * (1.0 + uSizeRandomness * (random.x - 0.5))) / length(mvPos.xyz);
      }

      gl_Position = projectionMatrix * mvPos;
    }
  `

  // 片段着色器
  const fragmentShaderSource = `
    precision highp float;
    
    uniform float uTime;
    varying vec4 vRandom;
    varying vec3 vColor;
    
    void main() {
      vec2 uv = gl_PointCoord.xy;
      float d = length(uv - vec2(0.5));
      
      if(d > 0.5) {
        discard;
      }
      gl_FragColor = vec4(vColor + 0.2 * sin(uv.yxx + uTime + vRandom.y * 6.28), 1.0);
    }
  `

  // 编译着色器
  function createShader(type, source) {
    const shader = gl.createShader(type)
    gl.shaderSource(shader, source)
    gl.compileShader(shader)
    if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
      console.error('Shader compile error:', gl.getShaderInfoLog(shader))
      gl.deleteShader(shader)
      return null
    }
    return shader
  }

  function createProgram(vertexShader, fragmentShader) {
    const program = gl.createProgram()
    gl.attachShader(program, vertexShader)
    gl.attachShader(program, fragmentShader)
    gl.linkProgram(program)
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
      console.error('Program link error:', gl.getProgramInfoLog(program))
      return null
    }
    return program
  }

  // 初始化着色器程序
  const vertexShader = createShader(gl.VERTEX_SHADER, vertexShaderSource)
  const fragmentShader = createShader(gl.FRAGMENT_SHADER, fragmentShaderSource)

  if (!vertexShader || !fragmentShader) return

  const program = createProgram(vertexShader, fragmentShader)
  if (!program) return

  gl.useProgram(program)

  // 粒子参数
  const particleCount = 200
  const particleSpread = 10
  const particleBaseSize = 100
  const speed = 0.1

  // 创建粒子数据
  const positions = new Float32Array(particleCount * 3)
  const randoms = new Float32Array(particleCount * 4)
  const colors = new Float32Array(particleCount * 3)
  const palette = [0.0, 1.0, 1.0] // 青色

  for (let i = 0; i < particleCount; i++) {
    let x, y, z, len
    do {
      x = Math.random() * 2 - 1
      y = Math.random() * 2 - 1
      z = Math.random() * 2 - 1
      len = x * x + y * y + z * z
    } while (len > 1 || len === 0)
    const r = Math.cbrt(Math.random())
    positions.set([x * r, y * r, z * r], i * 3)
    randoms.set([Math.random(), Math.random(), Math.random(), Math.random()], i * 4)
    colors.set(palette, i * 3)
  }

  // 创建缓冲区
  function createBuffer(data) {
    const buffer = gl.createBuffer()
    gl.bindBuffer(gl.ARRAY_BUFFER, buffer)
    gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW)
    return buffer
  }

  const positionBuffer = createBuffer(positions)
  const randomBuffer = createBuffer(randoms)
  const colorBuffer = createBuffer(colors)

  // 设置属性
  const positionLoc = gl.getAttribLocation(program, 'position')
  const randomLoc = gl.getAttribLocation(program, 'random')
  const colorLoc = gl.getAttribLocation(program, 'color')

  gl.bindBuffer(gl.ARRAY_BUFFER, positionBuffer)
  gl.enableVertexAttribArray(positionLoc)
  gl.vertexAttribPointer(positionLoc, 3, gl.FLOAT, false, 0, 0)

  gl.bindBuffer(gl.ARRAY_BUFFER, randomBuffer)
  gl.enableVertexAttribArray(randomLoc)
  gl.vertexAttribPointer(randomLoc, 4, gl.FLOAT, false, 0, 0)

  gl.bindBuffer(gl.ARRAY_BUFFER, colorBuffer)
  gl.enableVertexAttribArray(colorLoc)
  gl.vertexAttribPointer(colorLoc, 3, gl.FLOAT, false, 0, 0)

  // 设置uniform
  const uTimeLoc = gl.getUniformLocation(program, 'uTime')
  const uSpreadLoc = gl.getUniformLocation(program, 'uSpread')
  const uBaseSizeLoc = gl.getUniformLocation(program, 'uBaseSize')
  const uSizeRandomnessLoc = gl.getUniformLocation(program, 'uSizeRandomness')
  const modelMatrixLoc = gl.getUniformLocation(program, 'modelMatrix')
  const viewMatrixLoc = gl.getUniformLocation(program, 'viewMatrix')
  const projectionMatrixLoc = gl.getUniformLocation(program, 'projectionMatrix')

  gl.uniform1f(uSpreadLoc, particleSpread)
  gl.uniform1f(uBaseSizeLoc, particleBaseSize)
  gl.uniform1f(uSizeRandomnessLoc, 1.0)

  // 矩阵设置
  const fov = 15 * Math.PI / 180
  const aspect = canvas.width / canvas.height
  const near = 0.1
  const far = 100
  const cameraDistance = 20

  // 简单的矩阵实现
  function perspectiveMatrix(fov, aspect, near, far) {
    const f = 1.0 / Math.tan(fov / 2)
    const nf = 1 / (near - far)
    return new Float32Array([
      f / aspect, 0, 0, 0,
      0, f, 0, 0,
      0, 0, (far + near) * nf, -1,
      0, 0, (2 * far * near) * nf, 0
    ])
  }

  function translationMatrix(x, y, z) {
    return new Float32Array([
      1, 0, 0, 0,
      0, 1, 0, 0,
      0, 0, 1, 0,
      x, y, z, 1
    ])
  }

  function identityMatrix() {
    return new Float32Array([
      1, 0, 0, 0,
      0, 1, 0, 0,
      0, 0, 1, 0,
      0, 0, 0, 1
    ])
  }

  const projectionMatrix = perspectiveMatrix(fov, aspect, near, far)
  const viewMatrix = translationMatrix(0, 0, -cameraDistance)
  const modelMatrix = identityMatrix()

  gl.uniformMatrix4fv(projectionMatrixLoc, false, projectionMatrix)
  gl.uniformMatrix4fv(viewMatrixLoc, false, viewMatrix)
  gl.uniformMatrix4fv(modelMatrixLoc, false, modelMatrix)

  // 窗口大小调整
  function resize() {
    canvas.width = window.innerWidth
    canvas.height = window.innerHeight
    gl.viewport(0, 0, canvas.width, canvas.height)

    const newAspect = canvas.width / canvas.height
    const newProjection = perspectiveMatrix(fov, newAspect, near, far)
    gl.uniformMatrix4fv(projectionMatrixLoc, false, newProjection)
  }

  window.addEventListener('resize', resize)
  resize()

  // 启用混合
  gl.enable(gl.BLEND)
  gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA)

  // 动画循环
  let elapsed = 0
  let lastTime = performance.now()

  function animate(time) {
    particleAnimationId = requestAnimationFrame(animate)

    const delta = time - lastTime
    lastTime = time
    elapsed += delta * speed

    gl.uniform1f(uTimeLoc, elapsed * 0.001)

    // 旋转效果
    const rotX = Math.sin(elapsed * 0.0002) * 0.1
    const rotY = Math.cos(elapsed * 0.0005) * 0.15

    // 简单的旋转矩阵（绕X和Y轴）
    const cosX = Math.cos(rotX), sinX = Math.sin(rotX)
    const cosY = Math.cos(rotY), sinY = Math.sin(rotY)

    const rotMatrix = new Float32Array([
      cosY, sinX * sinY, cosX * sinY, 0,
      0, cosX, -sinX, 0,
      -sinY, sinX * cosY, cosX * cosY, 0,
      0, 0, 0, 1
    ])

    gl.uniformMatrix4fv(modelMatrixLoc, false, rotMatrix)

    gl.clear(gl.COLOR_BUFFER_BIT)
    gl.drawArrays(gl.POINTS, 0, particleCount)
  }

  particleAnimationId = requestAnimationFrame(animate)
}

// 初始化地球
const initEarth = () => {
  const container = earthContainer.value
  if (!container) return

  const width = window.innerWidth
  const height = window.innerHeight
  const radius = Math.min(width, height) * 0.35

  // 创建投影
  projection = d3.geo.orthographic()
    .scale(radius)
    .translate([width / 2, height / 2])
    .clipAngle(90)
    .precision(0.1)

  path = d3.geo.path()
    .projection(projection)

  // 创建SVG
  svg = d3.select(container).append("svg")
    .attr("width", width)
    .attr("height", height)
    .attr("class", "earth-svg")

  // 创建经纬网
  graticule = d3.geo.graticule()
    .step([15, 15])

  // 绘制背景球体
  svg.append("circle")
    .attr("cx", width / 2)
    .attr("cy", height / 2)
    .attr("r", radius)
    .attr("class", "sphere")
    .style("fill", "rgba(5, 15, 25, 0.8)")
    .style("stroke", "rgba(0, 255, 255, 0.2)")
    .style("stroke-width", "1px")

  // 绘制经纬网
  svg.append("path")
    .datum(graticule)
    .attr("class", "graticule")
    .attr("d", path)

  // 绘制球体轮廓
  svg.append("path")
    .datum({ type: "Sphere" })
    .attr("class", "graticule-outline")
    .attr("d", path)

  // 创建五角星标记组
  const markerGroup = svg.append("g").attr("class", "beijing-marker-group")

  // 绘制五角星
  beijingMarker = markerGroup.append("path")
    .attr("class", "beijing-star")
    .style("fill", "#FFD700")
    .style("stroke", "#FF6B00")
    .style("stroke-width", "1px")
    .style("filter", "drop-shadow(0 0 8px rgba(255, 215, 0, 0.8))")

  // 北京标签
  beijingLabel = markerGroup.append("text")
    .attr("class", "beijing-label")
    .style("fill", "#FFD700")
    .style("font-size", "12px")
    .style("font-weight", "bold")
    .style("font-family", "Inter, sans-serif")
    .style("text-shadow", "0 0 10px rgba(255, 215, 0, 0.8)")
    .text("北京")

  // 加载世界地图数据
  d3.json("https://cdn.jsdelivr.net/npm/world-atlas@2/countries-110m.json", function (error, world) {
    if (error) {
      console.error("加载地图数据失败:", error)
      drawFallbackEarth()
      return
    }

    const countries = topojson.feature(world, world.objects.countries)
    const boundaries = topojson.mesh(world, world.objects.countries, function (a, b) { return a !== b })

    // 绘制国家
    svg.selectAll(".country")
      .data(countries.features)
      .enter().append("path")
      .attr("class", "country")
      .attr("d", path)

    // 绘制边界
    svg.append("path")
      .datum(boundaries)
      .attr("class", "boundary")
      .attr("d", path)

    isEarthReady = true

    // 初始化时让中国面向屏幕中心
    const chinaCenter = [105, 35]
    const initialRotation = [-chinaCenter[0], -chinaCenter[1]]
    projection.rotate(initialRotation)
    currentRotation = initialRotation.slice()
    targetRotation = initialRotation.slice()

    // 触发入场动画
    setTimeout(function () {
      svg.classed("earth-entrance", true)
    }, 100)

    // 开始动画
    animateEarth()
  })
}

const drawFallbackEarth = () => {
  console.log("使用备用地球样式")
  isEarthReady = true
  animateEarth()
}

const animateEarth = () => {
  function frame() {
    if (autoRotate) {
      targetRotation[0] += 0.3
    }

    // 平滑插值
    currentRotation[0] += (targetRotation[0] - currentRotation[0]) * 0.05
    currentRotation[1] += (targetRotation[1] - currentRotation[1]) * 0.05

    // 限制垂直旋转角度
    currentRotation[1] = Math.max(-60, Math.min(60, currentRotation[1]))

    projection.rotate([currentRotation[0], currentRotation[1]])
    updateEarth()

    requestAnimationFrame(frame)
  }

  frame()
}

// 生成五角星路径
const starPath = (cx, cy, outerR, innerR) => {
  const points = []
  for (let i = 0; i < 5; i++) {
    const outerAngle = (i * 72 - 90) * Math.PI / 180
    points.push([
      cx + outerR * Math.cos(outerAngle),
      cy + outerR * Math.sin(outerAngle)
    ])
    const innerAngle = ((i * 72 + 36) - 90) * Math.PI / 180
    points.push([
      cx + innerR * Math.cos(innerAngle),
      cy + innerR * Math.sin(innerAngle)
    ])
  }
  return "M" + points.map(p => p.join(",")).join("L") + "Z"
}

const updateEarth = () => {
  if (!isEarthReady) return

  svg.selectAll("path").attr("d", path)

  // 更新北京五角星位置
  if (beijingMarker && beijingLabel) {
    const beijingPoint = projection(beijingCoord)

    if (beijingPoint) {
      const d = d3.geo.distance(
        beijingCoord,
        projection.invert([svg.attr("width") / 2, svg.attr("height") / 2])
      )

      if (d < Math.PI / 2) {
        const starSize = 10
        beijingMarker
          .attr("d", starPath(beijingPoint[0], beijingPoint[1], starSize, starSize * 0.4))
          .style("display", "block")

        beijingLabel
          .attr("x", beijingPoint[0])
          .attr("y", beijingPoint[1] - starSize - 5)
          .attr("text-anchor", "middle")
          .style("display", "block")
      } else {
        beijingMarker.style("display", "none")
        beijingLabel.style("display", "none")
      }
    } else {
      beijingMarker.style("display", "none")
      beijingLabel.style("display", "none")
    }
  }
}

// ============================================================
// 表单逻辑
// ============================================================
const sending = ref(false);
const count = ref(60);

const form = ref({
  email: '',
  password: '',
  confirmPassword: '',
  code: '',
  captchaVerification: ''
});

// 监听验证码状态，方便调试
watch(() => form.value.captchaVerification, (newVal) => {
  console.log('[Debug] captchaVerification changed:', newVal ? 'Value set' : 'Cleared');
});

// Captcha 逻辑
const captchaLoading = ref(false);
const captchaData = reactive({
  originalImageBase64: '',
  jigsawImageBase64: '',
  token: '',
  secretKey: '',
  y: 5.0
});
const sliderLeft = ref(0);
const isDragging = ref(false);
const startX = ref(0);
const trackRef = ref(null);

const fetchCaptcha = async () => {
  captchaLoading.value = true;
  try {
    const res = await getCaptcha({ captchaType: 'blockPuzzle' });
    if (res.repCode === '0000') {
      Object.assign(captchaData, res.repData);
      sliderLeft.value = 0;
    } else {
      ElMessage.error('获取验证码失败 ' + res.repMsg);
    }
  } catch (err) {
    console.error(err);
    ElMessage.error('网络错误，获取验证码失败');
  } finally {
    captchaLoading.value = false;
  }
};

const enableCaptchaBackGuard = () => {
  if (popstateHandler) return;
  history.pushState({ captcha: true }, '', location.href);
  popstateHandler = () => {
    if (showCaptcha.value) {
      history.pushState({ captcha: true }, '', location.href);
    }
  };
  window.addEventListener('popstate', popstateHandler);
};

const disableCaptchaBackGuard = () => {
  if (!popstateHandler) return;
  window.removeEventListener('popstate', popstateHandler);
  popstateHandler = null;
};

watch(showCaptcha, (val) => {
  if (val) {
    fetchCaptcha();
    enableCaptchaBackGuard();
  } else {
    disableCaptchaBackGuard();
  }
});

const handleMove = (e) => {
  if (!isDragging.value) return;
  if (e.cancelable) e.preventDefault();
  const clientX = e.type.startsWith('touch') ? e.touches[0].clientX : e.clientX;
  let diff = clientX - startX.value;
  if (diff < 0) diff = 0;
  if (diff > 260) diff = 260;
  sliderLeft.value = diff;
};

const handleEnd = async () => {
  if (!isDragging.value) return;
  isDragging.value = false;

  window.removeEventListener('mousemove', handleMove);
  window.removeEventListener('mouseup', handleEnd);
  window.removeEventListener('touchmove', handleMove);
  window.removeEventListener('touchend', handleEnd);

  try {
    // 优先使用后端返回y 坐标，如果没有则默认5.0
    const yPos = captchaData.y !== undefined ? captchaData.y : 5.0;
    const pointObj = { x: Math.round(sliderLeft.value), y: yPos };
    // 注意：AJ-Captcha 的二次验证非常挑pointJson 的格式，确保 x 是取整后的数
    const pointJson = JSON.stringify(pointObj);

    const res = await checkCaptcha({
      captchaType: 'blockPuzzle',
      pointJson: pointJson,
      token: captchaData.token
    });

    if (res.repCode === '0000') {
      console.log('[Debug] Captcha Success, full response:', res);

      let token = '';
      if (res.repData) {
        if (typeof res.repData === 'string') {
          token = res.repData;
        } else if (res.repData.captchaVerification) {
          token = res.repData.captchaVerification;
        }
      }

      // 如果后端没给票据，或者给的票据不包含 ---（且我们知道是关于 AES 的情况）
      // 尝试手动拼接。注意：AJ-Captcha 的二次验证非常挑pointJson 的格式
      if (!token || (token && !token.includes('---'))) {
        const fallbackToken = `${captchaData.token}---${pointJson}`;
        console.log('[Debug] Hand-crafted token:', fallbackToken);
        // 如果后端返回的 token 不包含---，说明它可能只是原始 token，我们需要拼接坐标
        if (!token) token = fallbackToken;
        else if (!token.includes('---')) token = `${token}---${pointJson}`;
      }

      form.value.captchaVerification = token;
      showCaptcha.value = false;
      ElMessage.success('安全验证成功');
      if (formRef.value) {
        formRef.value.validateField('captchaVerification');
      }
    } else {
      ElMessage.error('验证失败: ' + res.repMsg);
      fetchCaptcha();
    }
  } catch (err) {
    console.error('验证码校验异常', err);
    ElMessage.error('验证过程出错，请重试');
    fetchCaptcha();
  }
};

const startDrag = (e) => {
  isDragging.value = true;
  if (e.cancelable) e.preventDefault();
  if (e.stopPropagation) e.stopPropagation();
  startX.value = e.type === 'mousedown' ? e.clientX : e.touches[0].clientX;

  window.addEventListener('mousemove', handleMove);
  window.addEventListener('mouseup', handleEnd);
  window.addEventListener('touchmove', handleMove, { passive: false });
  window.addEventListener('touchend', handleEnd);
};

const rules = computed(() => {
  const validateConfirmPassword = (rule, value, callback) => {
    if (value === '') {
      callback(new Error('请再次输入密码'));
    } else if (value !== form.value.password) {
      callback(new Error('两次输入密码不一致'));
    } else {
      callback();
    }
  };

  const baseRules = {
    email: [
      {
        required: true, message: '请输入邮箱', trigger: 'blur'
      },
      { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
    ],
    password: [
      {
        required: true, message: '请输入密码', trigger: 'blur'
      },
      { min: 6, message: '密码长度至少6位', trigger: 'blur' }
    ]
  };

  if (!isLogin.value) {
    return {
      ...baseRules,
      confirmPassword: [
        { validator: validateConfirmPassword, trigger: 'blur' }
      ],
      code: [{ required: true, message: '请输入邮箱验证码', trigger: 'blur' }],
      captchaVerification: []
    };
  }

  return {
    ...baseRules,
    captchaVerification: []
  };
});

const toggleMode = () => {
  isLogin.value = !isLogin.value;
  // 重置表单数据 (但不重置邮箱，方便用户切换)
  form.value.password = '';
  form.value.confirmPassword = '';
  form.value.code = '';
  form.value.captchaVerification = '';
  showCaptcha.value = false;
  // 清除校验残余
  if (formRef.value) {
    formRef.value.clearValidate();
  }
};

const handleSendCode = async () => {
  if (!form.value.email) return ElMessage.warning('请先输入邮箱');

  // 校验邮箱格式
  const emailReg = /^[a-zA-Z0-9_-]+@[a-zA-Z0-9_-]+(\.[a-zA-Z0-9_-]+)+$/;
  if (!emailReg.test(form.value.email)) return ElMessage.warning('邮箱格式不正确');

  try {
    sending.value = true;
    const res = await sendCode(form.value.email, isLogin.value ? 'LOGIN' : 'REGISTER');

    if (res.code === 200) {
      ElMessage.success('验证码已发送至您的邮箱');
      const timer = setInterval(() => {
        count.value--;
        if (count.value <= 0) {
          clearInterval(timer);
          sending.value = false;
          count.value = 60;
        }
      }, 1000);
    } else {
      ElMessage.error(res.message || '发送失败');
      sending.value = false;
    }
  } catch (err) {
    sending.value = false;
    const msg = err.response?.data?.message || err.message || '发送失败';
    ElMessage.error('发送验证码错误: ' + msg);
  }
};

const handleSubmit = async () => {
  if (!formRef.value) return;

  console.log('[Debug] handleSubmit start. Mode:', isLogin.value ? 'Login' : 'Register');
  console.log('[Debug] Current form verification token:', form.value.captchaVerification);

  try {
    // 1. 基础字段校验 (Email, Password, Code)
    await formRef.value.validate();
    console.log('[Debug] Base form validation passed');

    // 2. 人机验证手动校验 (兜底)
    if (!form.value.captchaVerification) {
      console.warn('[Debug] Submission blocked: captchaVerification is empty, showing captcha dialog');
      showCaptcha.value = true;
      return;
    }

    // 3. 校验通过，进入提交状态
    submitting.value = true;
    console.log('[Form Data]', isLogin.value ? '登录' : '注册', JSON.parse(JSON.stringify(form.value)));

    const res = isLogin.value ? await login(form.value) : await register(form.value);

    // 3. 处理返回结果
    // 这里res 已经request.js 处理后的 res.data 或完整的 res
    if (res.code === 200 || (!res.code && res.data)) {
      const token = res.data?.token || res.data;
      localStorage.setItem('token', token);
      ElMessage.success(isLogin.value ? '欢迎回来' : '注册成功，欢迎加入');

      // 登录成功后加载用户主题
      try {
        const email = form.value.email;
        const savedTheme = localStorage.getItem('userTheme_' + email);
        if (savedTheme) {
          document.body.style.background = savedTheme;
        }
      } catch { /* ignore */ }

      router.push('/home');
    } else {
      // 如果后端返回"人机验证未通过"，则不报错，直接弹出滑块
      if (res.message && res.message.includes('人机验证未通过')) {
        form.value.captchaVerification = '';
        showCaptcha.value = true;
      } else {
        ElMessage.error(res.message || (isLogin.value ? '登录失败' : '注册失败'));
      }
    }
  } catch (err) {
    // 校验失败或请求失败都会进入这里
    submitting.value = false;

    // 提取错误信息
    let errorMsg = '';
    if (err && err.response && err.response.data) {
      errorMsg = err.response.data.message || err.response.data.error || '';
    } else if (err && err.message) {
      errorMsg = err.message;
    }

    // 如果错误包含"人机验证未通过"，自动弹出滑块
    if (errorMsg && errorMsg.includes('人机验证未通过')) {
      form.value.captchaVerification = '';
      showCaptcha.value = true;
    } else if (err && typeof err === 'object' && !err.message && !err.response) {
      // 表单校验未通过
      console.warn('表单校验未通过:', err);
    } else {
      // 其他真正的错误
      ElMessage.error((isLogin.value ? '登录' : '注册') + '失败: ' + (errorMsg || '未知错误'));
    }
  } finally {
    submitting.value = false;
  }
};

// 生命周期
onMounted(async () => {
  await nextTick()
  initParticles()
  // 先加载 d3，再初始化地球
  await loadD3()
  initEarth()
})

onUnmounted(() => {
  if (particleAnimationId) {
    cancelAnimationFrame(particleAnimationId)
  }
  disableCaptchaBackGuard();
})
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@300;400;500;600;700&family=Inter:wght@300;400;500;600;700;800;900&display=swap');

.auth-container {
  position: relative;
  width: 100%;
  height: 100vh;
  overflow: hidden;
  display: flex;
  justify-content: center;
  align-items: center;
  background: #000;
}

/* 粒子背景层 */
.particles-canvas {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  z-index: 1;
  pointer-events: none;
}

/* 地球背景层 */
.earth-background {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
  overflow: hidden;
}

.earth-container {
  width: 100%;
  height: 100%;
  position: absolute;
  top: 0;
  left: 0;
}

/* 地球样式 */
:deep(.earth-svg) {
  opacity: 0;
  transform: scale(0.3);
  transition: opacity 2s ease-out, transform 2s cubic-bezier(0.25, 0.46, 0.45, 0.94);
}

:deep(.earth-svg.earth-entrance) {
  opacity: 1;
  transform: scale(1);
}

:deep(.graticule) {
  fill: none;
  stroke: rgba(0, 255, 255, 0.15);
  stroke-width: 0.5px;
}

:deep(.graticule-outline) {
  fill: none;
  stroke: rgba(0, 255, 255, 0.3);
  stroke-width: 1px;
}

:deep(.country) {
  fill: rgba(30, 80, 100, 0.5);
  stroke: rgba(0, 255, 255, 0.3);
  stroke-width: 0.3px;
}

:deep(.boundary) {
  fill: none;
  stroke: rgba(0, 255, 255, 0.2);
  stroke-width: 0.5px;
}

/* 光晕效果 */
.earth-glow {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: 500px;
  height: 500px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(0, 255, 255, 0.1) 0%, rgba(0, 150, 255, 0.05) 40%, transparent 70%);
  pointer-events: none;
  z-index: 1;
}

/* 扫描线效果 */
.scanline-overlay {
  position: fixed;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: repeating-linear-gradient(0deg, transparent, transparent 2px, rgba(0, 0, 0, 0.03) 2px, rgba(0, 0, 0, 0.03) 4px);
  pointer-events: none;
  z-index: 100;
}

/* 玻璃拟态卡片 */
.auth-box {
  position: relative;
  z-index: 20;
  width: 520px;
  perspective: 1000px;
}

.glass-card {
  background: rgba(10, 18, 35, 0.7);
  border: 1px solid rgba(0, 255, 255, 0.2);
  border-radius: 24px;
  overflow: hidden;
  box-shadow: 0 30px 60px rgba(0, 0, 0, 0.6);
  backdrop-filter: blur(10px);
}

.card-content {
  padding: 40px 50px;
  display: flex;
  flex-direction: column;
}

.auth-header {
  margin-bottom: 35px;
  text-align: center;
}

.header-main {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20px;
  margin-bottom: 10px;
}

.side-logo {
  width: 60px;
  height: 60px;
  object-fit: contain;
  filter: drop-shadow(0 0 15px rgba(255, 255, 255, 0.3));
}

.title {
  color: #fff;
  font-size: 28px;
  margin: 0;
  font-weight: 600;
}

.subtitle {
  color: rgba(255, 255, 255, 0.5);
  font-size: 14px;
}

/* Real Captcha 样式 */
.captcha-container-real {
  padding: 10px;
}

.captcha-loading {
  height: 200px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #909399;
}

.captcha-image-box {
  position: relative;
  width: 310px;
  height: 155px;
  margin: 0 auto 20px;
  background: #f5f7fa;
  border-radius: 4px;
  overflow: hidden;
}

.bg-img {
  width: 100%;
  height: 100%;
  display: block;
}

.slider-img {
  position: absolute;
  top: 0;
  height: 100%;
  z-index: 2;
}

.slider-track {
  position: relative;
  width: 310px;
  height: 40px;
  margin: 0 auto;
  background: #f5f7fa;
  border: 1px solid #e4e7ed;
  border-radius: 20px;
  overflow: hidden;
}

.slider-bar {
  position: absolute;
  height: 100%;
  background: rgba(0, 255, 255, 0.3);
}

.slider-button {
  position: absolute;
  top: 0;
  width: 40px;
  height: 40px;
  background: #fff;
  border: 1px solid #e4e7ed;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: grab;
  z-index: 3;
  box-shadow: 0 0 10px rgba(0, 0, 0, 0.1);
  transition: transform 0.2s;
}

.slider-button:active {
  cursor: grabbing;
  transform: scale(1.1);
}

.slider-text {
  position: absolute;
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  color: #909399;
  pointer-events: none;
}

.captcha-footer {
  text-align: right;
  margin-top: 10px;
}

/* 表单样式优化 */
:deep(.el-form-item__label) {
  color: rgba(255, 255, 255, 0.8) !important;
  font-weight: 500;
}

:deep(.el-input__wrapper) {
  background-color: rgba(255, 255, 255, 0.05) !important;
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.2) inset !important;
  border: none !important;
}

:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px rgba(0, 255, 255, 0.8) inset !important;
}

:deep(.el-input__inner) {
  color: #fff !important;
  height: 45px;
  background: transparent !important;
}

.code-row {
  display: flex;
  gap: 12px;
}

.code-btn {
  background: rgba(0, 255, 255, 0.1) !important;
  border-color: rgba(0, 255, 255, 0.4) !important;
  color: rgba(0, 255, 255, 0.8) !important;
  height: 45px;
  width: 120px;
}

.captcha-row {
  display: flex;
  align-items: center;
  gap: 15px;
  width: 100%;
}

.captcha-btn {
  flex: 1;
  height: 45px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.1) !important;
  border: 1px solid rgba(255, 255, 255, 0.2) !important;
  color: #fff !important;
  font-size: 14px;
}

.verified-tag {
  display: block;
  margin-top: 8px;
  color: #67c23a;
  font-size: 13px;
  display: flex;
  align-items: center;
  gap: 5px;
}

.form-actions {
  margin-top: 25px;
}

.submit-btn {
  width: 100%;
  height: 50px;
  font-size: 16px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(0, 255, 255, 0.8) 0%, rgba(0, 150, 255, 0.8) 100%);
  border: none;
  margin-top: 10px;
}

.submit-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 5px 15px rgba(0, 255, 255, 0.4);
}

.switch-mode {
  margin-top: 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.7);
}

.mode-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.forgot-link {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.5) !important;
}

.forgot-link:hover {
  color: rgba(0, 255, 255, 0.8) !important;
}

/* 转场动画：已禁用避免闪烁 */
.rotate-fade-enter-active,
.rotate-fade-leave-active {
  transition: none;
}

.rotate-fade-enter-from,
.rotate-fade-leave-to {
  opacity: 1;
  transform: none;
}
</style>
