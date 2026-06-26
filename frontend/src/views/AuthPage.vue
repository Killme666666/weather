<template>
    <div class="auth-container">
        <!-- SVG液态玻璃滤镜 -->
        <svg class="svg-filters" style="position:absolute;width:0;height:0;">
            <filter id="glass-distortion" x="-10%" y="-10%" width="120%" height="120%" filterUnits="objectBoundingBox">
                <feTurbulence type="fractalNoise" baseFrequency="0.0015 0.003" numOctaves="2" seed="5"
                    result="turbulence" />
                <feComponentTransfer in="turbulence" result="mapped">
                    <feFuncR type="gamma" amplitude="0.8" exponent="8" offset="0.5" />
                    <feFuncG type="gamma" amplitude="0.2" exponent="2" offset="0.1" />
                    <feFuncB type="gamma" amplitude="0.5" exponent="6" offset="0.3" />
                </feComponentTransfer>
                <feGaussianBlur in="turbulence" stdDeviation="2" result="softMap" />
                <feSpecularLighting in="softMap" surfaceScale="3" specularConstant="0.8" specularExponent="80"
                    lighting-color="white" result="specLight">
                    <fePointLight x="-150" y="-150" z="250" />
                </feSpecularLighting>
                <feComposite in="specLight" operator="arithmetic" k1="0" k2="1" k3="0.8" k4="0" result="litImage" />
                <feDisplacementMap in="SourceGraphic" in2="softMap" scale="18" xChannelSelector="R"
                    yChannelSelector="G" />
            </filter>
        </svg>

        <!-- 粒子背景层 -->
        <canvas ref="particlesCanvas" class="particles-canvas"></canvas>

        <!-- 地球背景层 -->
        <div class="earth-background" @mousemove="handleMouseMove" @mouseleave="handleMouseLeave"
            @click="handlePureViewClick">
            <div ref="earthContainer" class="earth-container"></div>
            <div class="earth-glow"></div>
        </div>

        <!-- 扫描线效果 -->
        <div class="scanline-overlay"></div>

        <!-- 欢迎界面 -->
        <transition name="fade">
            <div v-if="currentView === 'welcome'" class="welcome-screen" :class="{ hidden: isPureView }"
                @click="handleWelcomeClick">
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
                    <button class="welcome-btn" @click.stop="switchView('login')">
                        开始
                    </button>
                    <p class="welcome-hint">点击任意位置进入纯净界面</p>
                </div>
            </div>
        </transition>

        <!-- 登录/注册卡片 -->
        <transition name="slide-fade" mode="out-in">
            <div v-if="currentView === 'login' || currentView === 'register'" key="auth" class="auth-box">
                <div class="glass-card">
                    <div class="card-content">
                        <div class="auth-header">
                            <div class="header-main">
                                <img :src="currentView === 'login' ? '/天气图标/太阳可爱晴天.gif' : '/天气图标/天气预报.gif'" alt="Logo"
                                    class="side-logo" />
                                <h2 class="title">{{ currentView === 'login' ? '登录平台' : '新用户注册' }}</h2>
                            </div>
                            <p class="subtitle">{{ currentView === 'login' ? '气象数据可视化分析系统' : '加入我们，探索大气奥秘' }}</p>
                        </div>

                        <el-form :model="authForm" :rules="authRules" ref="authFormRef" label-width="90px"
                            label-position="left" hide-required-asterisk>
                            <el-form-item label="邮箱" prop="email">
                                <el-input v-model="authForm.email" placeholder="请输入邮箱"
                                    :prefix-icon="Message"></el-input>
                            </el-form-item>

                            <el-form-item label="密码" prop="password">
                                <el-input v-model="authForm.password" type="password" placeholder="请输入密码"
                                    :prefix-icon="Lock" show-password></el-input>
                            </el-form-item>

                            <el-form-item v-if="currentView === 'register'" label="确认密码" prop="confirmPassword">
                                <el-input v-model="authForm.confirmPassword" type="password" placeholder="请再次输入"
                                    :prefix-icon="Lock" show-password></el-input>
                            </el-form-item>

                            <el-form-item v-if="currentView === 'register'" label="验证码" prop="code">
                                <div class="code-row">
                                    <el-input v-model="authForm.code" placeholder="验证码" :prefix-icon="Key"></el-input>
                                    <el-button @click="handleSendCode('REGISTER')" :disabled="sending" class="code-btn">
                                        {{ sending ? `${count}s` : '发送' }}
                                    </el-button>
                                </div>
                            </el-form-item>

                            <el-form-item label="安全验证" prop="captchaVerification">
                                <div class="captcha-row">
                                    <el-button type="primary" plain @click="showCaptcha = true" class="captcha-btn"
                                        size="small">
                                        点击验证
                                    </el-button>
                                    <span v-if="authForm.captchaVerification" class="verified-tag">
                                        <el-icon>
                                            <SuccessFilled />
                                        </el-icon>
                                    </span>
                                </div>
                            </el-form-item>

                            <div class="form-actions">
                                <el-button type="primary" @click="handleAuthSubmit" :loading="submitting"
                                    class="submit-btn">
                                    {{ currentView === 'login' ? '立即登录' : '立即注册' }}
                                </el-button>
                            </div>

                            <div class="switch-mode">
                                <div class="mode-left">
                                    <el-link type="primary" @click="toggleAuthMode" :underline="false">
                                        {{ currentView === 'login' ? '立即注册' : '返回登录' }}
                                    </el-link>
                                </div>
                                <el-link v-if="currentView === 'login'" type="info" @click="switchView('forgot')"
                                    :underline="false" class="forgot-link">
                                    忘记密码
                                </el-link>
                            </div>
                        </el-form>
                    </div>
                </div>
            </div>

            <!-- 忘记密码卡片 -->
            <div v-else-if="currentView === 'forgot'" key="forgot" class="auth-box">
                <div class="glass-card">
                    <div class="card-content">
                        <div class="auth-header">
                            <div class="header-main">
                                <img src="/天气图标/天气雷阵雨.gif" alt="Logo" class="side-logo" />
                                <h2 class="title">重置密码</h2>
                            </div>
                            <p class="subtitle">通过邮箱验证码重置您的账户密码</p>
                        </div>

                        <el-form :model="forgotForm" :rules="forgotRules" ref="forgotFormRef" label-width="90px"
                            label-position="left" hide-required-asterisk>
                            <el-form-item label="邮箱" prop="email">
                                <el-input v-model="forgotForm.email" placeholder="请输入绑定的邮箱"
                                    :prefix-icon="Message"></el-input>
                            </el-form-item>

                            <el-form-item label="新密码" prop="password">
                                <el-input v-model="forgotForm.password" type="password" placeholder="请输入新密码"
                                    :prefix-icon="Lock" show-password></el-input>
                            </el-form-item>

                            <el-form-item label="确认新密码" prop="confirmPassword">
                                <el-input v-model="forgotForm.confirmPassword" type="password" placeholder="请再次输入"
                                    :prefix-icon="Lock" show-password></el-input>
                            </el-form-item>

                            <el-form-item label="验证码" prop="code">
                                <div class="code-row">
                                    <el-input v-model="forgotForm.code" placeholder="验证码" :prefix-icon="Key"></el-input>
                                    <el-button @click="handleSendCode('FORGOT_PASSWORD')" :disabled="sending"
                                        class="code-btn">
                                        {{ sending ? `${count}s` : '发送' }}
                                    </el-button>
                                </div>
                            </el-form-item>

                            <el-form-item label="安全验证" prop="captchaVerification">
                                <div class="captcha-row">
                                    <el-button type="primary" plain @click="showCaptcha = true" class="captcha-btn">
                                        点击验证
                                    </el-button>
                                    <span v-if="forgotForm.captchaVerification" class="verified-tag">
                                        <el-icon>
                                            <SuccessFilled />
                                        </el-icon>
                                        验证成功
                                    </span>
                                </div>
                            </el-form-item>

                            <div class="form-actions">
                                <el-button type="primary" @click="handleForgotSubmit" :loading="submitting"
                                    class="submit-btn">
                                    提交重置
                                </el-button>
                            </div>

                            <div class="switch-mode">
                                <el-link type="primary" @click="switchView('login')" :underline="false">
                                    返回登录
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

