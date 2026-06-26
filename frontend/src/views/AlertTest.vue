<!-- eslint-disable vue/multi-word-component-names -->
<template>
    <div class="test-panel">
        <div class="test-header">
            <h3>预警测试中心</h3>
            <p>模拟发送预警，测试预警监测与通知功能</p>
        </div>

        <div class="test-content">
            <!-- 第一列：批量用户区域配置 -->
            <div class="test-batch">
                <el-card class="batch-card">
                    <template #header>
                        <div class="card-header">
                            <span>批量用户区域配置</span>
                            <div>
                                <el-button size="small" @click="viewAllSubscriptions">
                                    <el-icon>
                                        <View />
                                    </el-icon> 查看全部
                                </el-button>
                                <el-button type="primary" size="small" @click="openBatchDialog">
                                    <el-icon>
                                        <Plus />
                                    </el-icon> 批量配置
                                </el-button>
                            </div>
                        </div>
                    </template>

                    <div class="batch-hint">
                        <el-icon>
                            <InfoFilled />
                        </el-icon>
                        <span>选择用户并为其配置监测区域，便于批量测试预警通知功能</span>
                    </div>

                    <div class="user-list" v-if="batchUsers.length">
                        <div v-for="(user, index) in batchUsers" :key="index" class="user-item">
                            <div class="user-info">
                                <el-avatar :size="32" :src="user.avatar">
                                    {{ user.nickname ? user.nickname[0] : 'U' }}
                                </el-avatar>
                                <div class="user-detail">
                                    <span class="user-name">{{ user.nickname || user.email }}</span>
                                    <span class="user-email">{{ user.email }}</span>
                                </div>
                            </div>
                            <div class="user-actions">
                                <el-button size="small" type="primary" link @click="toggleUserRegions(index)">
                                    <el-icon>
                                        <View />
                                    </el-icon>
                                    {{ user.showRegions ? '隐藏' : '查看' }}
                                </el-button>
                                <el-button text size="small" type="danger" @click="removeBatchUser(index)">
                                    <el-icon>
                                        <Delete />
                                    </el-icon>
                                </el-button>
                            </div>
                        </div>
                        <!-- 展开的区域列表 -->
                        <div v-for="(user, index) in batchUsers" :key="'regions-' + index">
                            <div v-if="user.showRegions" class="user-regions-panel">
                                <div class="regions-header">
                                    <span>{{ user.nickname || user.email }} 的监测区域</span>
                                    <el-button size="small" type="primary" @click="addRegionToUser(index)">
                                        <el-icon>
                                            <Plus />
                                        </el-icon> 添加区域
                                    </el-button>
                                </div>
                                <div class="regions-list">
                                    <el-tag v-for="region in user.regions" :key="region" size="small" closable
                                        @close="removeUserRegion(index, region)">
                                        {{ region }}
                                    </el-tag>
                                    <span v-if="!user.regions || user.regions.length === 0" class="no-regions">
                                        暂未配置监测区域
                                    </span>
                                </div>
                            </div>
                        </div>
                    </div>
                    <el-empty v-else description="暂未配置用户" :image-size="60" />
                </el-card>
            </div>

            <!-- 第二列：预警配置 -->
            <div class="test-config">
                <el-card class="config-card">
                    <template #header>
                        <div class="card-header">
                            <span>预警配置</span>
                        </div>
                    </template>

                    <el-form :model="alertForm" label-width="100px" size="small" class="centered-form">
                        <el-form-item label="监测区域">
                            <el-input v-model="searchKeyword" placeholder="输入城市名搜索" @keyup.enter="searchCity" clearable>
                                <template #append>
                                    <el-button @click="searchCity" :loading="searchLoading">
                                        <el-icon>
                                            <Search />
                                        </el-icon>
                                    </el-button>
                                </template>
                            </el-input>
                            <!-- 搜索结果 -->
                            <div class="search-results" v-if="searchResults.length">
                                <div v-for="item in searchResults" :key="item.id" class="search-item"
                                    @click="selectCity(item)">
                                    <span class="city-name">{{ item.name }}</span>
                                    <span class="city-loc">{{ item.adm1 }} {{ item.adm2 }}</span>
                                </div>
                            </div>
                            <!-- 已选城市 -->
                            <div v-if="selectedCity" class="selected-city">
                                <el-tag closable @close="selectedCity = null">{{ selectedCity.adm1 ? selectedCity.adm1 +
                                    ' ' : ''
                                }}{{ selectedCity.name }}</el-tag>
                            </div>
                        </el-form-item>

                        <el-form-item label="预警类型">
                            <el-select v-model="alertForm.alertType" placeholder="选择类型" style="width:100%">
                                <el-option-group label="天气预警">
                                    <el-option label="官方预警（自动检测）" value="WEATHER_ALERT" />
                                </el-option-group>
                                <el-option-group label="温度监测">
                                    <el-option label="高温预警" value="HIGH_TEMP" />
                                    <el-option label="低温预警" value="LOW_TEMP" />
                                </el-option-group>
                                <el-option-group label="降水监测">
                                    <el-option label="暴雨预警" value="HEAVY_RAIN" />
                                    <el-option label="暴雪预警" value="HEAVY_SNOW" />
                                </el-option-group>
                                <el-option-group label="风力监测">
                                    <el-option label="大风预警" value="STRONG_WIND" />
                                    <el-option label="台风预警" value="TYPHOON" />
                                </el-option-group>
                                <el-option-group label="空气质量">
                                    <el-option label="空气污染预警" value="AIR_POLLUTION" />
                                </el-option-group>
                                <el-option-group label="其他">
                                    <el-option label="雷电预警" value="LIGHTNING" />
                                    <el-option label="大雾预警" value="FOG" />
                                    <el-option label="道路结冰预警" value="ICE" />
                                </el-option-group>
                            </el-select>
                        </el-form-item>

                        <el-form-item label="预警等级">
                            <el-radio-group v-model="alertForm.level">
                                <el-radio-button label="BLUE">蓝色</el-radio-button>
                                <el-radio-button label="YELLOW">黄色</el-radio-button>
                                <el-radio-button label="ORANGE">橙色</el-radio-button>
                                <el-radio-button label="RED">红色</el-radio-button>
                            </el-radio-group>
                        </el-form-item>

                        <el-form-item label="预警标题">
                            <el-input v-model="alertForm.title" placeholder="如：高温红色预警" />
                        </el-form-item>

                        <el-form-item label="预警内容">
                            <el-input v-model="alertForm.content" type="textarea" :rows="4" placeholder="详细描述预警信息..." />
                        </el-form-item>

                        <el-form-item label="模拟数值">
                            <el-input-number v-model="alertForm.value" :min="0" :max="999" style="width:100%" />
                            <div class="form-tip">如温度、风速、降雨量等</div>
                        </el-form-item>

                        <el-form-item>
                            <div style="display:flex;gap:8px">
                                <el-button type="warning" @click="sendTestAlert(false)" :loading="sending"
                                    style="flex:1">
                                    <el-icon>
                                        <Warning />
                                    </el-icon> 模拟测试
                                </el-button>
                                <el-button type="danger" @click="sendTestAlert(true)" :loading="sending" style="flex:1">
                                    <el-icon>
                                        <Monitor />
                                    </el-icon> 真实监测
                                </el-button>
                            </div>
                            <div class="form-tip">模拟测试：仅记录日志；真实监测：调用API检测并发送邮件</div>
                        </el-form-item>
                    </el-form>
                </el-card>
            </div>

            <!-- 第三列：预警记录 -->
            <div class="test-records">
                <el-card class="records-card">
                    <template #header>
                        <div class="card-header">
                            <span>测试记录</span>
                            <el-button text size="small" @click="clearRecords">清空</el-button>
                        </div>
                    </template>

                    <div class="records-list" v-if="records.length">
                        <div v-for="(record, index) in records" :key="index" class="record-item">
                            <div class="record-header">
                                <el-tag :type="getLevelType(record.level)" size="small">
                                    {{ getLevelName(record.level) }}
                                </el-tag>
                                <span class="record-type">{{ getTypeName(record.alertType) }}</span>
                                <span class="record-time">{{ record.time }}</span>
                            </div>
                            <div class="record-title">{{ record.title }}</div>
                            <div class="record-content">{{ record.content }}</div>
                            <div class="record-region">
                                <el-icon>
                                    <Location />
                                </el-icon> {{ record.regionName }}
                            </div>
                        </div>
                    </div>
                    <el-empty v-else description="暂无测试记录" />
                </el-card>
            </div>
        </div>

        <!-- 批量配置弹窗 -->
        <el-dialog v-model="showBatchDialog" title="批量配置用户区域" width="800px">
            <div class="batch-dialog-content">
                <!-- 第一步：配置区域（放在前面，因为用户列表较长） -->
                <div class="batch-section">
                    <h4><el-icon>
                            <Location />
                        </el-icon> 选择监测区域</h4>
                    <el-input v-model="batchRegionSearch" placeholder="输入城市名搜索" @keyup.enter="searchBatchRegion"
                        clearable>
                        <template #append>
                            <el-button @click="searchBatchRegion" :loading="batchSearchLoading">
                                <el-icon>
                                    <Search />
                                </el-icon>
                            </el-button>
                        </template>
                    </el-input>
                    <div class="batch-search-results" v-if="batchSearchResults.length">
                        <div v-for="item in batchSearchResults" :key="item.id" class="batch-search-item"
                            @click="selectBatchRegion(item)">
                            <span class="batch-city-name">{{ item.name }}</span>
                            <span class="batch-city-loc">{{ item.adm1 }} {{ item.adm2 }}</span>
                        </div>
                    </div>
                    <div class="selected-regions" v-if="batchSelectedRegions.length">
                        <el-tag v-for="(region, idx) in batchSelectedRegions" :key="idx" closable type="primary"
                            @close="batchSelectedRegions.splice(idx, 1)">
                            {{ region.province ? region.province + ' ' : '' }}{{ region.name }}
                        </el-tag>
                    </div>
                </div>

                <!-- 第二步：订阅配置 -->
                <div class="batch-section">
                    <h4><el-icon>
                            <Setting />
                        </el-icon> 订阅配置</h4>
                    <el-form :model="batchSubForm" label-position="top" size="small" class="batch-sub-form">
                        <el-form-item label="订阅名称">
                            <el-input v-model="batchSubForm.name" placeholder="如：北京地震预警" />
                        </el-form-item>
                        <el-form-item label="监测类型">
                            <el-select v-model="batchSubForm.alertType" style="width: 100%">
                                <el-option-group label="天气预警">
                                    <el-option label="官方预警（自动检测）" value="WEATHER_ALERT" />
                                </el-option-group>
                                <el-option-group label="温度监测">
                                    <el-option label="高温预警" value="HIGH_TEMP" />
                                    <el-option label="低温预警" value="LOW_TEMP" />
                                </el-option-group>
                                <el-option-group label="降水监测">
                                    <el-option label="暴雨预警" value="HEAVY_RAIN" />
                                    <el-option label="暴雪预警" value="HEAVY_SNOW" />
                                </el-option-group>
                                <el-option-group label="风力监测">
                                    <el-option label="大风预警" value="STRONG_WIND" />
                                    <el-option label="台风预警" value="TYPHOON" />
                                </el-option-group>
                                <el-option-group label="空气质量">
                                    <el-option label="空气污染预警" value="AIR_POLLUTION" />
                                </el-option-group>
                                <el-option-group label="其他">
                                    <el-option label="雷电预警" value="LIGHTNING" />
                                    <el-option label="大雾预警" value="FOG" />
                                    <el-option label="道路结冰预警" value="ICE" />
                                </el-option-group>
                            </el-select>
                        </el-form-item>
                        <el-form-item label="预警等级">
                            <el-select v-model="batchSubForm.severityThreshold" style="width: 100%">
                                <el-option label="红色" value="RED" />
                                <el-option label="橙色" value="ORANGE" />
                                <el-option label="黄色" value="YELLOW" />
                                <el-option label="蓝色" value="BLUE" />
                            </el-select>
                        </el-form-item>
                        <el-form-item label="邮件通知">
                            <div style="display: flex; align-items: center;">
                                <el-switch v-model="batchSubForm.emailNotify" />
                                <span style="font-size: 12px; color: rgba(255, 255, 255, 0.4); margin-left: 12px;">
                                    预警触发时发送邮件到注册邮箱
                                </span>
                            </div>
                        </el-form-item>
                    </el-form>
                </div>

                <!-- 第三步：选择用户（放在后面，列表较长） -->
                <div class="batch-section">
                    <h4>
                        <el-icon>
                            <User />
                        </el-icon> 选择用户
                        <span class="selected-count" v-if="selectedUserIds.length">已选 {{ selectedUserIds.length }}
                            个</span>
                    </h4>
                    <el-input v-model="userSearchKeyword" placeholder="搜索用户邮箱或昵称" clearable style="margin-bottom: 12px">
                        <template #append>
                            <el-button @click="searchUsers">
                                <el-icon>
                                    <Search />
                                </el-icon>
                            </el-button>
                        </template>
                    </el-input>
                    <div class="user-table-wrapper">
                        <el-table :data="filteredAvailableUsers" size="small" class="batch-user-table"
                            @selection-change="handleSelectionChange" max-height="300">
                            <el-table-column type="selection" width="45" />
                            <el-table-column label="头像" width="60">
                                <template #default="{ row }">
                                    <el-avatar :size="32" :src="getAvatarUrl(row.avatar)">
                                        {{ row.username ? row.username[0] : 'U' }}
                                    </el-avatar>
                                </template>
                            </el-table-column>
                            <el-table-column prop="username" label="昵称" min-width="100" />
                            <el-table-column label="邮箱" min-width="180">
                                <template #default="{ row }">
                                    <span style="font-size:12px;color:#909399">{{ row.email }}</span>
                                </template>
                            </el-table-column>
                            <el-table-column label="角色" width="100">
                                <template #default="{ row }">
                                    <el-tag :type="getRoleTagType(row.role)" size="small">
                                        {{ getRoleLabel(row.role) }}
                                    </el-tag>
                                </template>
                            </el-table-column>
                        </el-table>
                    </div>
                </div>
            </div>
            <template #footer>
                <el-button @click="showBatchDialog = false">取消</el-button>
                <el-button type="primary" @click="applyBatchConfig" :loading="batchApplyLoading">
                    应用配置
                </el-button>
            </template>
        </el-dialog>

        <!-- 查看所有订阅弹窗 -->
        <el-dialog v-model="showAllSubsDialog" title="所有用户订阅" width="800px" destroy-on-close>
            <div v-loading="allSubsLoading" class="all-subs-container">
                <div v-if="groupedSubscriptions.length">
                    <div v-for="(group, gIdx) in groupedSubscriptions" :key="gIdx" class="sub-user-group">
                        <div class="sub-user-header">
                            <div class="sub-user-info">
                                <el-avatar :size="28">{{ group.userName ? group.userName[0] : 'U' }}</el-avatar>
                                <span class="sub-user-name">{{ group.userName }}</span>
                                <span class="sub-user-email">{{ group.userEmail }}</span>
                                <el-tag size="small" type="info">{{ group.subscriptions.length }} 个订阅</el-tag>
                            </div>
                            <el-button size="small" type="primary" link @click="toggleSubGroup(gIdx)">
                                <el-icon>
                                    <View />
                                </el-icon>
                                {{ group.show ? '隐藏' : '查看' }}
                            </el-button>
                        </div>
                        <div v-if="group.show" class="sub-user-detail">
                            <div v-for="(sub, sIdx) in group.subscriptions" :key="sIdx" class="sub-item">
                                <div class="sub-item-row">
                                    <span class="sub-label">订阅名称：</span>
                                    <span>{{ sub.name }}</span>
                                </div>
                                <div class="sub-item-row">
                                    <span class="sub-label">监测城市：</span>
                                    <span>{{ sub.province ? sub.province + ' ' : '' }}{{ sub.cityName || '-' }}</span>
                                </div>
                                <div class="sub-item-row">
                                    <span class="sub-label">监测类型：</span>
                                    <span>{{ getTypeName(sub.alertType) }}</span>
                                </div>
                                <div class="sub-item-row">
                                    <span class="sub-label">预警等级：</span>
                                    <el-tag :type="getLevelType(sub.severityThreshold)" size="small">
                                        {{ getLevelName(sub.severityThreshold) }}
                                    </el-tag>
                                </div>
                                <div class="sub-item-row">
                                    <span class="sub-label">状态：</span>
                                    <el-tag :type="sub.enabled ? 'success' : 'info'" size="small">
                                        {{ sub.enabled ? '启用' : '禁用' }}
                                    </el-tag>
                                    <span style="margin-left:12px">邮件通知：{{ sub.emailNotify ? '是' : '否' }}</span>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
                <el-empty v-else-if="!allSubsLoading" description="暂无订阅数据" />
            </div>
            <template #footer>
                <el-button @click="showAllSubsDialog = false">关闭</el-button>
                <el-button type="primary" @click="viewAllSubscriptions">刷新</el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted } from 'vue'
