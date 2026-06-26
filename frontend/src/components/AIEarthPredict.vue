<template>
    <div class="ai-earth-card">
        <!-- 头部 -->
        <div class="earth-header">
            <div class="earth-icon-wrapper">
                <span class="earth-icon">🤖</span>
            </div>
            <div class="earth-title">
                <h4>AI 气象预测</h4>
                <p class="earth-subtitle">基于 OpenCastKit 的全球气象预测</p>
            </div>
            <div class="earth-actions">
                <button class="action-btn secondary" @click="showModelInfo = !showModelInfo">
                    <span class="btn-icon">ℹ️</span>
                    模型信息
                </button>
                <button class="action-btn primary" @click="toggleFullscreen">
                    <span class="btn-icon">{{ isFullscreen ? '🔲' : '⛶' }}</span>
                    {{ isFullscreen ? '退出全屏' : '全屏' }}
                </button>
            </div>
        </div>

        <!-- 模型信息卡片 -->
        <div class="model-info-card" v-if="showModelInfo">
            <div class="model-grid">
                <div class="model-item" v-for="model in models" :key="model.name"
                    :class="{ 'model-active': activeModel === model.name }" @click="activeModel = model.name">
                    <div class="model-header">
                        <span class="model-icon">{{ model.icon }}</span>
                        <span class="model-name">{{ model.name }}</span>
                    </div>
                    <p class="model-desc">{{ model.description }}</p>
                    <div class="model-stats">
                        <div class="stat">
                            <span class="stat-label">分辨率</span>
                            <span class="stat-value">{{ model.resolution }}</span>
                        </div>
                        <div class="stat">
                            <span class="stat-label">预报时效</span>
                            <span class="stat-value">{{ model.forecastDays }}天</span>
                        </div>
                        <div class="stat">
                            <span class="stat-label">训练数据</span>
                            <span class="stat-value">{{ model.trainingData }}</span>
                        </div>
                    </div>
                    <div class="model-arch">
                        <span class="arch-label">模型架构</span>
                        <span class="arch-value">{{ model.architecture }}</span>
                    </div>
                    <div class="model-training">
                        <span class="train-label">训练配置</span>
                        <span class="train-value">{{ model.trainingConfig }}</span>
                    </div>
                    <!-- 超参数详情 -->
                    <div class="model-hyperparams">
                        <div class="hyperparams-title">详细超参数</div>
                        <div class="hyperparams-grid">
                            <div v-for="(value, key) in model.hyperparameters" :key="key" class="hyperparam-item">
                                <span class="hyperparam-key">{{ key }}</span>
                                <span class="hyperparam-value">{{ value }}</span>
                            </div>
                        </div>
                    </div>
                    <div class="model-performance">
                        <span class="perf-label">性能评分</span>
                        <div class="perf-bar">
                            <div class="perf-fill" :style="{ width: model.performance + '%' }"></div>
                        </div>
                        <span class="perf-value">{{ model.performance }}%</span>
                    </div>
                </div>
            </div>
        </div>

        <!-- 预测图层选择 -->
        <div class="earth-layers">
            <div class="layer-tabs">
                <button v-for="layer in layers" :key="layer.key"
                    :class="['layer-tab', { active: activeLayer === layer.key }]" @click="activeLayer = layer.key">
                    <span class="layer-icon">{{ layer.icon }}</span>
                    <span class="layer-label">{{ layer.label }}</span>
                </button>
            </div>
        </div>

        <!-- 预测时间选择 -->
        <div class="time-selector">
            <div class="time-tabs">
                <button v-for="time in forecastTimes" :key="time.key"
                    :class="['time-tab', { active: activeTime === time.key }]" @click="activeTime = time.key">
                    <span class="time-label">{{ time.label }}</span>
                    <span class="time-desc">{{ time.desc }}</span>
                </button>
            </div>
        </div>

        <!-- 预测容器 -->
        <div class="earth-wrapper">
            <div :class="['earth-container', { fullscreen: isFullscreen }]">
                <iframe :src="currentUrl" class="earth-iframe" frameborder="0" scrolling="no" allowfullscreen
                    @load="onIframeLoad" @error="onIframeError"></iframe>
                <div v-if="iframeLoading" class="iframe-loading">
                    <div class="loading-spinner"></div>
                    <span>AI预测模型加载中...</span>
                </div>
                <div v-if="iframeError" class="iframe-error">
                    <div class="error-icon">⚠️</div>
                    <p>AI预测模型加载失败</p>
                    <p class="error-hint">请检查网络连接或稍后重试</p>
                    <button class="retry-btn" @click="retryLoad">重新加载</button>
                </div>
                <!-- 全屏退出按钮 -->
                <button v-if="isFullscreen" class="exit-fullscreen-btn" @click="toggleFullscreen">
                    ✕ 退出全屏
                </button>
                <div class="earth-meta">
                    <span class="meta-item">{{ currentLayerInfo.label }}</span>
                    <span class="meta-item">{{ currentTimeInfo.label }}</span>
                    <span class="meta-item">{{ activeModel }}</span>
                </div>
            </div>
        </div>

        <!-- 预测精度信息 -->
        <div class="accuracy-info">
            <h5>预测精度对比</h5>
            <div class="accuracy-grid">
                <div class="accuracy-item" v-for="(item, index) in accuracyData" :key="index">
                    <div class="accuracy-header">
                        <span class="accuracy-icon">{{ item.icon }}</span>
                        <span class="accuracy-label">{{ item.label }}</span>
                    </div>
                    <div class="accuracy-bars">
                        <div class="accuracy-bar-item" v-for="(bar, barIndex) in item.bars" :key="barIndex">
                            <span class="bar-label">{{ bar.label }}</span>
                            <div class="bar-track">
                                <div class="bar-fill" :style="{ width: bar.value + '%', background: bar.color }"></div>
                            </div>
                            <span class="bar-value">{{ bar.value }}%</span>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- 模型概览信息 - 紧凑布局 -->
        <div class="model-overview">
            <!-- AI模型优势 -->
            <div class="overview-section">
                <h5>AI 模型优势</h5>
                <div class="features-compact">
                    <div class="feature-row" v-for="feature in features" :key="feature.title">
                        <span class="feature-icon">{{ feature.icon }}</span>
                        <span class="feature-title">{{ feature.title }}</span>
                    </div>
                </div>
            </div>

            <!-- 技术架构 -->
            <div class="overview-section">
                <h5>技术架构</h5>
                <div class="arch-compact">
                    <span class="arch-step" v-for="(item, index) in archFlow" :key="index">
                        {{ item.icon }} {{ item.label }}
                    </span>
                </div>
            </div>

            <!-- 训练数据 -->
            <div class="overview-section">
                <h5>训练数据</h5>
                <div class="data-compact">
                    <span class="data-tag" v-for="(item, index) in trainingData" :key="index">
                        {{ item.icon }} {{ item.label }}: {{ item.value }}
                    </span>
                </div>
            </div>
        </div>

        <!-- 数据来源 -->
        <div class="data-source">
            <span class="source-label">数据来源：</span>
            <a href="https://github.com/HFAiLab/OpenCastKit" target="_blank" class="source-link">
                OpenCastKit - HFAI Lab
            </a>
            <span class="source-divider">|</span>
            <a href="https://www.high-flyer.cn/blog/opencast/" target="_blank" class="source-link">
                High-Flyer AI Earth
            </a>
            <span class="source-divider">|</span>
            <a href="https://huggingface.co/hf-ai/OpenCastKit" target="_blank" class="source-link">
                Hugging Face 模型
            </a>
        </div>
    </div>
