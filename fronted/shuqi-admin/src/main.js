import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import './styles/admin.css'
import App from './App.vue'
import router from './router'

// ElMessageBox 取消/关闭时以字符串 'cancel'/'close' reject；部分调用点是 await + 隐式 reject
// （用户取消属正常交互，不该滚成 unhandled rejection），在全局统一吞掉这两类拒绝
window.addEventListener('unhandledrejection', (e) => {
  if (e.reason === 'cancel' || e.reason === 'close') {
    e.preventDefault()
  }
})

createApp(App).use(router).use(ElementPlus).mount('#app')
