<template>
  <el-container class="layout">
    <el-aside width="232px" class="aside">
      <div class="logo">蜀漆云馆</div>
      <div class="logo-sub">内容管理后台</div>
      <el-menu :default-active="$route.path" router class="menu">
        <el-menu-item index="/overview">数据总览</el-menu-item>
        <el-menu-item index="/chapters">章节管理</el-menu-item>
        <el-menu-item index="/artifacts">藏品管理</el-menu-item>
        <el-menu-item index="/categories">类别字典</el-menu-item>
        <el-menu-item index="/crafts">工艺管理</el-menu-item>
        <el-menu-item index="/inheritors">传承人管理</el-menu-item>
        <el-sub-menu index="culture">
          <template #title>文化资料</template>
          <el-menu-item index="/terms">专业术语</el-menu-item>
          <el-menu-item index="/events">历史事件</el-menu-item>
          <el-menu-item index="/motifs">纹饰资料</el-menu-item>
        </el-sub-menu>
        <el-menu-item index="/media">媒体资源</el-menu-item>
        <el-menu-item index="/products">文创商品</el-menu-item>
        <el-menu-item index="/page-configs">页面配置</el-menu-item>
        <el-menu-item index="/feedbacks">意见反馈</el-menu-item>
        <el-menu-item v-if="superAdmin" index="/users">管理员账号</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span class="page-title">{{ $route.meta.title }}</span>
        <div class="header-right">
          <el-tag v-if="superAdmin" size="small" type="danger" effect="plain">超级管理员</el-tag>
          <span class="admin-name">{{ adminName }}</span>
          <el-button link type="primary" @click="openPasswordDialog">修改密码</el-button>
          <el-button link type="danger" @click="onLogout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <!-- 按路径加 key：章节编辑等同一路由不同 id 的页面必须重建，
             否则组件实例被复用，仍显示上一个章节的数据 -->
        <router-view :key="route.path" />
      </el-main>
    </el-container>

    <!-- 修改自己的登录密码：所有管理员可用 -->
    <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
      <el-form :model="pwdForm" label-width="84px">
        <el-form-item label="原密码" required>
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="pwdForm.newPassword" type="password" show-password maxlength="32"
            placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password maxlength="32"
            placeholder="再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="savePassword">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
  import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { ElMessage } from 'element-plus'
  import { authApi } from '../api'
  import { getAdminName, clearSession, isSuperAdmin } from '../api/http'

  const router = useRouter()
  const route = useRoute()
  const superAdmin = computed(() => isSuperAdmin())

  // localStorage 不是响应式数据，改名后由子页面派发事件通知顶栏刷新
  const adminName = ref(getAdminName())
  function refreshAdminName() { adminName.value = getAdminName() }
  onMounted(() => window.addEventListener('admin-profile-updated', refreshAdminName))
  onUnmounted(() => window.removeEventListener('admin-profile-updated', refreshAdminName))

  const pwdVisible = ref(false)
  const pwdSaving = ref(false)
  const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

  function openPasswordDialog() {
    pwdForm.oldPassword = ''
    pwdForm.newPassword = ''
    pwdForm.confirmPassword = ''
    pwdVisible.value = true
  }

  async function savePassword() {
    if (!pwdForm.oldPassword || !pwdForm.newPassword) {
      ElMessage.warning('请填写原密码与新密码')
      return
    }
    if (pwdForm.newPassword.length < 6) {
      ElMessage.warning('新密码至少 6 位')
      return
    }
    if (pwdForm.newPassword !== pwdForm.confirmPassword) {
      ElMessage.warning('两次输入的新密码不一致')
      return
    }
    pwdSaving.value = true
    try {
      await authApi.changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
      ElMessage.success('密码已修改')
      pwdVisible.value = false
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      pwdSaving.value = false
    }
  }

  async function onLogout() {
    // 通知后端注销会话；失败也继续清理本地登录态
    try { await authApi.logout() } catch (e) { /* 拦截器已提示 */ }
    clearSession()
    router.push('/login')
  }
</script>

<style scoped>
  .layout { height: 100vh; }
  .aside {
    width: var(--aside-w) !important;
    background: #351b1b;
    color: #fbf0dd;
    overflow-y: auto;
    overflow-x: hidden;
    transition: width var(--t-base);
    box-shadow: 2px 0 12px rgba(40, 25, 20, .12);
  }
  .logo {
    text-align: center;
    padding: var(--sp-6) 0 var(--sp-1);
    font-size: 20px;
    letter-spacing: 6px;
    color: #f1e0ce;
    font-weight: 600;
  }
  .logo-sub {
    text-align: center;
    font-size: 11px;
    color: #d9c1a0;
    padding-bottom: var(--sp-4);
    border-bottom: 1px solid rgba(237, 213, 175, .18);
  }
  .menu {
    border-right: none;
    background: transparent;
    padding: var(--sp-2) var(--sp-2) var(--sp-4);
  }
  .menu :deep(.el-menu-item),
  .menu :deep(.el-sub-menu__title) {
    color: #e9d2b3;
    background: transparent;
    height: 44px;
    line-height: 44px;
    margin-bottom: 2px;
    border-radius: var(--r-sm);
    transition: background-color var(--t-fast), color var(--t-fast);
  }
  .menu :deep(.el-menu-item:hover),
  .menu :deep(.el-sub-menu__title:hover) {
    background: rgba(255, 245, 232, .08);
    color: #fff5e8;
  }
  .menu :deep(.el-menu-item.is-active) {
    color: #fff5e8;
    background: rgba(156, 73, 57, .55);
    box-shadow: inset 3px 0 0 var(--gold);
  }
  .menu :deep(.el-menu) { background: transparent; }
  .header {
    height: var(--header-h) !important;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 var(--main-pad);
    border-bottom: 1px solid var(--line);
    background: var(--paper2);
    position: sticky;
    top: 0;
    z-index: 10;
  }
  .page-title { font-size: 16px; font-weight: 600; color: var(--ink); letter-spacing: .5px; }
  .header-right { display: flex; align-items: center; gap: var(--sp-4); }
  .admin-name { font-size: 13px; color: var(--muted); }
  .main { background: var(--paper); padding: var(--main-pad); overflow-y: auto; }

  @media (max-width: 1280px) {
    .aside { width: 200px !important; }
  }
  @media (max-width: 1024px) {
    .aside { width: 168px !important; }
    .menu :deep(.el-menu-item),
    .menu :deep(.el-sub-menu__title) { font-size: 13px; }
    .main { padding: var(--sp-4); }
  }
</style>