</template>

<script setup>
import { ref, computed } from 'vue';

const activeLayer = ref('temperature');
const activeTime = ref('0h');
const isFullscreen = ref(false);
const showModelInfo = ref(false);
const activeModel = ref('GraphCast');
const iframeLoading = ref(true);
const iframeError = ref(false);

// iframe 加载完成
const onIframeLoad = () => {
    iframeLoading.value = false;
    iframeError.value = false;
    console.log('AI预测 iframe 加载完成');
};

// iframe 加载失败
const onIframeError = () => {
    iframeLoading.value = false;
    iframeError.value = true;
    console.error('AI预测 iframe 加载失败');
};

// 重试加载
const retryLoad = () => {
    iframeLoading.value = true;
    iframeError.value = false;
};

const layers = [
    { key: 'temperature', label: '温度', icon: '🌡️' },
    { key: 'wind', label: '风场', icon: '💨' },
    { key: 'precipitation', label: '降水', icon: '🌧️' },
    { key: 'pressure', label: '气压', icon: '📊' },
    { key: 'humidity', label: '湿度', icon: '💧' },
    { key: 'cloud', label: '云层', icon: '☁️' },
    { key: 'ocean', label: '海洋', icon: '🌊' },
    { key: 'radiation', label: '辐射', icon: '☀️' }
];

