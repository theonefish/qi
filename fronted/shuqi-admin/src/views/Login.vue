<template>
  <div class="login-page">
    <!-- 左侧视觉区：生漆采集实景，奠定“非遗 + 数字”的调性 -->
    <section class="visual">
      <div class="visual-mask"></div>

      <header class="visual-brand">
        <div class="brand-text">
          <strong>蜀漆云馆</strong>
          <small>SHU QI CLOUD MUSEUM</small>
        </div>
      </header>

      <div class="visual-copy">
        <p class="eyebrow">非物质文化遗产 · 数字典藏</p>
        <h1>一器一世界<br />一漆一千年</h1>
        <p class="desc">从割漆、制胎到髹涂描金，<br />让千年漆艺在数字空间继续生长。</p>
      </div>

      <footer class="visual-foot">内容管理后台 · 内部运营使用</footer>
    </section>

    <!-- 右侧登录区：宣纸质感 + 深红主按钮 -->
    <section class="panel">
      <div class="login-card">
        <div class="card-head">
          <p class="eyebrow">ADMIN CONSOLE</p>
          <h2>管理员登录</h2>
          <p class="hint">请使用后台账号进入内容管理</p>
        </div>

        <el-form :model="form" class="login-form" @keyup.enter="onLogin">
          <div class="field">
            <span class="field-label">管理员账号</span>
            <el-input v-model="form.username" placeholder="请输入管理员账号" size="large">
              <template #prefix>
                <svg viewBox="0 0 1024 1024" width="15" height="15" fill="currentColor" aria-hidden="true">
                  <path d="M512 512a192 192 0 1 0 0-384 192 192 0 0 0 0 384zm0 64a256 256 0 1 1 0-512 256 256 0 0 1 0 512zm320 320v-32a96 96 0 0 0-96-96H288a96 96 0 0 0-96 96v32a32 32 0 0 1-64 0v-32a160 160 0 0 1 160-160h448a160 160 0 0 1 160 160v32a32 32 0 0 1-64 0z" />
                </svg>
              </template>
            </el-input>
          </div>

          <div class="field">
            <span class="field-label">登录密码</span>
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入登录密码"
              size="large"
              show-password
            >
              <template #prefix>
                <el-icon><Lock /></el-icon>
              </template>
            </el-input>
          </div>

          <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="onLogin">
            登 录
          </el-button>
        </el-form>

        <p class="card-foot">© 蜀漆云馆 · 数字非遗典藏项目</p>
      </div>
    </section>
  </div>
</template>

<script setup>
  import { reactive, ref } from 'vue'
  import { useRouter } from 'vue-router'
  import { Lock } from '@element-plus/icons-vue'
  import { authApi } from '../api'

  const router = useRouter()
  const form = reactive({ username: '', password: '' })
  const loading = ref(false)

  async function onLogin() {
    if (!form.username || !form.password) return
    loading.value = true
    try {
      const res = await authApi.login({ username: form.username, password: form.password })
      localStorage.setItem('shuqi_admin_token', res.token)
      localStorage.setItem('shuqi_admin_name', res.displayName)
      localStorage.setItem('shuqi_admin_role', String(res.role ?? 0))
      router.push('/overview')
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      loading.value = false
    }
  }
</script>

