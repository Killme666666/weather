import { createRouter, createWebHistory } from 'vue-router'
import AuthPage from '../views/AuthPage.vue'
import Home from '../views/Home.vue'

const routes = [
  {
    path: '/',
    name: 'Auth',
    component: AuthPage,
    meta: { title: '气象监测平台' }
  },
  { path: '/home', name: 'Home', component: Home, meta: { title: '首页' } },
  // 保留旧路由重定向，兼容旧链接
  { path: '/login', redirect: '/' },
  { path: '/forgot-password', redirect: '/' },
  { path: '/user-auth', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫：未登录不可访问首页，已登录不可访问登录页
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  const publicPaths = ['/', '/login', '/forgot-password', '/user-auth']

  if (token && to.path === '/login') {
    // 已登录，去登录页 → 直接进首页
    next('/home')
  } else if (!token && !publicPaths.includes(to.path)) {
    // 未登录，访问受保护页面 → 跳转欢迎页
    next('/')
  } else {
    next()
  }
})

export default router