const forecastTimes = [
    { key: '0h', label: '当前', desc: '实时分析' },
    { key: '6h', label: '6小时', desc: '短时临近' },
    { key: '24h', label: '24小时', desc: '短期预报' },
    { key: '48h', label: '48小时', desc: '中期预报' },
    { key: '72h', label: '72小时', desc: '中期预报' },
    { key: '168h', label: '7天', desc: '延伸预报' },
    { key: '336h', label: '14天', desc: '长期预报' }
];

const models = [
    {
        name: 'GraphCast',
        icon: '🕸️',
        description: 'Google DeepMind开发的基于图神经网络的全球气象预测模型，能够捕捉复杂的气象因子关联',
        resolution: '0.25° (~25km)',
        forecastDays: 14,
        trainingData: 'ERA5 1979-2022',
        architecture: '图神经网络 (GNN)',
        trainingConfig: '256张A100流水线并行',
        performance: 92,
        hyperparameters: {
            gridNodes: '1,036,800 (720×1440)',
            meshNodes: '40,960 (128×320)',
            meshEdges: '217,170',
            grid2meshEdges: '1,357,920',
            mesh2gridEdges: '2,230,560',
            gridNodeDim: 49,
            meshNodeDim: 3,
            edgeDim: 4,
            batchSize: 2,
            epochs: 200,
            learningRate: '5e-4',
            optimizer: 'AdamW',
            weightDecay: 0.05,
            pipelineParallelSize: 8,
            chunkSize: 1
        }
    },
    {
        name: 'FourCastNet',
        icon: '⚡',
        description: 'NVIDIA开发的基于自适应傅里叶神经算子的高效气象预测模型，推理速度极快',
        resolution: '0.25° (~25km)',
        forecastDays: 14,
        trainingData: 'ERA5 1979-2022',
        architecture: '傅里叶神经算子 (AFNO)',
        trainingConfig: '96张A100数据并行',
        performance: 88,
        hyperparameters: {
            hiddenSize: 256,
            numLayers: 12,
            fnoBlocks: 4,
            fnoBias: true,
            fnoSoftshrink: 0.00,
            batchSize: 4,
            pretrainEpochs: 80,
            finetuneEpochs: 25,
            learningRate: '5e-4',
            optimizer: 'AdamW',
            weightDecay: 0.05,
            dropPath: 0.1,
            scheduler: 'CosineAnnealing'
        }
    },
    {
        name: 'Pangu-Weather',
        icon: '🐉',
        description: '华为盘古气象大模型，首次在精度上超越传统数值预报ECMWF-IFS',
        resolution: '0.25° (~25km)',
        forecastDays: 7,
        trainingData: 'ERA5 1979-2017',
        architecture: '3D Swin Transformer',
        trainingConfig: '192张V100',
        performance: 90,
        hyperparameters: {
            inputLayers: 13,
            outputLayers: 13,
            patchSize: [2, 4, 4],
            windowSize: [2, 6, 12],
            embedDim: 96,
            depths: [6, 6, 6, 6],
            numHeads: [6, 6, 6, 6],
            batchSize: 128,
            epochs: 100,
            learningRate: '1e-4',
            optimizer: 'AdamW'
        }
    },
    {
        name: 'FengWu',
        icon: '🌪️',
        description: '中国气象局与清华大学联合研发的全球气象预测模型，融合多模态数据',
        resolution: '0.25° (~25km)',
        forecastDays: 10,
        trainingData: 'ERA5 + ERA5-Land',
        architecture: 'Transformer + U-Net',
        trainingConfig: '64张A100',
        performance: 86,
        hyperparameters: {
            encoderLayers: 8,
            decoderLayers: 4,
            attentionHeads: 16,
            embedDim: 512,
            patchSize: 4,
            batchSize: 16,
            epochs: 150,
            learningRate: '3e-4',
            optimizer: 'AdamW',
            dataAugmentation: '随机裁剪+翻转'
        }
    }
];