import { Warning, Location, Search, Plus, InfoFilled, Monitor, User, Setting, View, Delete } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const sending = ref(false)
const records = ref([])
const searchKeyword = ref('')
const searchLoading = ref(false)
const searchResults = ref([])
const selectedCity = ref(null)

// 批量用户区域配置
const showBatchDialog = ref(false)
const batchUsers = ref([])
const userSearchKeyword = ref('')
const selectedUserIds = ref([])
const availableUsers = ref([])
const batchRegionSearch = ref('')
const batchSearchLoading = ref(false)
const batchSearchResults = ref([])
const batchSelectedRegions = ref([])
const batchApplyLoading = ref(false)

// 批量订阅配置表单
const batchSubForm = ref({
    name: '',
    alertType: 'WEATHER_ALERT',
    severityThreshold: 'ORANGE',
    emailNotify: true
})

const alertForm = ref({
    alertType: 'HIGH_TEMP',
    level: 'YELLOW',
    title: '',
    content: '',
    value: 35
})

// 搜索城市
const searchCity = async () => {
    if (!searchKeyword.value.trim()) return
    searchLoading.value = true
    try {
        const res = await request.get('/v1/weather/geo/city', {
            params: { location: searchKeyword.value, number: 10 }
        })
        if (res.data && res.data.location) {
            searchResults.value = res.data.location
        } else {
            searchResults.value = []
            ElMessage.warning('未找到相关城市')
        }
    } catch {
        ElMessage.error('搜索失败')
    } finally {
        searchLoading.value = false
    }
}

