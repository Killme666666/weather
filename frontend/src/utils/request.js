import axios from 'axios';
import { ElMessage } from 'element-plus';

const service = axios.create({
  // 所有 API 请求通过 /api 代理到后端 8080 端口
  baseURL: '/api',
  timeout: 120000 // 增加到 120 秒，适应内网穿透的慢速网络环境
});

// 打印当前使用的 baseURL 方便调试
console.log('Current baseURL:', service.defaults.baseURL || 'Local Proxy');


// 请求拦截器
service.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers['Authorization'] = 'Bearer ' + token;
    }
    return config;
  },
  error => {
    return Promise.reject(error);
  }
);

// 响应拦截器
service.interceptors.response.use(
  response => {
    const res = response.data;

    // 兼容 AJ-Captcha 的返回格式 (repCode)
    if (res.repCode) {
      return res;
    }

    // 统一处理后端 Result 格式 (code)
    if (res.code !== undefined && res.code !== 200) {
      ElMessage.error(res.message || '请求失败');
      return Promise.reject(new Error(res.message || 'Error'));
    }

    return res;
  },
  error => {
    // 处理 401/403 (Token 失效或过期)
    if (error.response && (error.response.status === 401 || error.response.status === 403)) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');

      // 如果当前在欢迎页面或登录页面，不弹出提示（这些是公开页面）
      const currentPath = window.location.pathname;
      const publicPaths = ['/', '/login', '/forgot-password', '/user-auth'];
      if (!publicPaths.includes(currentPath)) {
        ElMessage.warning('登录已过期，请重新登录');
        // 跳转到登录页
        window.location.href = '/login';
      }
      return Promise.reject(error);
    }

    // 如果后端返回了 JSON 错误信息
    if (error.response && error.response.data) {
      const data = error.response.data;
      // 这里的逻辑需要兼容后端 Result 对象和 Spring Boot 默认错误对象
      const serverMsg = data.message || data.error || data.msg;
      // 过滤掉 "No message available" 这种无意义的 Spring 默认消息
      if (serverMsg && serverMsg !== 'No message available') {
        ElMessage.error(serverMsg);
        return Promise.reject(error);
      }
    }

    // 处理状态码
    if (error.response) {
      const status = error.response.status;
      if (status === 404) ElMessage.error('接口地址不存在 (404)');
      else if (status === 500) ElMessage.error('服务器内部错误 (500)');
      else ElMessage.error('服务异常 (' + status + ')');
    } else {
      const msg = error.message === 'Network Error' ? '网络连接失败，请检查后端服务' : error.message;
      ElMessage.error(msg || '请求失败');
    }
    return Promise.reject(error);
  }
);

export default service;
