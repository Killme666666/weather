import request from '@/utils/request';
import axios from 'axios';

// captcha 接口在根路径，不走 /api 代理
const captchaApi = axios.create({ baseURL: '/' });

// 为 captchaApi 添加响应拦截器，直接返回 response.data
// AJ-Captcha 返回格式: { repCode: '0000', repMsg: 'success', repData: {...} }
captchaApi.interceptors.response.use(
  response => response.data,
  error => Promise.reject(error)
);

export function login(data) {
  return request({
    url: '/auth/login',
    method: 'post',
    data
  });
}

export function register(data) {
  return request({
    url: '/auth/register',
    method: 'post',
    data
  });
}

export function sendCode(email, scene) {
  return request({
    url: '/auth/send-code',
    method: 'post',
    params: { email, scene }
  });
}

// 获取验证码 (AJ-Captcha)
export function getCaptcha(data) {
  return captchaApi({
    url: '/captcha/get',
    method: 'post',
    data
  });
}

// 核对验证码 (AJ-Captcha)
export function checkCaptcha(data) {
  return captchaApi({
    url: '/captcha/check',
    method: 'post',
    data
  });
}

// 获取天气图标列表
export function getWeatherIcons() {
  return request({
    url: '/auth/weather-icons',
    method: 'get'
  });
}
