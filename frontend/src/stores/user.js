import { defineStore } from 'pinia'
import request from '@/utils/request'

export const useUserStore = defineStore('user', {
  state: () => ({
    profile: null,
    loading: false,
    avatarTimestamp: Date.now() // 头像时间戳，用于强制刷新缓存
  }),

  getters: {
    /** 获取用户角色 */
    role(state) {
      return state.profile?.role || 'CLIENT'
    },
    /** 是否为超级管理员 */
    isSuperAdmin(state) {
      return state.profile?.role === 'SUPER_ADMIN'
    },
    /** 是否为管理员（含超级管理员） */
    isAdmin(state) {
      return state.profile?.role === 'ADMIN' || state.profile?.role === 'SUPER_ADMIN'
    },
    /** 是否为普通用户 */
    isClient(state) {
      return state.profile?.role === 'CLIENT'
    }
  },

  actions: {
    async fetchProfile() {
      this.loading = true
      try {
        const res = await request.get('/user/profile')
        if (res.code === 200) this.profile = res.data
      } catch (e) {
        console.warn('获取用户信息失败:', e.message || e)
      } finally { this.loading = false }
    },

    /** 更新头像时间戳，强制刷新头像显示 */
    updateAvatarTimestamp() {
      this.avatarTimestamp = Date.now()
    },

    async updateUsername(newName) {
      const res = await request.put('/user/username', { username: newName })
      if (res.code === 200 && this.profile) this.profile.username = newName
      return res
    },

    /** 发送验证码到当前邮箱 */
    sendVerifyCode(scene) {
      return request.post('/user/send-verify-code', { scene })
    },

    /** 验证验证码 */
    verifyCode(code, scene) {
      return request.post('/user/verify-code', { code, scene })
    },

    /** 修改密码 (需验证码) */
    async updatePassword(code, newPassword) {
      const res = await request.put('/user/password', { code, newPassword })
      return res
    },

    async uploadAvatar(file) {
      const formData = new FormData()
      formData.append('file', file)
      const res = await request.post('/user/avatar', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      })
      if (res.code === 200) {
        // 更新时间戳以强制刷新头像缓存
        this.avatarTimestamp = Date.now()
        // 重新获取用户信息以确保数据同步
        await this.fetchProfile()
      }
      return res
    }
  }
})
