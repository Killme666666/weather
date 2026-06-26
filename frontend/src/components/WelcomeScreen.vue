<template>
    <div class="welcome-container">
        <!-- 粒子背景层 -->
        <canvas ref="particlesCanvas" class="particles-canvas"></canvas>

        <!-- 地球背景层 -->
        <div class="earth-background" @mousemove="handleMouseMove" @mouseleave="handleMouseLeave">
            <div ref="earthContainer" class="earth-container"></div>
            <div class="earth-glow"></div>
        </div>

        <!-- 扫描线效果 -->
        <div class="scanline-overlay"></div>

        <!-- 欢迎界面 -->
        <div class="welcome-screen" :class="{ hidden: !showWelcome }" @click="handleWelcomeClick">
            <div class="welcome-content">
                <div class="title-wrapper">
                    <div class="title-letters">
                        <span v-for="(char, index) in titleChars" :key="index" class="letter-animate"
                            :style="{ animationDelay: (index * 0.06) + 's' }">
                            {{ char }}
                        </span>
                    </div>
                </div>
                <div class="welcome-subtitle">
                    <span v-for="(char, index) in subtitleChars" :key="index" class="letter-animate subtitle-letter"
                        :style="{ animationDelay: (0.5 + index * 0.03) + 's' }">
                        {{ char === ' ' ? '\u00A0' : char }}
                    </span>
                </div>
                <button class="welcome-btn" @click.stop="goToLogin">
                    开始
                </button>
                <p class="welcome-hint">点击任意位置进入纯净界面</p>
            </div>
        </div>
    </div>
</template>

<script setup>
/* eslint-disable no-undef */
/* eslint-disable no-unused-vars */
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'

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

const router = useRouter()

// 状态控制
const showWelcome = ref(true)
const isPureView = ref(false)

// 文字动画
const titleChars = '气象监测平台'.split('')
const subtitleChars = 'Meteorological Monitoring Platform'.split('')

// 地球相关
const earthContainer = ref(null)
const particlesCanvas = ref(null)
let projection, path, svg, graticule
let mouseX = 0, mouseY = 0
let targetRotation = [0, 0]
let currentRotation = [0, 0]
let autoRotate = true
const autoRotateSpeed = 0.3
let isEarthReady = false

// 北京坐标 [经度, 纬度]
const beijingCoord = [116.4, 39.9]
let beijingMarker = null
let beijingLabel = null

// 粒子效果
let particleAnimationId = null

// 跳转登录页
const goToLogin = () => {
    router.push('/login')
}

// 界面切换逻辑
const handleWelcomeClick = (e) => {
    if (e.target.closest('.welcome-btn')) return
    showWelcome.value = false
    setTimeout(() => {
        isPureView.value = true
        // 进入纯净界面后，停止自动旋转，开启跟随鼠标
        autoRotate = false
    }, 100)
}

// 鼠标事件处理 - 只在纯净界面跟随鼠标
const handleMouseMove = (e) => {
    // 欢迎界面显示时不跟随鼠标
    if (showWelcome.value) return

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
    // 如果是欢迎界面，保持自动旋转
    if (showWelcome.value) {
        autoRotate = true
    }
}