const accuracyData = [
    {
        icon: '🌡️',
        label: '温度预测',
        bars: [
            { label: 'GraphCast', value: 92, color: '#667eea' },
            { label: 'FourCastNet', value: 88, color: '#764ba2' },
            { label: 'NWP', value: 78, color: '#999' }
        ]
    },
    {
        icon: '💨',
        label: '风场预测',
        bars: [
            { label: 'GraphCast', value: 88, color: '#667eea' },
            { label: 'FourCastNet', value: 85, color: '#764ba2' },
            { label: 'NWP', value: 72, color: '#999' }
        ]
    },
    {
        icon: '🌧️',
        label: '降水预测',
        bars: [
            { label: 'GraphCast', value: 85, color: '#667eea' },
            { label: 'FourCastNet', value: 82, color: '#764ba2' },
            { label: 'NWP', value: 70, color: '#999' }
        ]
    },
    {
        icon: '🌪️',
        label: '台风路径',
        bars: [
            { label: 'GraphCast', value: 90, color: '#667eea' },
            { label: 'FourCastNet', value: 87, color: '#764ba2' },
            { label: 'NWP', value: 75, color: '#999' }
        ]
    }
];

const features = [
    { icon: '⚡', title: '推理速度快', desc: '相比传统NWP快1000倍以上，秒级完成全球预报' },
    { icon: '🎯', title: '精度高', desc: '中期预报精度超越ECMWF-IFS，达到国际领先水平' },
    { icon: '🌍', title: '全球覆盖', desc: '0.25°分辨率全球网格，覆盖所有气象要素' },
    { icon: '📊', title: '多要素预测', desc: '温度、风场、降水、气压、湿度、云层等' },
    { icon: '🌪️', title: '极端天气', desc: '台风、暴雨、热浪等极端事件预测能力' },
    { icon: '🔮', title: '长期预测', desc: '最长14天预报时效，支持延伸期预报' },
    { icon: '🔄', title: '实时更新', desc: '支持6小时滚动更新，捕捉快速变化' },
    { icon: '📱', title: '多端适配', desc: '支持Web、移动端、API等多种访问方式' },
    { icon: '🤖', title: '持续学习', desc: '模型持续优化，预测能力不断提升' }
];

const archFlow = [
    { icon: '📡', label: '数据采集', desc: 'ERA5/ERA5-Land' },
    { icon: '🔄', label: '数据处理', desc: '质量控制+插值' },
    { icon: '🧠', label: '模型推理', desc: 'GraphCast/FourCastNet' },
    { icon: '📊', label: '产品生成', desc: '多要素预报场' }
];

const trainingData = [
    { icon: '📅', label: '时间跨度', value: '1979年1月 - 2022年12月' },
    { icon: '🌍', label: '空间范围', value: '全球 0.25° 网格' },
    { icon: '📊', label: '气象要素', value: '温度、风场、气压、湿度等13层' },
    { icon: '💾', label: '数据来源', value: 'ECMWF ERA5 再分析数据' },
    { icon: '⏰', label: '时间分辨率', value: '逐小时' },
    { icon: '📦', label: '数据格式', value: 'FFRecord 高性能格式' }
];

const urls = {
    temperature: 'https://www.high-flyer.cn/hf-earth/?layer=temperature',
    wind: 'https://www.high-flyer.cn/hf-earth/?layer=wind',
    precipitation: 'https://www.high-flyer.cn/hf-earth/?layer=precipitation',
    pressure: 'https://www.high-flyer.cn/hf-earth/?layer=pressure',
    humidity: 'https://www.high-flyer.cn/hf-earth/?layer=humidity',
    cloud: 'https://www.high-flyer.cn/hf-earth/?layer=cloud',
    ocean: 'https://www.high-flyer.cn/hf-earth/?layer=ocean',
    radiation: 'https://www.high-flyer.cn/hf-earth/?layer=radiation'
};

const currentUrl = computed(() => urls[activeLayer.value]);
const currentLayerInfo = computed(() => layers.find(l => l.key === activeLayer.value) || { label: '未知' });
const currentTimeInfo = computed(() => forecastTimes.find(t => t.key === activeTime.value) || { label: '未知' });