<script setup>
/* eslint-disable */
import { ref, reactive, watch, computed, onMounted, onUnmounted, nextTick } from 'vue';
import { ElMessage } from 'element-plus';
import { Message, Lock, Key, SuccessFilled, Loading, ArrowRightBold } from '@element-plus/icons-vue';
import { login, register, sendCode, getCaptcha, checkCaptcha } from '@/api/auth';
import request from '../utils/request';
import { useRouter } from 'vue-router';

const router = useRouter();

// ============================================================
// 视图状态管理
// ============================================================
const currentView = ref('welcome'); // 'welcome' | 'login' | 'register' | 'forgot'

const switchView = (view) => {
    currentView.value = view;
    isPureView.value = false;
    // 切换时重置表单
    resetForms();
};

const toggleAuthMode = () => {
    currentView.value = currentView.value === 'login' ? 'register' : 'login';
    resetForms();
};

const resetForms = () => {
    authForm.value = { email: authForm.value.email, password: '', confirmPassword: '', code: '', captchaVerification: '' };
    forgotForm.value = { email: '', password: '', confirmPassword: '', code: '', captchaVerification: '' };
    showCaptcha.value = false;
    if (authFormRef.value) authFormRef.value.clearValidate();
    if (forgotFormRef.value) forgotFormRef.value.clearValidate();
};