// 全局点击事件 - 纯净界面点击回到欢迎界面
const handleGlobalClick = (e) => {
    if (isPureView.value) {
        if (!e.target.closest('.welcome-screen')) {
            showWelcome.value = true
            isPureView.value = false
            // 回到欢迎界面，恢复自动旋转
            autoRotate = true
        }
    }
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
            targetRotation[0] += autoRotateSpeed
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

// 生命周期
onMounted(async () => {
    nextTick(async () => {
        initParticles()
        // 先加载 d3，再初始化地球
        await loadD3()
        initEarth()
        document.addEventListener('click', handleGlobalClick)
    })
})

onUnmounted(() => {
    if (particleAnimationId) {
        cancelAnimationFrame(particleAnimationId)
    }
    document.removeEventListener('click', handleGlobalClick)
})
</script>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=JetBrains+Mono:wght@300;400;500;600;700&family=Inter:wght@300;400;500;600;700;800;900&display=swap');

* {
    margin: 0;
    padding: 0;
    box-sizing: border-box;
}

html {
    font-size: 16px;
}

.welcome-container {
    position: relative;
    width: 100%;
    height: 100vh;
    overflow: hidden;
    background: #000;
    font-family: 'JetBrains Mono', monospace;
    color: rgba(234, 234, 234, 0.9);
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

/* 欢迎界面 */
.welcome-screen {
    position: fixed;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    z-index: 50;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    background: transparent;
    transition: opacity 0.8s ease, visibility 0.8s ease;
    cursor: pointer;
}

.welcome-screen.hidden {
    opacity: 0;
    visibility: hidden;
    pointer-events: none;
}

.welcome-content {
    text-align: center;
    padding: 40px;
}

.title-wrapper {
    font-family: 'Inter', sans-serif;
    font-size: clamp(2rem, 5vw, 4rem);
    font-weight: 900;
    text-transform: uppercase;
    letter-spacing: -0.03em;
    line-height: 0.95;
    color: rgba(234, 234, 234, 0.9);
    text-shadow: 0 0 40px rgba(0, 255, 255, 0.3);
    margin-bottom: 24px;
    position: relative;
    display: inline-block;
}

.welcome-subtitle {
    font-size: 0.85rem;
    text-transform: uppercase;
    letter-spacing: 0.2em;
    color: rgba(0, 255, 255, 0.8);
    margin-bottom: 48px;
    font-weight: 500;
}

.welcome-btn {
    font-family: 'JetBrains Mono', monospace;
    font-size: 0.9rem;
    font-weight: 600;
    text-transform: uppercase;
    letter-spacing: 0.15em;
    padding: 16px 48px;
    background: transparent;
    border: 2px solid rgba(0, 255, 255, 0.8);
    color: rgba(0, 255, 255, 0.8);
    cursor: pointer;
    transition: all 0.3s ease;
    position: relative;
    overflow: hidden;
    display: inline-block;
    margin-top: 20px;
}

.welcome-btn::before {
    content: '>>>';
    margin-right: 12px;
}

.welcome-btn:hover {
    background: rgba(0, 255, 255, 0.8);
    color: #000;
    box-shadow: 0 0 30px rgba(0, 255, 255, 0.5);
    transform: translateY(-2px);
}

.welcome-btn:active {
    transform: translateY(0);
}

.welcome-hint {
    font-size: 0.75rem;
    text-transform: uppercase;
    letter-spacing: 0.15em;
    color: rgba(255, 255, 255, 0.5);
    margin-top: 32px;
    animation: blink 2s ease-in-out infinite;
}

@keyframes blink {

    0%,
    100% {
        opacity: 0.5;
    }

    50% {
        opacity: 1;
    }
}

/* 地球动画 */
@keyframes earthPulse {

    0%,
    100% {
        opacity: 0.6;
    }

    50% {
        opacity: 0.8;
    }
}

.earth-background::after {
    content: '';
    position: absolute;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
    width: 300px;
    height: 300px;
    border-radius: 50%;
    border: 1px solid rgba(0, 255, 255, 0.1);
    animation: earthPulse 4s ease-in-out infinite;
    pointer-events: none;
}

.letter-animate {
    display: inline-block;
    opacity: 0;
    transform: translateY(100px);
    animation: letterPop 0.6s cubic-bezier(0.22, 1, 0.36, 1) forwards;
}

.subtitle-letter {
    transform: translateY(50px);
    animation: subtitlePop 0.5s cubic-bezier(0.22, 1, 0.36, 1) forwards;
}

@keyframes letterPop {
    0% {
        opacity: 0;
        transform: translateY(100px);
    }

    100% {
        opacity: 1;
        transform: translateY(0);
    }
}

@keyframes subtitlePop {
    0% {
        opacity: 0;
        transform: translateY(50px);
    }

    100% {
        opacity: 1;
        transform: translateY(0);
    }
}

.title-letters {
    display: flex;
    justify-content: center;
    flex-wrap: wrap;
}

.letter-space {
    width: 0.3em;
}
</style>