const toggleFullscreen = () => {
    isFullscreen.value = !isFullscreen.value;
};
</script>

<style scoped>
/* 基础变量 */
:root {
    --accent: #2d7aed;
    --accent-light: rgba(45, 122, 237, 0.12);
    --accent-text: #fff;
    --bg-surface: rgba(255, 255, 255, 0.03);
    --bg-card: rgba(255, 255, 255, 0.05);
    --border: rgba(255, 255, 255, 0.08);
    --text-primary: #f0f0f0;
    --text-secondary: #8a8a8a;
    --text-muted: #5a5a5a;
    --shadow: 0 2px 8px rgba(0, 0, 0, 0.3);
    --shadow-lg: 0 8px 24px rgba(0, 0, 0, 0.4);
}

.ai-earth-card {
    background: var(--bg-card);
    border-radius: 20px;
    padding: 24px;
    backdrop-filter: blur(12px);
    border: 1px solid var(--border);
    box-shadow: var(--shadow);
}

.earth-header {
    display: flex;
    align-items: center;
    gap: 16px;
    margin-bottom: 24px;
}

.earth-icon-wrapper {
    width: 52px;
    height: 52px;
    border-radius: 14px;
    background: var(--accent);
    display: flex;
    align-items: center;
    justify-content: center;
    box-shadow: 0 4px 12px rgba(45, 122, 237, 0.3);
}

.earth-icon {
    font-size: 28px;
    filter: brightness(1.1);
}

.earth-title {
    flex: 1;
}

.earth-title h4 {
    margin: 0;
    color: var(--text-primary);
    font-size: 18px;
    font-weight: 600;
    letter-spacing: -0.02em;
}

.earth-subtitle {
    margin: 4px 0 0;
    color: var(--text-secondary);
    font-size: 12px;
}

.earth-actions {
    display: flex;
    gap: 8px;
}

.action-btn {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 18px;
    border: none;
    border-radius: 10px;
    font-size: 13px;
    cursor: pointer;
    transition: all 0.2s;
    font-weight: 500;
}

.action-btn.primary {
    background: var(--accent);
    color: #fff;
    box-shadow: 0 2px 8px rgba(45, 122, 237, 0.3);
}

.action-btn.primary:hover {
    background: #3b8af5;
    transform: translateY(-1px);
    box-shadow: 0 4px 12px rgba(45, 122, 237, 0.4);
}

.action-btn.secondary {
    background: var(--bg-card);
    color: var(--text-primary);
    border: 1px solid var(--border);
}

.action-btn.secondary:hover {
    background: rgba(255, 255, 255, 0.1);
    border-color: rgba(255, 255, 255, 0.15);
    transform: translateY(-1px);
}

.action-btn:active {
    transform: translateY(0) scale(0.98);
}

.btn-icon {
    font-size: 16px;
}

.model-info-card {
    margin-bottom: 24px;
    padding: 20px;
    background: var(--bg-surface);
    border-radius: 16px;
    border: 1px solid var(--border);
    box-shadow: var(--shadow);
}

.model-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 16px;
}

.model-item {
    padding: 20px;
    background: var(--bg-card);
    border-radius: 14px;
    border: 1px solid var(--border);
    cursor: pointer;
    transition: all 0.2s;
}

.model-item:hover {
    background: rgba(255, 255, 255, 0.08);
    border-color: rgba(255, 255, 255, 0.12);
    transform: translateY(-2px);
    box-shadow: var(--shadow-lg);
}

.model-item.model-active {
    background: var(--accent-light);
    border-color: rgba(45, 122, 237, 0.3);
    box-shadow: 0 4px 16px rgba(45, 122, 237, 0.2);
}

.model-header {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 12px;
}

.model-icon {
    font-size: 24px;
}

.model-name {
    color: var(--text-primary);
    font-size: 16px;
    font-weight: 600;
    letter-spacing: -0.01em;
}

.model-desc {
    color: var(--text-secondary);
    font-size: 12px;
    margin: 0 0 14px;
    line-height: 1.6;
}

.model-stats {
    display: flex;
    gap: 20px;
    margin-bottom: 14px;
}

.stat {
    display: flex;
    flex-direction: column;
    gap: 4px;
}

.stat-label {
    color: var(--text-muted);
    font-size: 10px;
    font-weight: 500;
    text-transform: uppercase;
    letter-spacing: 0.04em;
}