// 选择城市
const selectCity = (city) => {
    selectedCity.value = {
        id: city.id,
        name: city.name,
        lat: parseFloat(city.lat),
        lon: parseFloat(city.lon),
        adm1: city.adm1,
        adm2: city.adm2
    }
    searchResults.value = []
    searchKeyword.value = ''
}

// 发送测试预警
const sendTestAlert = async (isRealTest = false) => {
    if (!selectedCity.value) {
        ElMessage.warning('请先搜索并选择监测区域')
        return
    }
    if (!isRealTest && !alertForm.value.title) {
        ElMessage.warning('请输入预警标题')
        return
    }

    sending.value = true
    try {
        const payload = {
            ...alertForm.value,
            regionName: selectedCity.value.name,
            province: selectedCity.value.adm1 || '',
            adm2: selectedCity.value.adm2 || '',
            lat: selectedCity.value.lat,
            lon: selectedCity.value.lon,
            isRealTest: isRealTest
        }

        // 调试日志
        console.log('[AlertTest] selectedCity:', JSON.stringify(selectedCity.value))
        console.log('[AlertTest] payload:', JSON.stringify(payload))

        const res = await request.post('/v1/alerts/test', payload)

        // 添加到本地记录
        records.value.unshift({
            ...payload,
            result: res.data,
            time: new Date().toLocaleTimeString()
        })

        if (isRealTest) {
            if (res.data && res.data.triggered) {
                ElMessage.success('预警已触发，邮件通知已发送')
            } else {
                ElMessage.info(res.data?.message || '当前未触发预警')
            }
        } else {
            ElMessage.success('模拟预警已发送')
        }
    } catch (e) {
        ElMessage.error('发送失败: ' + (e.message || '未知错误'))
    } finally {
        sending.value = false
    }
}