// 欢迎界面点击 - 进入纯净界面
const isPureView = ref(false);
const handleWelcomeClick = (e) => {
    if (e.target.closest('.welcome-btn')) return;
    // 点击任意位置进入纯净界面
    isPureView.value = true;
    autoRotate = false;
};

// 纯净界面点击 - 返回欢迎界面
const handlePureViewClick = (e) => {
    if (!isPureView.value) return;
    if (e.target.closest('.welcome-screen')) return;
    isPureView.value = false;
    autoRotate = true;
};

// 文字动画
const titleChars = '气象监测平台'.split('');
const subtitleChars = 'Meteorological Monitoring Platform'.split('');

// ============================================================
// 背景：D3地球 + 粒子效果（只初始化一次）
// ============================================================
const earthContainer = ref(null);
const particlesCanvas = ref(null);

// d3 v3 使用全局变量方式加载
let d3 = null;
let topojson = null;

// 动态加载 d3 v3 和 topojson
const loadD3 = async () => {
    return new Promise((resolve) => {
        if (window.d3) {
            d3 = window.d3;
            topojson = window.topojson;
            resolve();
            return;
        }

        const d3Script = document.createElement('script');
        d3Script.src = 'https://d3js.org/d3.v3.min.js';
        d3Script.onload = () => {
            d3 = window.d3;
            const topoScript = document.createElement('script');
            topoScript.src = 'https://d3js.org/topojson.v1.min.js';
            topoScript.onload = () => {
                topojson = window.topojson;
                resolve();
            };
            document.head.appendChild(topoScript);
        };
        document.head.appendChild(d3Script);
    });
};

// 地球相关
let projection, path, svg, graticule;
let mouseX = 0, mouseY = 0;
let targetRotation = [0, 0];
let currentRotation = [0, 0];
let autoRotate = true;
const autoRotateSpeed = 0.3;
let isEarthReady = false;

// 北京坐标 [经度, 纬度]
const beijingCoord = [116.4, 39.9];
let beijingMarker = null;
let beijingLabel = null;

// 粒子效果
let particleAnimationId = null;

// 鼠标事件处理
const handleMouseMove = (e) => {
    if (currentView.value !== 'welcome') return;

    mouseX = e.clientX;
    mouseY = e.clientY;

    if (isEarthReady && earthContainer.value) {
        const rect = earthContainer.value.getBoundingClientRect();
        const dx = mouseX - (rect.left + rect.width / 2);
        const dy = mouseY - (rect.top + rect.height / 2);

        const mouseAngle = Math.atan2(dx, -dy) * 180 / Math.PI;
        const targetLon = mouseAngle - beijingCoord[0];
        const targetLat = -beijingCoord[1] + (dy / rect.height) * 60;

        targetRotation = [targetLon, targetLat];
    }
};

const handleMouseLeave = () => {
    if (currentView.value === 'welcome') {
        autoRotate = true;
    }
};