.stat-value {
    color: var(--text-primary);
    font-size: 13px;
    font-weight: 500;
    font-variant-numeric: tabular-nums;
}

.model-arch {
    margin-bottom: 14px;
    padding: 10px 12px;
    background: var(--accent-light);
    border-radius: 8px;
    border: 1px solid rgba(45, 122, 237, 0.2);
}

.arch-label {
    color: var(--accent);
    font-size: 10px;
    font-weight: 600;
    text-transform: uppercase;
    letter-spacing: 0.04em;
}

.arch-value {
    color: var(--text-primary);
    font-size: 12px;
    font-weight: 500;
    margin-left: 8px;
}

.model-training {
    margin-bottom: 14px;
    padding: 10px 12px;
    background: rgba(255, 193, 7, 0.08);
    border-radius: 8px;
    border: 1px solid rgba(255, 193, 7, 0.15);
}

.train-label {
    color: #f0a030;
    font-size: 10px;
    font-weight: 600;
    text-transform: uppercase;
    letter-spacing: 0.04em;
}

.train-value {
    color: var(--text-primary);
    font-size: 12px;
    font-weight: 500;
    margin-left: 8px;
}

.model-hyperparams {
    margin-bottom: 14px;
    padding: 14px;
    background: rgba(76, 175, 80, 0.08);
    border-radius: 8px;
    border: 1px solid rgba(76, 175, 80, 0.15);
}

.hyperparams-title {
    color: #4caf50;
    font-size: 11px;
    font-weight: 600;
    margin-bottom: 10px;
    text-transform: uppercase;
    letter-spacing: 0.04em;
}

.hyperparams-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 8px;
}

.hyperparam-item {
    display: flex;
    justify-content: space-between;
    padding: 6px 10px;
    background: var(--bg-card);
    border-radius: 6px;
    border: 1px solid var(--border);
}

.hyperparam-key {
    color: var(--text-secondary);
    font-size: 10px;
    font-weight: 500;
}

.hyperparam-value {
    color: var(--text-primary);
    font-size: 10px;
    font-weight: 600;
    font-variant-numeric: tabular-nums;
}

.model-performance {
    display: flex;
    align-items: center;
    gap: 10px;
}

.perf-label {
    color: var(--text-muted);
    font-size: 10px;
    font-weight: 500;
    text-transform: uppercase;
    letter-spacing: 0.04em;
    min-width: 50px;
}

.perf-bar {
    flex: 1;
    height: 6px;
    background: rgba(255, 255, 255, 0.1);
    border-radius: 3px;
    overflow: hidden;
}

.perf-fill {
    height: 100%;
    background: var(--accent);
    border-radius: 3px;
    transition: width 0.5s ease;
}

.perf-value {
    color: var(--text-primary);
    font-size: 12px;
    font-weight: 600;
    min-width: 35px;
    text-align: right;
    font-variant-numeric: tabular-nums;
}

.earth-layers {
    margin-bottom: 16px;
}

.layer-tabs {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
}

.layer-tab {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 10px 16px;
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: 10px;
    color: var(--text-secondary);
    cursor: pointer;
    transition: all 0.2s;
    font-size: 13px;
}

.layer-tab.active {
    background: var(--accent);
    color: #fff;
    border-color: transparent;
    box-shadow: 0 4px 12px rgba(45, 122, 237, 0.3);
}

.layer-tab:hover:not(.active) {
    background: rgba(255, 255, 255, 0.1);
    border-color: rgba(255, 255, 255, 0.15);
    color: var(--text-primary);
}

.layer-tab:active {
    transform: scale(0.98);
}

.layer-icon {
    font-size: 16px;
}

.layer-label {
    font-weight: 500;
}

.time-selector {
    margin-bottom: 16px;
}

.time-tabs {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
}

.time-tab {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4px;
    padding: 12px 18px;
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: 10px;
    cursor: pointer;
    transition: all 0.2s;
}

.time-tab.active {
    background: var(--accent-light);
    border-color: rgba(45, 122, 237, 0.3);
    box-shadow: 0 2px 8px rgba(45, 122, 237, 0.2);
}

.time-tab:hover:not(.active) {
    background: rgba(255, 255, 255, 0.1);
    border-color: rgba(255, 255, 255, 0.15);
}