// 清空记录
const clearRecords = () => {
    records.value = []
}

// 获取等级类型
const getLevelType = (level) => {
    const map = { BLUE: 'info', YELLOW: 'warning', ORANGE: '', RED: 'danger' }
    return map[level] || 'info'
}

// 获取等级名称
const getLevelName = (level) => {
    const map = { BLUE: '蓝色', YELLOW: '黄色', ORANGE: '橙色', RED: '红色' }
    return map[level] || level
}

// 获取类型名称
const getTypeName = (type) => {
    const map = {
        WEATHER_ALERT: '官方预警',
        HIGH_TEMP: '高温', LOW_TEMP: '低温',
        HEAVY_RAIN: '暴雨', HEAVY_SNOW: '暴雪',
        STRONG_WIND: '大风', TYPHOON: '台风',
        AIR_POLLUTION: '空气污染',
        LIGHTNING: '雷电', FOG: '大雾', ICE: '道路结冰'
    }
    return map[type] || type
}

// 过滤后的可用用户列表（根据搜索关键词和角色权限）
const filteredAvailableUsers = computed(() => {
    let users = availableUsers.value
    // 权限控制：普通管理员只能看到CLIENT用户
    if (!userStore.isSuperAdmin) {
        users = users.filter(u => u.role === 'CLIENT')
    }
    // 搜索过滤
    if (userSearchKeyword.value) {
        const keyword = userSearchKeyword.value.toLowerCase()
        users = users.filter(u =>
            (u.username && u.username.toLowerCase().includes(keyword)) ||
            (u.email && u.email.toLowerCase().includes(keyword))
        )
    }
    return users
})