// 初始化粒子效果
const initParticles = () => {
    const canvas = particlesCanvas.value;
    if (!canvas) return;

    canvas.width = window.innerWidth;
    canvas.height = window.innerHeight;

    const gl = canvas.getContext('webgl', { alpha: true, depth: false });
    if (!gl) {
        console.warn('WebGL not supported, using fallback');
        return;
    }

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
  `;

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
  `;

    function createShader(type, source) {
        const shader = gl.createShader(type);
        gl.shaderSource(shader, source);
        gl.compileShader(shader);
        if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) {
            console.error('Shader compile error:', gl.getShaderInfoLog(shader));
            gl.deleteShader(shader);
            return null;
        }
        return shader;
    }

    function createProgram(vertexShader, fragmentShader) {
        const program = gl.createProgram();
        gl.attachShader(program, vertexShader);
        gl.attachShader(program, fragmentShader);
        gl.linkProgram(program);
        if (!gl.getProgramParameter(program, gl.LINK_STATUS)) {
            console.error('Program link error:', gl.getProgramInfoLog(program));
            return null;
        }
        return program;
    }

    const vertexShader = createShader(gl.VERTEX_SHADER, vertexShaderSource);
    const fragmentShader = createShader(gl.FRAGMENT_SHADER, fragmentShaderSource);

    if (!vertexShader || !fragmentShader) return;

    const program = createProgram(vertexShader, fragmentShader);
    if (!program) return;

    gl.useProgram(program);

    const particleCount = 200;
    const particleSpread = 10;
    const particleBaseSize = 100;
    const speed = 0.1;

    const positions = new Float32Array(particleCount * 3);
    const randoms = new Float32Array(particleCount * 4);
    const colors = new Float32Array(particleCount * 3);
    const palette = [0.0, 1.0, 1.0];

    for (let i = 0; i < particleCount; i++) {
        let x, y, z, len;
        do {
            x = Math.random() * 2 - 1;
            y = Math.random() * 2 - 1;
            z = Math.random() * 2 - 1;
            len = x * x + y * y + z * z;
        } while (len > 1 || len === 0);
        const r = Math.cbrt(Math.random());
        positions.set([x * r, y * r, z * r], i * 3);
        randoms.set([Math.random(), Math.random(), Math.random(), Math.random()], i * 4);
        colors.set(palette, i * 3);
    }

    function createBuffer(data) {
        const buffer = gl.createBuffer();
        gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
        gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
        return buffer;
    }

    const positionBuffer = createBuffer(positions);
    const randomBuffer = createBuffer(randoms);
    const colorBuffer = createBuffer(colors);

    const positionLoc = gl.getAttribLocation(program, 'position');
    const randomLoc = gl.getAttribLocation(program, 'random');
    const colorLoc = gl.getAttribLocation(program, 'color');

    gl.bindBuffer(gl.ARRAY_BUFFER, positionBuffer);
    gl.enableVertexAttribArray(positionLoc);
    gl.vertexAttribPointer(positionLoc, 3, gl.FLOAT, false, 0, 0);

    gl.bindBuffer(gl.ARRAY_BUFFER, randomBuffer);
    gl.enableVertexAttribArray(randomLoc);
    gl.vertexAttribPointer(randomLoc, 4, gl.FLOAT, false, 0, 0);

    gl.bindBuffer(gl.ARRAY_BUFFER, colorBuffer);
    gl.enableVertexAttribArray(colorLoc);
    gl.vertexAttribPointer(colorLoc, 3, gl.FLOAT, false, 0, 0);

    const uTimeLoc = gl.getUniformLocation(program, 'uTime');
    const uSpreadLoc = gl.getUniformLocation(program, 'uSpread');
    const uBaseSizeLoc = gl.getUniformLocation(program, 'uBaseSize');
    const uSizeRandomnessLoc = gl.getUniformLocation(program, 'uSizeRandomness');
    const modelMatrixLoc = gl.getUniformLocation(program, 'modelMatrix');
    const viewMatrixLoc = gl.getUniformLocation(program, 'viewMatrix');
    const projectionMatrixLoc = gl.getUniformLocation(program, 'projectionMatrix');

    gl.uniform1f(uSpreadLoc, particleSpread);
    gl.uniform1f(uBaseSizeLoc, particleBaseSize);
    gl.uniform1f(uSizeRandomnessLoc, 1.0);

    const fov = 15 * Math.PI / 180;
    const aspect = canvas.width / canvas.height;
    const near = 0.1;
    const far = 100;
    const cameraDistance = 20;

    function perspectiveMatrix(fov, aspect, near, far) {
        const f = 1.0 / Math.tan(fov / 2);
        const nf = 1 / (near - far);
        return new Float32Array([
            f / aspect, 0, 0, 0,
            0, f, 0, 0,
            0, 0, (far + near) * nf, -1,
            0, 0, (2 * far * near) * nf, 0
        ]);
    }

    function translationMatrix(x, y, z) {
        return new Float32Array([
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, 1, 0,
            x, y, z, 1
        ]);
    }

    function identityMatrix() {
        return new Float32Array([
            1, 0, 0, 0,
            0, 1, 0, 0,
            0, 0, 1, 0,
            0, 0, 0, 1
        ]);
    }

    const projectionMatrix = perspectiveMatrix(fov, aspect, near, far);
    const viewMatrix = translationMatrix(0, 0, -cameraDistance);
    const modelMatrix = identityMatrix();

    gl.uniformMatrix4fv(projectionMatrixLoc, false, projectionMatrix);
    gl.uniformMatrix4fv(viewMatrixLoc, false, viewMatrix);
    gl.uniformMatrix4fv(modelMatrixLoc, false, modelMatrix);

    function resize() {
        canvas.width = window.innerWidth;
        canvas.height = window.innerHeight;
        gl.viewport(0, 0, canvas.width, canvas.height);

        const newAspect = canvas.width / canvas.height;
        const newProjection = perspectiveMatrix(fov, newAspect, near, far);
        gl.uniformMatrix4fv(projectionMatrixLoc, false, newProjection);
    }

    window.addEventListener('resize', resize);
    resize();

    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);

    let elapsed = 0;
    let lastTime = performance.now();

    function animate(time) {
        particleAnimationId = requestAnimationFrame(animate);

        const delta = time - lastTime;
        lastTime = time;
        elapsed += delta * speed;

        gl.uniform1f(uTimeLoc, elapsed * 0.001);

        const rotX = Math.sin(elapsed * 0.0002) * 0.1;
        const rotY = Math.cos(elapsed * 0.0005) * 0.15;

        const cosX = Math.cos(rotX), sinX = Math.sin(rotX);
        const cosY = Math.cos(rotY), sinY = Math.sin(rotY);

        const rotMatrix = new Float32Array([
            cosY, sinX * sinY, cosX * sinY, 0,
            0, cosX, -sinX, 0,
            -sinY, sinX * cosY, cosX * cosY, 0,
            0, 0, 0, 1
        ]);

        gl.uniformMatrix4fv(modelMatrixLoc, false, rotMatrix);

        gl.clear(gl.COLOR_BUFFER_BIT);
        gl.drawArrays(gl.POINTS, 0, particleCount);
    }

    particleAnimationId = requestAnimationFrame(animate);
};

