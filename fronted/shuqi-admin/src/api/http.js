// axios 封装：自动携带 Sa-Token、Result 解包、401 回登录页
import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

// 部署换域名时在 .env 写 VITE_API_BASE=新域名 即可，无需改代码。
// 未配置时用“当前页面主机名 + 8080”拼后端地址：这样用 localhost、局域网 IP 或手机
// 访问 Vite 页面时，请求都会打回同一台电脑的后端，而不是各自设备的 localhost:8080。
const DEFAULT_API_BASE = `http://${window.location.hostname}:8080`
export const BASE_URL = import.meta.env.VITE_API_BASE || DEFAULT_API_BASE

/** 相对文件地址（/files/...）转完整地址 */
export function fullUrl(path) {
  if (!path) return ''
  return path.indexOf('http') === 0 ? path : BASE_URL + path
}

export function getToken() {
  return localStorage.getItem('shuqi_admin_token') || ''
}

export function getAdminName() {
  return localStorage.getItem('shuqi_admin_name') || '管理员'
}

/** 当前登录角色：0 普通管理员 / 1 超级管理员 */
export function getRole() {
  return Number(localStorage.getItem('shuqi_admin_role') || 0)
}

export function isSuperAdmin() {
  return getRole() === 1
}

export function clearSession() {
  localStorage.removeItem('shuqi_admin_token')
  localStorage.removeItem('shuqi_admin_name')
  localStorage.removeItem('shuqi_admin_role')
}

const http = axios.create({
  baseURL: BASE_URL,
  timeout: 15000
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) config.headers.Authorization = token
  return config
})

http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && body.code === 0) return body.data
    const msg = (body && body.msg) || '请求失败'
    if (body && body.code === 401) {
      clearSession()
      router.push('/login')
    }
    ElMessage.error(msg)
    return Promise.reject(new Error(msg))
  },
  () => {
    ElMessage.error('网络连接失败，请确认后端服务已启动')
    return Promise.reject(new Error('network error'))
  }
)

export default http