// 获取头像URL
const getAvatarUrl = (avatar) => {
    if (!avatar) return ''
    if (avatar.startsWith('http')) return avatar
    return avatar.startsWith('/') ? avatar : '/' + avatar
}

// 角色标签类型
const getRoleTagType = (role) => {
    switch (role) {
        case 'SUPER_ADMIN': return 'danger'
        case 'ADMIN': return 'warning'
        default: return 'info'
    }
}

// 角色显示文本
const getRoleLabel = (role) => {
    switch (role) {
        case 'SUPER_ADMIN': return '超级管理员'
        case 'ADMIN': return '管理员'
        default: return '用户'
    }
}

// 表格选择变化
const handleSelectionChange = (selection) => {
    selectedUserIds.value = selection.map(u => u.id)
}

// 搜索用户
const searchUsers = async () => {
    try {
        const res = await request.get('/user/list')
        if (res && res.code === 200 && res.data) {
            availableUsers.value = res.data
        }
    } catch {
        ElMessage.error('搜索用户失败')
    }
}

// 搜索批量区域
const searchBatchRegion = async () => {
    if (!batchRegionSearch.value.trim()) return
    batchSearchLoading.value = true
    try {
        const res = await request.get('/v1/weather/geo/city', {
            params: { location: batchRegionSearch.value, number: 10 }
        })
        if (res.data && res.data.location) {
            batchSearchResults.value = res.data.location
        } else {
            batchSearchResults.value = []
        }
    } catch {
        ElMessage.error('搜索失败')
    } finally {
        batchSearchLoading.value = false
    }
}

// 选择批量区域
const selectBatchRegion = (city) => {
    const exists = batchSelectedRegions.value.find(r => r.id === city.id)
    if (!exists) {
        batchSelectedRegions.value.push({
            id: city.id,
            name: city.name,
            lat: parseFloat(city.lat),
            lon: parseFloat(city.lon),
            province: city.adm1 || '',
            adm2: city.adm2 || ''
        })
    }
    batchSearchResults.value = []
    batchRegionSearch.value = ''
}