// 初始化地球
const initEarth = () => {
    const container = earthContainer.value;
    if (!container) return;

    const width = window.innerWidth;
    const height = window.innerHeight;
    const radius = Math.min(width, height) * 0.35;

    projection = d3.geo.orthographic()
        .scale(radius)
        .translate([width / 2, height / 2])
        .clipAngle(90)
        .precision(0.1);

    path = d3.geo.path()
        .projection(projection);

    svg = d3.select(container).append("svg")
        .attr("width", width)
        .attr("height", height)
        .attr("class", "earth-svg");

    graticule = d3.geo.graticule()
        .step([15, 15]);

    svg.append("circle")
        .attr("cx", width / 2)
        .attr("cy", height / 2)
        .attr("r", radius)
        .attr("class", "sphere")
        .style("fill", "rgba(5, 15, 25, 0.8)")
        .style("stroke", "rgba(0, 255, 255, 0.2)")
        .style("stroke-width", "1px");

    svg.append("path")
        .datum(graticule)
        .attr("class", "graticule")
        .attr("d", path);

    svg.append("path")
        .datum({ type: "Sphere" })
        .attr("class", "graticule-outline")
        .attr("d", path);

    const markerGroup = svg.append("g").attr("class", "beijing-marker-group");

    beijingMarker = markerGroup.append("path")
        .attr("class", "beijing-star")
        .style("fill", "#FFD700")
        .style("stroke", "#FF6B00")
        .style("stroke-width", "1px")
        .style("filter", "drop-shadow(0 0 8px rgba(255, 215, 0, 0.8))");

    beijingLabel = markerGroup.append("text")
        .attr("class", "beijing-label")
        .style("fill", "#FFD700")
        .style("font-size", "12px")
        .style("font-weight", "bold")
        .style("font-family", "Inter, sans-serif")
        .style("text-shadow", "0 0 10px rgba(255, 215, 0, 0.8)")
        .text("北京");

    d3.json("https://cdn.jsdelivr.net/npm/world-atlas@2/countries-110m.json", function (error, world) {
        if (error) {
            console.error("加载地图数据失败:", error);
            drawFallbackEarth();
            return;
        }

        const countries = topojson.feature(world, world.objects.countries);
        const boundaries = topojson.mesh(world, world.objects.countries, function (a, b) { return a !== b });

        svg.selectAll(".country")
            .data(countries.features)
            .enter().append("path")
            .attr("class", "country")
            .attr("d", path);

        svg.append("path")
            .datum(boundaries)
            .attr("class", "boundary")
            .attr("d", path);

        isEarthReady = true;

        const chinaCenter = [105, 35];
        const initialRotation = [-chinaCenter[0], -chinaCenter[1]];
        projection.rotate(initialRotation);
        currentRotation = initialRotation.slice();
        targetRotation = initialRotation.slice();

        setTimeout(function () {
            svg.classed("earth-entrance", true);
        }, 100);

        animateEarth();
    });
};

const drawFallbackEarth = () => {
    console.log("使用备用地球样式");
    isEarthReady = true;
    animateEarth();
};

const animateEarth = () => {
    function frame() {
        if (autoRotate) {
            targetRotation[0] += autoRotateSpeed;
        }

        currentRotation[0] += (targetRotation[0] - currentRotation[0]) * 0.05;
        currentRotation[1] += (targetRotation[1] - currentRotation[1]) * 0.05;
        currentRotation[1] = Math.max(-60, Math.min(60, currentRotation[1]));

        projection.rotate([currentRotation[0], currentRotation[1]]);
        updateEarth();

        requestAnimationFrame(frame);
    }

    frame();
};

const starPath = (cx, cy, outerR, innerR) => {
    const points = [];
    for (let i = 0; i < 5; i++) {
        const outerAngle = (i * 72 - 90) * Math.PI / 180;
        points.push([
            cx + outerR * Math.cos(outerAngle),
            cy + outerR * Math.sin(outerAngle)
        ]);
        const innerAngle = ((i * 72 + 36) - 90) * Math.PI / 180;
        points.push([
            cx + innerR * Math.cos(innerAngle),
            cy + innerR * Math.sin(innerAngle)
        ]);
    }
    return "M" + points.map(p => p.join(",")).join("L") + "Z";
};