.time-tab:active {
    transform: scale(0.98);
}

.time-label {
    color: var(--text-primary);
    font-size: 13px;
    font-weight: 600;
}

.time-desc {
    color: var(--text-muted);
    font-size: 10px;
    font-weight: 500;
}

.earth-wrapper {
    width: 100%;
    margin-bottom: 24px;
}

.earth-container {
    position: relative;
    width: 100%;
    height: 700px;
    border-radius: 16px;
    overflow: hidden;
    border: 1px solid var(--border);
    box-shadow: var(--shadow-lg);
}

.earth-container.fullscreen {
    position: fixed;
    top: 50%;
    left: 50%;
    transform: translate(-50%, -50%);
    width: 100vw;
    height: 100vh;
    z-index: 9999;
    border-radius: 0;
    border: none;
}

.earth-iframe {
    width: 100%;
    height: 100%;
    border: none;
    overflow: hidden;
}

.fullscreen .earth-iframe {
    width: 100vw;
    height: 100vh;
}

.iframe-loading,
.iframe-error {
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    bottom: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    background: rgba(15, 20, 30, 0.95);
    border-radius: 16px;
    gap: 16px;
}

.iframe-loading .loading-spinner {
    width: 40px;
    height: 40px;
    border: 3px solid rgba(45, 122, 237, 0.2);
    border-top-color: var(--accent);
    border-radius: 50%;
    animation: spin 1s linear infinite;
}

.iframe-loading span {
    color: var(--text-secondary);
    font-size: 14px;
}

.iframe-error .error-icon {
    font-size: 48px;
}

.iframe-error p {
    color: var(--text-primary);
    font-size: 16px;
    margin: 0;
    font-weight: 500;
}

.iframe-error .error-hint {
    color: var(--text-secondary);
    font-size: 13px;
}

.iframe-error .retry-btn {
    margin-top: 12px;
    padding: 10px 24px;
    background: var(--accent);
    border: none;
    border-radius: 8px;
    color: #fff;
    font-size: 14px;
    cursor: pointer;
    transition: all 0.2s;
    font-weight: 500;
}

.iframe-error .retry-btn:hover {
    background: #3b8af5;
    transform: translateY(-2px);
    box-shadow: 0 4px 12px rgba(45, 122, 237, 0.3);
}

@keyframes spin {
    to {
        transform: rotate(360deg);
    }
}

.exit-fullscreen-btn {
    position: absolute;
    top: 16px;
    right: 16px;
    padding: 10px 20px;
    background: rgba(0, 0, 0, 0.7);
    border: 1px solid rgba(255, 255, 255, 0.3);
    border-radius: 8px;
    color: #fff;
    font-size: 14px;
    font-weight: 500;
    cursor: pointer;
    z-index: 10001;
    transition: all 0.2s;
    backdrop-filter: blur(8px);
}

.exit-fullscreen-btn:hover {
    background: rgba(0, 0, 0, 0.85);
    border-color: rgba(255, 255, 255, 0.5);
    transform: translateY(-1px);
}

.earth-meta {
    position: absolute;
    bottom: 12px;
    left: 12px;
    display: flex;
    gap: 8px;
}

.meta-item {
    padding: 4px 10px;
    background: rgba(0, 0, 0, 0.6);
    border-radius: 6px;
    color: #fff;
    font-size: 11px;
    font-weight: 500;
    backdrop-filter: blur(4px);
}

.accuracy-info {
    margin-bottom: 16px;
    padding: 16px;
    background: var(--bg-surface);
    border-radius: 12px;
    border: 1px solid var(--border);
    box-shadow: var(--shadow);
}

.accuracy-info h5 {
    margin: 0 0 16px;
    color: var(--text-primary);
    font-size: 15px;
    font-weight: 600;
    letter-spacing: -0.01em;
}

.accuracy-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 16px;
}

.accuracy-item {
    padding: 18px;
    background: var(--bg-card);
    border-radius: 12px;
    border: 1px solid var(--border);
    transition: all 0.2s;
}

.accuracy-item:hover {
    background: rgba(255, 255, 255, 0.08);
    border-color: rgba(255, 255, 255, 0.12);
    transform: translateY(-1px);
}

.accuracy-header {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 16px;
}

.accuracy-icon {
    font-size: 20px;
}