// 应用批量配置
const applyBatchConfig = async () => {
    if (!selectedUserIds.value.length) {
        ElMessage.warning('请选择用户')
        return
    }
    if (!batchSelectedRegions.value.length) {
        ElMessage.warning('请选择区域')
        return
    }
    batchApplyLoading.value = true
    try {
        // 为每个选中的区域创建订阅
        let totalCreated = 0
        let allDetails = []
        for (const region of batchSelectedRegions.value) {
            const payload = {
                userIds: selectedUserIds.value,
                name: batchSubForm.value.name || `${region.name}预警监测`,
                alertType: batchSubForm.value.alertType,
                severityThreshold: batchSubForm.value.severityThreshold,
                emailNotify: batchSubForm.value.emailNotify,
                cityName: region.name,
                province: region.province || '',
                adm2: region.adm2 || '',
                latitude: region.lat,
                longitude: region.lon
            }
            console.log('批量创建订阅请求:', payload)
            const res = await request.post('/v1/alert-subscriptions/batch', payload)
            console.log('批量创建订阅响应:', res)
            // request 拦截器已解包 response.data，res 即为 Result 对象
            if (res && res.code === 200 && res.data) {
                // 新的返回格式: { created: number, details: [...] }
                if (typeof res.data === 'object' && res.data.created !== undefined) {
                    totalCreated += res.data.created
                    if (res.data.details) {
                        allDetails = allDetails.concat(res.data.details)
                    }
                } else {
                    // 兼容旧格式
                    const msg = String(res.data || res.message || '')
                    const match = msg.match(/\d+/)
                    if (match) totalCreated += parseInt(match[0])
                }
            } else {
                console.error('批量创建失败:', res)
                ElMessage.error(res?.message || '创建订阅失败')
                return
            }
        }

        // 更新本地显示
        for (const userId of selectedUserIds.value) {
            const user = availableUsers.value.find(u => u.id === userId)
            if (user) {
                const existingUser = batchUsers.value.find(u => u.id === userId)
                if (existingUser) {
                    for (const region of batchSelectedRegions.value) {
                        if (!existingUser.regions.includes(region.name)) {
                            existingUser.regions.push(region.name)
                        }
                    }
                } else {
                    batchUsers.value.push({
                        id: user.id,
                        nickname: user.username,
                        email: user.email,
                        avatar: user.avatar,
                        regions: batchSelectedRegions.value.map(r => r.name),
                        showRegions: false
                    })
                }
            }
        }

        ElMessage.success(`已为 ${selectedUserIds.value.length} 个用户创建 ${totalCreated || selectedUserIds.value.length * batchSelectedRegions.value.length} 个订阅`)
        showBatchDialog.value = false
        selectedUserIds.value = []
        batchSelectedRegions.value = []
    } catch (e) {
        console.error('批量配置失败:', e)
        ElMessage.error('配置失败: ' + (e.message || '未知错误'))
    } finally {
        batchApplyLoading.value = false
    }
}

// 打开批量配置弹窗
const openBatchDialog = async () => {
    showBatchDialog.value = true
    selectedUserIds.value = []
    batchSelectedRegions.value = []
    // 重置订阅配置表单
    batchSubForm.value = {
        name: '',
        alertType: 'WEATHER_ALERT',
        severityThreshold: 'ORANGE',
        emailNotify: true
    }
    // 加载用户列表
    await searchUsers()
}

// 展开/折叠用户区域
const toggleUserRegions = (userIndex) => {
    const user = batchUsers.value[userIndex]
    user.showRegions = !user.showRegions
}

// 移除用户
const removeBatchUser = (userIndex) => {
    batchUsers.value.splice(userIndex, 1)
}

// 移除用户区域
const removeUserRegion = (userIndex, region) => {
    const user = batchUsers.value[userIndex]
    user.regions = user.regions.filter(r => r !== region)
    if (user.regions.length === 0) {
        batchUsers.value.splice(userIndex, 1)
    }
}

// 为用户添加区域
const addRegionToUser = (userIndex) => {
    // 简单实现：使用已选择的城市
    if (selectedCity.value) {
        const user = batchUsers.value[userIndex]
        if (!user.regions.includes(selectedCity.value.name)) {
            user.regions.push(selectedCity.value.name)
            ElMessage.success('已添加区域')
        } else {
            ElMessage.warning('该区域已存在')
        }
    } else {
        ElMessage.warning('请先在左侧搜索并选择城市')
    }
}

// 查看所有订阅
const allSubscriptions = ref([])
const showAllSubsDialog = ref(false)
const allSubsLoading = ref(false)
const expandedUserIds = ref(new Set())

// 按用户分组的订阅列表
const groupedSubscriptions = computed(() => {
    const map = new Map()
    allSubscriptions.value.forEach(sub => {
        const key = sub.userId
        if (!map.has(key)) {
            map.set(key, {
                userId: sub.userId,
                userName: sub.userName,
                userEmail: sub.userEmail,
                subscriptions: []
            })
        }
        map.get(key).subscriptions.push(sub)
    })
    return Array.from(map.values()).map(group => ({
        ...group,
        show: expandedUserIds.value.has(group.userId)
    }))
})

// 展开/折叠订阅分组
const toggleSubGroup = (gIdx) => {
    const group = groupedSubscriptions.value[gIdx]
    if (expandedUserIds.value.has(group.userId)) {
        expandedUserIds.value.delete(group.userId)
    } else {
        expandedUserIds.value.add(group.userId)
    }
}

