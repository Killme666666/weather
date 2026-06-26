<!-- eslint-disable vue/multi-word-component-names -->
<template>
    <div class="am-panel">
        <div class="tab-content">
            <!-- 工具栏 -->
            <div class="am-toolbar">
                <div style="display:flex;align-items:center;gap:12px">
                    <el-button type="primary" size="small" @click="showAddUser">
                        <el-icon>
                            <Plus />
                        </el-icon> 新增用户
                    </el-button>
                    <!-- 只有超级管理员显示筛选 -->
                    <el-select v-if="userStore.isSuperAdmin" v-model="roleFilter" size="small" placeholder="角色筛选" clearable style="width:120px">
                        <el-option label="全部" value="" />
                        <el-option label="普通用户" value="CLIENT" />
                        <el-option label="管理员" value="ADMIN" />
                        <el-option label="超级管理员" value="SUPER_ADMIN" />
                    </el-select>
                </div>
                <span style="font-size:12px;color:rgba(255,255,255,.35)">共 {{ filteredUsers.length }} 个用户</span>
            </div>

            <!-- 用户列表 -->
            <el-table :data="filteredUsers" size="small" class="dark-table">
                <el-table-column label="头像" width="70">
                    <template #default="{ row }">
                        <el-avatar :size="36" :src="getAvatarUrl(row.avatar)">
                            <el-icon>
                                <User />
                            </el-icon>
                        </el-avatar>
                    </template>
                </el-table-column>
                <el-table-column prop="username" label="昵称" min-width="100" />
                <el-table-column label="账号（邮箱）" min-width="180">
                    <template #default="{ row }">
                        <span style="font-size:12px;color:rgba(255,255,255,.7)">{{ row.email }}</span>
                    </template>
                </el-table-column>
                <el-table-column label="角色" width="120">
                    <template #default="{ row }">
                        <el-tag :type="getRoleTagType(row.role)" size="small">
                            {{ getRoleLabel(row.role) }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column label="密码" width="100">
                    <template #default>
                        <span class="password-mask">******</span>
                    </template>
                </el-table-column>
                <el-table-column label="操作" width="320" fixed="right">
                    <template #default="{ row }">
                        <!-- 超级管理员可以修改角色（不能修改自己和超级管理员） -->
                        <el-select v-if="userStore.isSuperAdmin && userStore.profile && row.id !== userStore.profile.id && row.role !== 'SUPER_ADMIN'" 
                            v-model="row.role" size="small" style="width:90px;margin-right:8px"
                            @change="(val) => changeRole(row, val)">
                            <el-option label="用户" value="CLIENT" />
                            <el-option label="管理员" value="ADMIN" />
                        </el-select>
                        <el-button size="small" type="warning" @click="resetPassword(row)">
                            <el-icon>
                                <RefreshRight />
                            </el-icon> 重置密码
                        </el-button>
                        <el-button size="small" type="primary" @click="editUser(row)">
                            <el-icon>
                                <Edit />
                            </el-icon> 修改
                        </el-button>
                        <!-- 不能删除自己和超级管理员 -->
                        <el-button v-if="userStore.profile && row.id !== userStore.profile.id && row.role !== 'SUPER_ADMIN'" 
                            size="small" type="danger" @click="deleteUser(row)">
                            <el-icon>
                                <Delete />
                            </el-icon> 删除
                        </el-button>
                    </template>
                </el-table-column>
            </el-table>
        </div>

        <!-- 新增/编辑用户对话框 -->
        <el-dialog v-model="showDialog" :title="editingUserId ? '修改用户' : '新增用户'" width="480px">
            <el-form :model="form" label-width="80px" size="small">
                <el-form-item label="头像">
                    <div class="avatar-upload">
                        <el-avatar :size="80" :src="getAvatarUrl(form.avatar)">
                            <el-icon size="40">
                                <User />
                            </el-icon>
                        </el-avatar>
                        <el-upload action="/api/user/avatar" :headers="uploadHeaders" :show-file-list="false"
                            :on-success="onAvatarSuccess" :before-upload="beforeAvatarUpload" accept="image/*">
                            <el-button size="small" type="primary">更换头像</el-button>
                        </el-upload>
                    </div>
                </el-form-item>
                <el-form-item label="昵称">
                    <el-input v-model="form.nickname" placeholder="请输入昵称" />
                </el-form-item>
                <el-form-item label="账户" v-if="!editingUserId">
                    <el-input v-model="form.username" placeholder="请输入账户名" />
                </el-form-item>
                <el-form-item label="密码" v-if="!editingUserId">
                    <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
                </el-form-item>
            </el-form>
            <template #footer>
                <el-button @click="showDialog = false">取消</el-button>
                <el-button type="primary" @click="saveUser" :loading="saving">保存</el-button>
            </template>
        </el-dialog>

        <!-- 重置密码确认对话框 -->
        <el-dialog v-model="showResetDlg" title="重置密码" width="400px">
            <p style="color:rgba(255,255,255,.8);margin-bottom:16px">
                确定要重置用户 <strong>{{ resetUser ? resetUser.username : '' }}</strong> 的密码吗？
            </p>
            <p style="color:rgba(255,255,255,.5);font-size:12px">
                重置后将生成新密码，新密码仅显示一次，请妥善保管。
            </p>
            <div v-if="newPassword" class="new-password-box">
                <span class="new-password-label">新密码：</span>
                <span class="new-password-value">{{ newPassword }}</span>
                <el-button size="small" @click="copyPassword">复制</el-button>
            </div>
            <template #footer>
                <el-button @click="showResetDlg = false">取消</el-button>
                <el-button type="warning" @click="confirmResetPassword" :loading="resetting" :disabled="!!newPassword">
                    {{ newPassword ? '已重置' : '确认重置' }}
                </el-button>
            </template>
        </el-dialog>
    </div>
</template>

<script setup>
/* eslint-disable vue/multi-word-component-names */
import { ref, computed, onMounted } from 'vue'
import { Plus, Edit, Delete, User, RefreshRight } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/utils/request'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

// 用户列表
const users = ref([])
const roleFilter = ref('')

// 过滤后的用户列表
const filteredUsers = computed(() => {
    // 管理员只能看到普通用户
    if (!userStore.isSuperAdmin) {
        return users.value.filter(u => u.role === 'CLIENT')
    }
    // 超级管理员根据筛选条件显示
    if (!roleFilter.value) return users.value
    return users.value.filter(u => u.role === roleFilter.value)
})

// 对话框
const showDialog = ref(false)
const editingUserId = ref(null)
const saving = ref(false)

// 重置密码
const showResetDlg = ref(false)
const resetUser = ref(null)
const newPassword = ref('')
const resetting = ref(false)

// 表单
const form = ref({
    nickname: '',
    username: '',
    password: '',
    avatar: ''
})

// 上传头像的请求头
const uploadHeaders = computed(() => {
    const token = localStorage.getItem('token')
    return token ? { Authorization: 'Bearer ' + token } : {}
})

// 获取头像URL
const getAvatarUrl = (avatar) => {
    if (!avatar) return ''
    if (avatar.startsWith('http')) return avatar
    return avatar.startsWith('/') ? avatar : '/' + avatar
}

// 头像上传前校验
const beforeAvatarUpload = (file) => {
    const isImage = file.type.startsWith('image/')
    const isLt2M = file.size / 1024 / 1024 < 2
    if (!isImage) {
        ElMessage.error('只能上传图片文件')
        return false
    }
    if (!isLt2M) {
        ElMessage.error('图片大小不能超过 2MB')
        return false
    }
    return true
}

// 头像上传成功
const onAvatarSuccess = (res) => {
    if (res.code === 200 && res.data) {
        form.value.avatar = res.data
        ElMessage.success('头像上传成功')
    } else {
        ElMessage.error(res.message || '上传失败')
    }
}

// 显示新增用户对话框
const showAddUser = () => {
    editingUserId.value = null
    form.value = {
        nickname: '',
        username: '',
        password: '',
        avatar: ''
    }
    showDialog.value = true
}

// 编辑用户
const editUser = (user) => {
    editingUserId.value = user.id
    form.value = {
        nickname: user.username,  // 后端 toSafeMap 返回的是 username
        username: user.username,
        avatar: user.avatar
    }
    showDialog.value = true
}

// 保存用户
const saveUser = async () => {
    if (!form.value.nickname.trim()) {
        ElMessage.warning('请输入昵称')
        return
    }
    if (!editingUserId.value && !form.value.username.trim()) {
        ElMessage.warning('请输入账户名')
        return
    }
    if (!editingUserId.value && !form.value.password.trim()) {
        ElMessage.warning('请输入密码')
        return
    }

    saving.value = true
    try {
        if (editingUserId.value) {
            // 修改用户（只能改昵称和头像）
            await request.put('/user/update/' + editingUserId.value, {
                nickname: form.value.nickname,
                avatar: form.value.avatar
            })
        } else {
            // 新增用户
            await request.post('/user/add', {
                nickname: form.value.nickname,
                username: form.value.username,
                password: form.value.password,
                avatar: form.value.avatar
            })
        }
        ElMessage.success(editingUserId.value ? '修改成功' : '添加成功')
        showDialog.value = false
        loadUsers()
    } catch (e) {
        ElMessage.error('操作失败：' + (e.message || '未知错误'))
    } finally {
        saving.value = false
    }
}

// 删除用户
const deleteUser = async (user) => {
    try {
        await ElMessageBox.confirm(
            `确定要删除用户 "${user.username}" 吗？此操作不可恢复。`,
            '删除确认',
            { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
        )
        await request.delete('/user/delete/' + user.id)
        ElMessage.success('删除成功')
        loadUsers()
    } catch (e) {
        if (e !== 'cancel' && e?.toString() !== 'cancel') {
            ElMessage.error('删除失败：' + (e.message || '未知错误'))
        }
    }
}

// 重置密码
const resetPassword = (user) => {
    resetUser.value = user
    newPassword.value = ''
    showResetDlg.value = true
}

// 确认重置密码
const confirmResetPassword = async () => {
    resetting.value = true
    try {
        const res = await request.post('/user/reset-password/' + resetUser.value.id)
        newPassword.value = res.data?.newPassword || '******'
        ElMessage.success('密码重置成功')
    } catch (e) {
        ElMessage.error('重置失败：' + (e.message || '未知错误'))
    } finally {
        resetting.value = false
    }
}

// 复制密码
const copyPassword = () => {
    navigator.clipboard.writeText(newPassword.value).then(() => {
        ElMessage.success('已复制到剪贴板')
    }).catch(() => {
        ElMessage.error('复制失败，请手动复制')
    })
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

// 修改用户角色
const changeRole = async (user, newRole) => {
    try {
        await ElMessageBox.confirm(
            `确定要将用户 "${user.username}" 的角色修改为 ${getRoleLabel(newRole)} 吗？`,
            '修改角色确认',
            { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
        )
        const res = await request.put('/user/role/' + user.id, { role: newRole })
        if (res && res.code === 200) {
            ElMessage.success('角色修改成功')
            loadUsers()
        } else {
            ElMessage.error(res?.message || '修改失败')
            loadUsers() // 刷新恢复原状态
        }
    } catch (e) {
        if (e !== 'cancel' && e?.toString() !== 'cancel') {
            ElMessage.error('修改失败：' + (e.message || '未知错误'))
        }
        loadUsers() // 取消时恢复原状态
    }
}

// 加载用户列表
const loadUsers = async () => {
    try {
        const res = await request.get('/user/list')
        // request 拦截器已经解包 response.data，res 即为 Result 对象
        if (res && res.code === 200) {
            users.value = res.data || []
        } else if (res && res.code === 403) {
            ElMessage.warning('需要管理员权限才能访问此页面')
        } else {
            ElMessage.error(res?.message || '加载用户列表失败')
        }
    } catch (e) {
        // request 拦截器已对非200响应显示错误提示，此处仅补充说明
        console.error('加载用户列表失败:', e)
    }
}

onMounted(() => {
    loadUsers()
})
</script>

<style scoped>
.am-panel {
    height: 100%;
    display: flex;
    flex-direction: column;
}

.tab-content {
    height: 100%;
    display: flex;
    flex-direction: column;
    padding: 16px;
}

.am-toolbar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16px;
}

.password-mask {
    color: rgba(255, 255, 255, 0.5);
    font-family: monospace;
}

.avatar-upload {
    display: flex;
    align-items: center;
    gap: 16px;
}

.new-password-box {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 16px;
    padding: 12px;
    background: rgba(0, 0, 0, 0.2);
    border-radius: 8px;
    border: 1px solid rgba(255, 255, 255, 0.1);
}

.new-password-label {
    color: rgba(255, 255, 255, 0.6);
    font-size: 14px;
}

.new-password-value {
    color: #E6A23C;
    font-size: 16px;
    font-weight: 600;
    font-family: monospace;
}

/* 深色主题表格样式 */
:deep(.el-table) {
    --el-table-bg-color: transparent;
    --el-table-tr-bg-color: transparent;
    --el-table-header-bg-color: rgba(255, 255, 255, 0.05);
    --el-table-row-hover-bg-color: rgba(255, 255, 255, 0.1);
    --el-table-border-color: rgba(255, 255, 255, 0.1);
    --el-table-text-color: rgba(255, 255, 255, 0.9);
    --el-table-header-text-color: rgba(255, 255, 255, 0.9);
}

:deep(.el-table th.el-table__cell) {
    background: rgba(255, 255, 255, 0.05) !important;
}

:deep(.el-table td.el-table__cell) {
    border-bottom: 1px solid rgba(255, 255, 255, 0.05);
}

/* 统一行背景色，去掉斑马纹差异 */
:deep(.dark-table .el-table__body tr) {
    background-color: rgba(255, 255, 255, 0.03) !important;
}

:deep(.dark-table .el-table__body tr.el-table__row--striped td.el-table__cell) {
    background-color: rgba(255, 255, 255, 0.03) !important;
}

:deep(.dark-table .el-table__body tr:hover > td.el-table__cell) {
    background-color: rgba(255, 255, 255, 0.08) !important;
}
</style>