.accuracy-label {
    color: var(--text-primary);
    font-size: 14px;
    font-weight: 600;
}

.accuracy-bars {
    display: flex;
    flex-direction: column;
    gap: 10px;
}

.accuracy-bar-item {
    display: flex;
    align-items: center;
    gap: 10px;
}

.bar-label {
    color: var(--text-secondary);
    font-size: 11px;
    min-width: 70px;
    font-weight: 500;
}

.bar-track {
    flex: 1;
    height: 8px;
    background: rgba(255, 255, 255, 0.1);
    border-radius: 4px;
    overflow: hidden;
}

.bar-fill {
    height: 100%;
    border-radius: 4px;
    transition: width 0.5s ease;
}

.bar-value {
    color: var(--text-primary);
    font-size: 12px;
    font-weight: 600;
    min-width: 35px;
    text-align: right;
    font-variant-numeric: tabular-nums;
}

/* 模型概览信息 - 紧凑布局 */
.model-overview {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 12px;
    margin-bottom: 16px;
}

.overview-section {
    padding: 12px;
    background: var(--bg-surface);
    border-radius: 10px;
    border: 1px solid var(--border);
}

.overview-section h5 {
    margin: 0 0 12px;
    color: var(--text-primary);
    font-size: 13px;
    font-weight: 600;
    letter-spacing: -0.01em;
}

.features-compact {
    display: flex;
    flex-direction: column;
    gap: 6px;
}

.feature-row {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 4px 0;
}

.feature-row .feature-icon {
    font-size: 16px;
    width: 20px;
    text-align: center;
}

.feature-row .feature-title {
    color: var(--text-primary);
    font-size: 12px;
    font-weight: 500;
}

.arch-compact {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
}

.arch-step {
    padding: 4px 8px;
    background: var(--bg-card);
    border-radius: 6px;
    border: 1px solid var(--border);
    color: var(--text-primary);
    font-size: 11px;
    font-weight: 500;
}

.data-compact {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
}

.data-tag {
    padding: 4px 8px;
    background: var(--bg-card);
    border-radius: 6px;
    border: 1px solid var(--border);
    color: var(--text-secondary);
    font-size: 11px;
    line-height: 1.4;
}

.data-source {
    text-align: center;
    padding: 12px;
    background: var(--bg-surface);
    border-radius: 10px;
    border: 1px solid var(--border);
}

.source-label {
    color: var(--text-muted);
    font-size: 12px;
}

.source-link {
    color: var(--accent);
    font-size: 12px;
    text-decoration: none;
    margin: 0 8px;
    transition: color 0.2s;
}

.source-link:hover {
    color: #5a9be6;
    text-decoration: underline;
}

.source-divider {
    color: var(--text-muted);
    font-size: 12px;
}

@media (max-width: 768px) {
    .model-grid {
        grid-template-columns: 1fr;
    }

    .accuracy-grid {
        grid-template-columns: 1fr;
    }

    .features-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .data-grid {
        grid-template-columns: repeat(2, 1fr);
    }

    .arch-flow {
        flex-direction: column;
    }

    .arch-arrow {
        transform: rotate(90deg);
    }

    .earth-container {
        height: 350px;
    }

    .earth-header {
        flex-direction: column;
        align-items: flex-start;
        gap: 12px;
    }

    .earth-actions {
        width: 100%;
    }

    .action-btn {
        flex: 1;
    }

    .model-stats {
        flex-wrap: wrap;
        gap: 12px;
    }
}

/* 暗色滚动条样式 */
* {
    scrollbar-width: thin;
    scrollbar-color: rgba(255, 255, 255, 0.3) transparent;
}

*::-webkit-scrollbar {
    width: 8px;
    height: 8px;
}

*::-webkit-scrollbar-track {
    background: transparent;
}

*::-webkit-scrollbar-thumb {
    background: rgba(255, 255, 255, 0.3);
    border-radius: 4px;
}

*::-webkit-scrollbar-thumb:hover {
    background: rgba(255, 255, 255, 0.5);
}

/* 全屏模式滚动条 */
.fullscreen *::-webkit-scrollbar {
    width: 10px;
    height: 10px;
}

.fullscreen *::-webkit-scrollbar-thumb {
    background: rgba(255, 255, 255, 0.4);
}
</style>