const viewAllSubscriptions = async () => {
    allSubsLoading.value = true
    showAllSubsDialog.value = true
    try {
        const res = await request.get('/v1/alert-subscriptions/admin/all')
        console.log('[ViewAll] API响应:', res)
        if (res && res.code === 200 && res.data) {
            console.log('[ViewAll] 获取到', res.data.length, '条订阅数据')
            // 过滤掉 regionId 为空的孤立订阅记录
            const validSubs = res.data.filter(sub => sub.regionId && sub.cityName)
            if (validSubs.length < res.data.length) {
                console.log('[ViewAll] 过滤掉', res.data.length - validSubs.length, '条孤立订阅记录')
            }
            allSubscriptions.value = validSubs
        } else {
            console.log('[ViewAll] 无数据或响应格式错误')
            allSubscriptions.value = []
        }
    } catch (e) {
        console.error('获取订阅列表失败:', e)
        ElMessage.error('获取订阅列表失败')
        allSubscriptions.value = []
    } finally {
        allSubsLoading.value = false
    }
}

// 页面加载时获取用户列表
onMounted(() => {
    searchUsers()
})

</script>

<style scoped>
.test-panel {
    height: 100%;
    padding: 16px;
    display: flex;
    flex-direction: column;
}

.test-header {
    margin-bottom: 16px;
}

.test-header h3 {
    color: rgba(255, 255, 255, 0.9);
    margin: 0 0 4px 0;
    font-size: 18px;
}

.test-header p {
    color: rgba(255, 255, 255, 0.5);
    margin: 0;
    font-size: 13px;
}

.test-content {
    flex: 1;
    display: flex;
    gap: 16px;
    min-height: 0;
}

.test-config,
.test-batch,
.test-records {
    flex: 1;
    min-width: 0;
}

.config-card,
.records-card {
    height: 100%;
    background: rgba(255, 255, 255, 0.03);
    border: 1px solid rgba(255, 255, 255, 0.06);
}

:deep(.el-card__header) {
    padding: 12px 16px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    color: rgba(255, 255, 255, 0.9);
    font-size: 14px;
}

:deep(.el-form-item__label) {
    color: rgba(255, 255, 255, 0.7);
}

.form-tip {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
    margin-top: 4px;
}

.records-list {
    max-height: calc(100vh - 200px);
    overflow-y: auto;
}

.record-item {
    padding: 12px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.record-item:last-child {
    border-bottom: none;
}

.record-header {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 8px;
}

.record-type {
    font-size: 13px;
    color: rgba(255, 255, 255, 0.7);
}

.record-time {
    margin-left: auto;
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
}

.record-title {
    font-size: 15px;
    font-weight: 500;
    color: rgba(255, 255, 255, 0.9);
    margin-bottom: 4px;
}

.record-content {
    font-size: 13px;
    color: rgba(255, 255, 255, 0.6);
    margin-bottom: 8px;
}

.record-region {
    display: flex;
    align-items: center;
    gap: 4px;
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
}

.search-results {
    background: rgba(255, 255, 255, 0.05);
    border: 1px solid rgba(255, 255, 255, 0.1);
    border-radius: 4px;
    margin-top: 4px;
    max-height: 200px;
    overflow-y: auto;
}

.search-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 8px 12px;
    cursor: pointer;
    transition: background 0.2s;
}

.search-item:hover {
    background: rgba(var(--theme-accent-rgb), 0.1);
}

.city-name {
    font-size: 14px;
    color: rgba(255, 255, 255, 0.85);
}

.city-loc {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.5);
}

.selected-city {
    margin-top: 8px;
}

/* 表单居中样式 */
.centered-form {
    max-width: 100%;
    margin: 0 auto;
}

.centered-form :deep(.el-form-item) {
    margin-bottom: 18px;
}

.centered-form :deep(.el-form-item__content) {
    display: flex;
    justify-content: center;
}

.centered-form :deep(.el-radio-group) {
    display: flex;
    justify-content: center;
}

/* 批量用户区域配置 */
.test-batch {
    /* flex: 1 已在上方统一设置 */
}

.batch-card {
    height: 100%;
    background: rgba(255, 255, 255, 0.03);
    border: 1px solid rgba(255, 255, 255, 0.06);
}

.batch-hint {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 12px;
    background: rgba(var(--theme-accent-rgb), 0.08);
    border: 1px solid rgba(var(--theme-accent-rgb), 0.15);
    border-radius: var(--radius-sm, 8px);
    margin-bottom: 16px;
    font-size: 12px;
    color: rgba(255, 255, 255, 0.7);
}