const updateEarth = () => {
    if (!isEarthReady) return;

    svg.selectAll("path").attr("d", path);

    if (beijingMarker && beijingLabel) {
        const beijingPoint = projection(beijingCoord);

        if (beijingPoint) {
            const d = d3.geo.distance(
                beijingCoord,
                projection.invert([svg.attr("width") / 2, svg.attr("height") / 2])
            );

            if (d < Math.PI / 2) {
                const starSize = 10;
                beijingMarker
                    .attr("d", starPath(beijingPoint[0], beijingPoint[1], starSize, starSize * 0.4))
                    .style("display", "block");

                beijingLabel
                    .attr("x", beijingPoint[0])
                    .attr("y", beijingPoint[1] - starSize - 5)
                    .attr("text-anchor", "middle")
                    .style("display", "block");
            } else {
                beijingMarker.style("display", "none");
                beijingLabel.style("display", "none");
            }
        } else {
            beijingMarker.style("display", "none");
            beijingLabel.style("display", "none");
        }
    }
};

// ============================================================
// 表单逻辑
// ============================================================
const sending = ref(false);
const count = ref(60);
const submitting = ref(false);
const showCaptcha = ref(false);

// 登录/注册表单
const authFormRef = ref(null);
const authForm = ref({
    email: '',
    password: '',
    confirmPassword: '',
    code: '',
    captchaVerification: ''
});