<style scoped>
  /* 左侧视觉区 + 右侧登录区，桌面端左右分栏 */
  .login-page {
    min-height: 100vh;
    display: grid;
    grid-template-columns: minmax(0, 1.12fr) minmax(400px, 0.88fr);
    background: var(--paper);
  }

  .visual {
    position: relative;
    overflow: hidden;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    padding: clamp(28px, 4vw, 52px);
    color: #fff;
    /* 生漆采集实景，Vite 会处理该相对路径并打包 */
    background: #2a1a14 url('../assets/login-bg.jpg') center / cover no-repeat;
  }
  /* 双层渐变遮罩：压暗上下与左侧，保证文字在逆光照片上清晰 */
  .visual-mask {
    position: absolute;
    inset: 0;
    background:
      linear-gradient(180deg, rgba(28, 15, 11, 0.58) 0%, rgba(28, 15, 11, 0.05) 38%, rgba(28, 15, 11, 0.72) 100%),
      linear-gradient(90deg, rgba(28, 15, 11, 0.55), rgba(28, 15, 11, 0) 58%);
  }
  .visual > *:not(.visual-mask) {
    position: relative;
    z-index: 1;
  }

  .visual-brand {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .brand-text { display: flex; flex-direction: column; line-height: 1.3; }
  .brand-text strong { font-size: 17px; letter-spacing: 4px; font-weight: 600; }
  .brand-text small { font-size: 10px; letter-spacing: 1.6px; opacity: 0.72; }

  .visual-copy { max-width: 520px; }
  .eyebrow {
    margin: 0 0 14px;
    font-size: 12px;
    letter-spacing: 3px;
    text-transform: uppercase;
    opacity: 0.82;
  }
  .visual-copy h1 {
    margin: 0;
    font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
    font-size: clamp(30px, 3.4vw, 46px);
    line-height: 1.38;
    letter-spacing: 6px;
    font-weight: 600;
    text-shadow: 0 2px 18px rgba(0, 0, 0, 0.35);
  }
  .visual-copy .desc {
    margin: 18px 0 0;
    font-size: 14px;
    line-height: 1.9;
    letter-spacing: 1px;
    opacity: 0.86;
  }
  .visual-foot {
    font-size: 12px;
    letter-spacing: 1.5px;
    opacity: 0.6;
  }

  /* 右侧登录区 */
  .panel {
    display: flex;
    align-items: center;
    justify-content: center;
    padding: clamp(24px, 4vw, 56px);
    background:
      radial-gradient(circle at 82% 10%, rgba(181, 138, 74, 0.16), transparent 46%),
      linear-gradient(160deg, var(--paper2) 0%, var(--paper3) 100%);
  }

  .login-card {
    position: relative;
    width: 100%;
    max-width: 384px;
    padding: var(--sp-8) var(--sp-6) var(--sp-6);
    border-radius: var(--r-lg);
    background: rgba(255, 253, 248, 0.94);
    border: 1px solid rgba(118, 45, 37, 0.08);
    box-shadow: 0 24px 60px rgba(60, 40, 25, 0.14), 0 2px 8px rgba(60, 40, 25, 0.06);
    animation: login-in 0.5s var(--ease) both;
  }
  /* 卡片顶部金色细线，呼应漆器描金 */
  .login-card::before {
    content: '';
    position: absolute;
    left: var(--sp-6);
    right: var(--sp-6);
    top: 0;
    height: 2px;
    border-radius: 2px;
    background: linear-gradient(90deg, transparent, var(--gold), transparent);
    opacity: 0.75;
  }

  .card-head { margin-bottom: var(--sp-6); }
  .card-head .eyebrow {
    margin-bottom: 10px;
    color: var(--gold);
    opacity: 1;
    font-size: 11px;
  }
  .card-head h2 {
    margin: 0;
    font-size: 24px;
    letter-spacing: 3px;
    color: var(--red);
    font-weight: 600;
  }
  .card-head .hint { margin: 8px 0 0; font-size: 13px; color: var(--muted); }

  .login-form .field + .field { margin-top: var(--sp-5); }
  .field-label {
    display: block;
    margin-bottom: 8px;
    font-size: 13px;
    letter-spacing: 1px;
    color: var(--ink-2);
  }
  /* 输入框统一圆角与聚焦高亮 */
  .login-form :deep(.el-input__wrapper) {
    padding: 2px 14px;
    border-radius: 10px;
    background: var(--paper2);
    box-shadow: 0 0 0 1px rgba(118, 45, 37, 0.14) inset;
    transition: box-shadow var(--t-base);
  }
  .login-form :deep(.el-input__wrapper:hover) {
    box-shadow: 0 0 0 1px rgba(118, 45, 37, 0.28) inset;
  }
  .login-form :deep(.el-input__wrapper.is-focus) {
    box-shadow: 0 0 0 1px var(--red) inset, 0 0 0 3px rgba(118, 45, 37, 0.1);
  }
  .login-form :deep(.el-input__inner) { height: 44px; }
  .login-form :deep(.el-input__prefix) { color: var(--muted); }
  .login-form :deep(.el-input__prefix .el-icon) { font-size: 15px; }

  .login-btn {
    width: 100%;
    height: 46px;
    margin-top: var(--sp-6);
    border-radius: 10px;
    font-size: 15px;
    letter-spacing: 6px;
    /* 用 Element 变量覆盖，保留其 hover/active 与 loading 状态 */
    --el-button-bg-color: var(--red);
    --el-button-border-color: var(--red);
    --el-button-hover-bg-color: var(--red2);
    --el-button-hover-border-color: var(--red2);
    --el-button-active-bg-color: #611f19;
    --el-button-active-border-color: #611f19;
    background: linear-gradient(135deg, var(--red2), var(--red));
    box-shadow: 0 10px 22px rgba(118, 45, 37, 0.26);
    transition: transform var(--t-base), box-shadow var(--t-base);
  }
  .login-btn:hover { transform: translateY(-1px); box-shadow: 0 14px 28px rgba(118, 45, 37, 0.32); }

  .card-foot {
    margin: var(--sp-6) 0 0;
    text-align: center;
    font-size: 12px;
    color: var(--muted);
    letter-spacing: 0.5px;
  }

  @keyframes login-in {
    from { opacity: 0; transform: translateY(16px); }
    to { opacity: 1; transform: translateY(0); }
  }

  /* 窄屏：视觉区让位，整页用同一张图做背景，登录卡片居中 */
  @media (max-width: 900px) {
    .login-page {
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
      background:
        linear-gradient(180deg, rgba(28, 15, 11, 0.62), rgba(28, 15, 11, 0.72)),
        #2a1a14 url('../assets/login-bg.jpg') center / cover no-repeat;
    }
    .visual { display: none; }
    .panel { padding: 0; background: transparent; width: 100%; max-width: 420px; }
    .login-card { backdrop-filter: blur(2px); }
  }

  @media (max-width: 420px) {
    .login-card { padding: var(--sp-6) var(--sp-5); }
    .card-head h2 { font-size: 21px; }
  }

  @media (prefers-reduced-motion: reduce) {
    .login-card { animation: none; }
    .login-btn:hover { transform: none; }
  }
</style>