.batch-hint .el-icon {
    color: var(--theme-accent, #409eff);
    font-size: 16px;
}

.user-list {
    max-height: calc(100vh - 350px);
    overflow-y: auto;
}

.user-item {
    padding: 12px;
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
    display: flex;
    justify-content: space-between;
    align-items: center;
}

.user-item:last-child {
    border-bottom: none;
}

.user-info {
    display: flex;
    align-items: center;
    gap: 10px;
}

.user-detail {
    display: flex;
    flex-direction: column;
}

.user-name {
    font-size: 14px;
    color: rgba(255, 255, 255, 0.9);
}

.user-email {
    font-size: 11px;
    color: rgba(255, 255, 255, 0.5);
}

.user-actions {
    display: flex;
    gap: 8px;
    align-items: center;
}

.user-regions-panel {
    padding: 8px 12px 12px;
    background: rgba(255, 255, 255, 0.03);
    border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.regions-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
    font-size: 12px;
    color: rgba(255, 255, 255, 0.7);
}

.regions-list {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
}

.regions-list .el-tag {
    margin: 0;
}

.no-regions {
    font-size: 12px;
    color: rgba(255, 255, 255, 0.4);
}

.user-regions {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
}

.user-regions .el-tag {
    margin: 0;
}

/* 查看所有订阅弹窗样式 - 浅色背景 */
.all-subs-container {
    max-height: 60vh;
    overflow-y: auto;
    background: #fff;
    color: #333;
}

.sub-user-group {
    border: 1px solid #e4e7ed;
    border-radius: 8px;
    margin-bottom: 12px;
    overflow: hidden;
}

.sub-user-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 12px 16px;
    background: #f5f7fa;
}

.sub-user-info {
    display: flex;
    align-items: center;
    gap: 10px;
}

.sub-user-name {
    font-size: 14px;
    color: #333;
    font-weight: 500;
}

.sub-user-email {
    font-size: 12px;
    color: #909399;
}

.sub-user-detail {
    padding: 12px 16px;
    background: #fff;
}

.sub-item {
    padding: 10px;
    border-bottom: 1px solid #ebeef5;
    border-radius: 6px;
    margin-bottom: 8px;
    background: #fafafa;
}

.sub-item:last-child {
    margin-bottom: 0;
    border-bottom: none;
}

.sub-item-row {
    display: flex;
    align-items: center;
    margin-bottom: 6px;
    font-size: 13px;
    color: #606266;
}

.sub-item-row:last-child {
    margin-bottom: 0;
}

.sub-label {
    color: #909399;
    min-width: 80px;
}

/* 批量配置弹窗 */
.batch-dialog-content {
    display: flex;
    flex-direction: column;
    gap: 24px;
}

.batch-section h4 {
    margin: 0 0 12px;
    font-size: 14px;
    color: #333;
    display: flex;
    align-items: center;
    gap: 6px;
}

.batch-section h4 .el-icon {
    color: var(--theme-accent, #409eff);
}

.selected-count {
    margin-left: auto;
    font-size: 12px;
    color: var(--theme-accent, #409eff);
    font-weight: normal;
}

.batch-search-results {
    background: #fff;
    border: 1px solid #e4e7ed;
    border-radius: 4px;
    margin-top: 8px;
    max-height: 200px;
    overflow-y: auto;
    box-shadow: 0 2px 12px 0 rgba(0, 0, 0, .1);
}

.batch-search-item {
    display: flex;
    align-items: center;
    gap: 12px;
    padding: 10px 16px;
    cursor: pointer;
    transition: background 0.2s;
}

.batch-search-item:hover {
    background: #f5f7fa;
}

.batch-city-name {
    font-size: 14px;
    color: #333;
    font-weight: 500;
}

.batch-city-loc {
    font-size: 12px;
    color: #909399;
}

.selected-regions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 12px;
}

/* 批量订阅配置表单 */
.batch-sub-form {
    padding: 12px;
    background: #f8f9fa;
    border-radius: 8px;
    border: 1px solid #e4e7ed;
}

.batch-sub-form :deep(.el-form-item) {
    margin-bottom: 16px;
}

.batch-sub-form :deep(.el-form-item:last-child) {
    margin-bottom: 0;
}

.batch-sub-form :deep(.el-form-item__label) {
    color: #606266;
    font-weight: 500;
}

/* 用户表格包装器 */
.user-table-wrapper {
    border: 1px solid #e4e7ed;
    border-radius: 4px;
    overflow: hidden;
}

/* 批量配置弹窗中的深色主题表格 */
:deep(.batch-user-table) {
    --el-table-bg-color: #fff;
    --el-table-tr-bg-color: #fff;
    --el-table-header-bg-color: #f5f7fa;
    --el-table-row-hover-bg-color: #ecf5ff;
    --el-table-border-color: #e4e7ed;
    --el-table-text-color: #333;
    --el-table-header-text-color: #606266;
}

:deep(.batch-user-table th.el-table__cell) {
    background: #f5f7fa !important;
}

:deep(.batch-user-table td.el-table__cell) {
    border-bottom: 1px solid #e4e7ed;
}

:deep(.batch-user-table .el-table__body tr:hover > td.el-table__cell) {
    background-color: #ecf5ff !important;
}
</style>