// 忘记密码表单
const forgotFormRef = ref(null);
const forgotForm = ref({
    email: '',
    password: '',
    confirmPassword: '',
    code: '',
    captchaVerification: ''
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

watch(showCaptcha, (val) => {
    if (val) fetchCaptcha();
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
        const yPos = captchaData.y !== undefined ? captchaData.y : 5.0;
        const pointObj = { x: Math.round(sliderLeft.value), y: yPos };
        const pointJson = JSON.stringify(pointObj);

        const res = await checkCaptcha({
            captchaType: 'blockPuzzle',
            pointJson: pointJson,
            token: captchaData.token
        });

        if (res.repCode === '0000') {
            let token = '';
            if (res.repData) {
                if (typeof res.repData === 'string') {
                    token = res.repData;
                } else if (res.repData.captchaVerification) {
                    token = res.repData.captchaVerification;
                }
            }

            if (!token || (token && !token.includes('---'))) {
                const fallbackToken = `${captchaData.token}---${pointJson}`;
                if (!token) token = fallbackToken;
                else if (!token.includes('---')) token = `${token}---${pointJson}`;
            }

            // 设置到当前活跃的表单
            if (currentView.value === 'forgot') {
                forgotForm.value.captchaVerification = token;
            } else {
                authForm.value.captchaVerification = token;
            }

            showCaptcha.value = false;
            ElMessage.success('安全验证成功');

            const formRef = currentView.value === 'forgot' ? forgotFormRef.value : authFormRef.value;
            if (formRef) {
                formRef.validateField('captchaVerification');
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

// 登录/注册校验规则
const authRules = computed(() => {
    const validateConfirmPassword = (rule, value, callback) => {
        if (value === '') {
            callback(new Error('请再次输入密码'));
        } else if (value !== authForm.value.password) {
            callback(new Error('两次输入密码不一致'));
        } else {
            callback();
        }
    };

    const baseRules = {
        email: [
            { required: true, message: '请输入邮箱', trigger: 'blur' },
            { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
        ],
        password: [
            { required: true, message: '请输入密码', trigger: 'blur' },
            { min: 6, message: '密码长度至少6位', trigger: 'blur' }
        ]
    };

    if (currentView.value === 'register') {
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

// 忘记密码校验规则
const forgotRules = {
    email: [
        { required: true, message: '请输入邮箱', trigger: 'blur' },
        { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }
    ],
    code: [{ required: true, message: '请输入验证码', trigger: 'blur' }],
    captchaVerification: [
        { required: true, message: '请完成安全验证', trigger: 'change' }
    ],
    password: [
        { required: true, message: '请输入新密码', trigger: 'blur' },
        { min: 6, message: '密码长度至少6位', trigger: 'blur' }
    ],
    confirmPassword: [
        {
            validator: (rule, value, callback) => {
                if (value === '') {
                    callback(new Error('请再次输入密码'));
                } else if (value !== forgotForm.value.password) {
                    callback(new Error('两次输入密码不一致'));
                } else {
                    callback();
                }
            },
            trigger: 'blur'
        }
    ]
};

// 发送验证码
const handleSendCode = async (type) => {
    const form = type === 'FORGOT_PASSWORD' ? forgotForm.value : authForm.value;
    if (!form.email) return ElMessage.warning('请先输入邮箱');

    const emailReg = /^[a-zA-Z0-9_-]+@[a-zA-Z0-9_-]+(\.[a-zA-Z0-9_-]+)+$/;
    if (!emailReg.test(form.email)) return ElMessage.warning('邮箱格式不正确');

    try {
        sending.value = true;
        const res = await sendCode(form.email, type);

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

// 登录/注册提交
const handleAuthSubmit = async () => {
    if (!authFormRef.value) return;

    try {
        await authFormRef.value.validate();

        if (!authForm.value.captchaVerification) {
            showCaptcha.value = true;
            return;
        }

        submitting.value = true;

        const res = currentView.value === 'login'
            ? await login(authForm.value)
            : await register(authForm.value);

        if (res.code === 200 || (!res.code && res.data)) {
            const token = res.data?.token || res.data;
            localStorage.setItem('token', token);
            ElMessage.success(currentView.value === 'login' ? '欢迎回来' : '注册成功，欢迎加入');

            try {
                const email = authForm.value.email;
                const savedTheme = localStorage.getItem('userTheme_' + email);
                if (savedTheme) {
                    document.body.style.background = savedTheme;
                }
            } catch { /* ignore */ }

            router.push('/home');
        } else {
            if (res.message && res.message.includes('人机验证未通过')) {
                authForm.value.captchaVerification = '';
                showCaptcha.value = true;
            } else {
                ElMessage.error(res.message || (currentView.value === 'login' ? '登录失败' : '注册失败'));
            }
        }
    } catch (err) {
        submitting.value = false;

        let errorMsg = '';
        if (err && err.response && err.response.data) {
            errorMsg = err.response.data.message || err.response.data.error || '';
        } else if (err && err.message) {
            errorMsg = err.message;
        }

        if (errorMsg && errorMsg.includes('人机验证未通过')) {
            authForm.value.captchaVerification = '';
            showCaptcha.value = true;
        } else if (err && typeof err === 'object' && !err.message && !err.response) {
            console.warn('表单校验未通过:', err);
        } else {
            ElMessage.error((currentView.value === 'login' ? '登录' : '注册') + '失败: ' + (errorMsg || '未知错误'));
        }
    } finally {
        submitting.value = false;
    }
};

// 忘记密码提交
const handleForgotSubmit = async () => {
    if (!forgotFormRef.value) return;

    try {
        await forgotFormRef.value.validate();

        if (!forgotForm.value.captchaVerification) {
            showCaptcha.value = true;
            return;
        }

        submitting.value = true;

        const res = await request.post('/api/auth/reset-password', forgotForm.value);

        if (res.code === 200) {
            ElMessage.success('密码重置成功，请重新登录');
            switchView('login');
        } else {
            if (res.message && res.message.includes('人机验证未通过')) {
                forgotForm.value.captchaVerification = '';
                showCaptcha.value = true;
            } else {
                forgotForm.value.captchaVerification = '';
                showCaptcha.value = true;
                ElMessage.error(res.message || '重置失败');
            }
        }
    } catch (err) {
        console.error(err);

        let errorMsg = '';
        if (err && err.response && err.response.data) {
            errorMsg = err.response.data.message || err.response.data.error || '';
        } else if (err && err.message) {
            errorMsg = err.message;
        }

        if (errorMsg && errorMsg.includes('人机验证未通过')) {
            forgotForm.value.captchaVerification = '';
            showCaptcha.value = true;
        } else {
            forgotForm.value.captchaVerification = '';
            showCaptcha.value = true;
            ElMessage.error(errorMsg || '请求失败，请重试');
        }
    } finally {
        submitting.value = false;
    }
};

// 生命周期
onMounted(async () => {
    await nextTick();
    initParticles();
    await loadD3();
    initEarth();
    initLiquidGlassEffect();
});

onUnmounted(() => {
    if (particleAnimationId) {
        cancelAnimationFrame(particleAnimationId);
    }
});

// 液态玻璃3D倾斜交互效果
const initLiquidGlassEffect = () => {
    const glassCards = document.querySelectorAll('.glass-card');
    glassCards.forEach(card => {
        card.addEventListener('mousemove', function (e) {
            const rect = this.getBoundingClientRect();
            const x = e.clientX - rect.left;
            const y = e.clientY - rect.top;
            const centerX = rect.width / 2;
            const centerY = rect.height / 2;
            const maxTilt = 8;

            const rotateY = ((x - centerX) / centerX) * maxTilt;
            const rotateX = -((y - centerY) / centerY) * maxTilt;

            // 计算高光位置
            const shineX = (x / rect.width) * 100;
            const shineY = (y / rect.height) * 100;

            this.style.transform = `perspective(800px) rotateX(${rotateX}deg) rotateY(${rotateY}deg)`;
            this.style.background = `radial-gradient(circle at ${shineX}% ${shineY}%, rgba(0,255,255,0.12) 0%, rgba(255,255,255,0.08) 50%, rgba(255,255,255,0.04) 100%)`;
        });

        card.addEventListener('mouseleave', function () {
            this.style.transform = 'perspective(800px) rotateX(0deg) rotateY(0deg)';
            this.style.background = 'rgba(255, 255, 255, 0.08)';
        });
    });
};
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

.auth-container {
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
    cursor: pointer;
    transition: opacity 0.8s ease, visibility 0.8s ease;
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

/* 玻璃拟态卡片 - 液态玻璃效果 */
.auth-box {
    position: fixed;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
    z-index: 20;
    width: 520px;
}

.glass-card {
    width: 100%;
    padding: 45px;
    border-radius: 28px;
    position: relative;
    overflow: hidden;
    transition: transform 0.3s ease, box-shadow 0.3s ease;
    cursor: default;

    /* 液态玻璃效果 */
    background: rgba(255, 255, 255, 0.08);
    backdrop-filter: blur(20px) saturate(180%);
    -webkit-backdrop-filter: blur(20px) saturate(180%);
    border: 1px solid rgba(0, 255, 255, 0.25);

    /* 增强阴影 */
    box-shadow:
        0 8px 32px rgba(0, 0, 0, 0.3),
        0 2px 8px rgba(0, 0, 0, 0.2),
        inset 0 1px 20px rgba(0, 255, 255, 0.1),
        inset 0 -1px 20px rgba(0, 255, 255, 0.05);

    /* SVG折射滤镜 */
    filter: url(#glass-distortion);
}

.glass-card:hover {
    box-shadow:
        0 12px 48px rgba(0, 0, 0, 0.4),
        0 4px 12px rgba(0, 0, 0, 0.3),
        inset 0 1px 25px rgba(0, 255, 255, 0.15),
        inset 0 -1px 25px rgba(0, 255, 255, 0.08);
}

/* 流光动画层 */
.glass-card::before {
    content: '';
    position: absolute;
    top: 0;
    left: -100%;
    width: 300%;
    height: 100%;
    background: linear-gradient(115deg,
            transparent 20%,
            rgba(0, 255, 255, 0.03) 35%,
            rgba(0, 255, 255, 0.1) 45%,
            rgba(0, 255, 255, 0.2) 50%,
            rgba(0, 255, 255, 0.1) 55%,
            rgba(0, 255, 255, 0.03) 65%,
            transparent 80%);
    transform: skewX(-25deg);
    animation: liquidShine 4s ease-in-out infinite;
    z-index: 1;
    pointer-events: none;
}

@keyframes liquidShine {

    0%,
    100% {
        left: -100%;
    }

    50% {
        left: 200%;
    }
}

/* 高光边缘层 */
.glass-card::after {
    content: '';
    position: absolute;
    inset: 0;
    border-radius: 28px;
    border: 1px solid rgba(0, 255, 255, 0.15);
    box-shadow:
        inset 2px 2px 10px 0 rgba(0, 255, 255, 0.15),
        inset -2px -2px 10px 0 rgba(0, 255, 255, 0.06),
        inset 0 0 30px rgba(0, 255, 255, 0.04);
    pointer-events: none;
    z-index: 2;
}

.card-content {
    position: relative;
    z-index: 3;
    padding: 0;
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

/* Captcha 样式 */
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
:deep(.el-form-item) {
    margin-bottom: 22px;
}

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
    background: rgba(255, 255, 255, 0.1) !important;
    /* 光晕效果 */
    filter: drop-shadow(0 0 8px rgba(0, 255, 255, 0.3));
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
    font-weight: 600;
    border-radius: 14px;
    background: linear-gradient(135deg, rgba(0, 255, 255, 0.8) 0%, rgba(0, 150, 255, 0.8) 100%);
    border: none;
    margin-top: 10px;
    position: relative;
    overflow: hidden;
    transition: all 0.3s ease;
    text-transform: uppercase;
    letter-spacing: 2px;
}

.submit-btn::before {
    content: '';
    position: absolute;
    top: 0;
    left: -100%;
    width: 100%;
    height: 100%;
    background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.2), transparent);
    transition: left 0.5s ease;
}

.submit-btn:hover {
    transform: translateY(-3px);
    box-shadow: 0 10px 30px rgba(0, 255, 255, 0.4);
}

.submit-btn:hover::before {
    left: 100%;
}

.submit-btn:active {
    transform: translateY(0);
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

/* 过渡动画 */
.fade-enter-active,
.fade-leave-active {
    transition: opacity 0.5s ease;
}

.fade-enter-from,
.fade-leave-to {
    opacity: 0;
}

.slide-fade-enter-active {
    transition: all 0.3s ease-out;
}

.slide-fade-leave-active {
    transition: all 0.2s ease-in;
}

.slide-fade-enter-from {
    transform: translate(-50%, -50%) scale(0.95);
    opacity: 0;
}

.slide-fade-leave-to {
    transform: translate(-50%, -50%) scale(1.05);
    opacity: 0;
}
</style>
