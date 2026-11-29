<template>
  <div>
    <el-card shadow="never" class="filter-bar">
      <el-button type="danger" plain @click="openCreate">新增管理员</el-button>
      <span class="hint" style="margin-left: 12px">
        超级管理员可维护账号与角色；普通管理员只能在右上角修改自己的密码
      </span>
    </el-card>

    <el-card shadow="never">
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="登录账号" min-width="180">
          <template #default="{ row }">
            <span>{{ row.username }}</span>
            <el-tag v-if="row.current" size="small" type="success" style="margin-left: 8px">当前登录</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="displayName" label="显示名称" min-width="130" />
        <el-table-column label="角色" width="130">
          <template #default="{ row }">
            <el-tag :type="row.role === 1 ? 'danger' : 'info'" size="small">
              {{ row.role === 1 ? '超级管理员' : '普通管理员' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="openReset(row)">重置密码</el-button>
            <el-button link type="danger" :disabled="row.current" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增 / 编辑：编辑时不包含密码，密码走单独的“重置密码” -->
    <el-dialog v-model="editVisible" :title="editingId ? '编辑管理员' : '新增管理员'" width="460px">
      <el-form :model="form" label-width="88px">
        <el-form-item label="登录账号" required>
          <el-input v-model="form.username" maxlength="50" placeholder="登录账号，全局唯一" />
        </el-form-item>
        <el-form-item label="显示名称" required>
          <el-input v-model="form.displayName" maxlength="50" placeholder="用于发布记录的操作人" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password maxlength="32" placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="角色">
          <el-radio-group v-model="form.role">
            <el-radio :value="0">普通管理员</el-radio>
            <el-radio :value="1">超级管理员</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码：重置他人密码会让其已登录会话立即失效 -->
    <el-dialog v-model="resetVisible" title="重置密码" width="430px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px"
        :title="`将为「${resetTarget?.username || ''}」设置新密码，该账号已登录的会话会立即失效。`" />
      <el-input v-model="newPassword" type="password" show-password maxlength="32" placeholder="新密码，至少 6 位" />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="doReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
  import { onMounted, reactive, ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { adminUserApi } from '../api'

  const list = ref([])
  const loading = ref(false)

  const editVisible = ref(false)
  const saving = ref(false)
  const editingId = ref(null)
  const form = reactive({ username: '', displayName: '', password: '', role: 0 })

  const resetVisible = ref(false)
  const resetting = ref(false)
  const resetTarget = ref(null)
  const newPassword = ref('')

  async function load() {
    loading.value = true
    try {
      list.value = await adminUserApi.list()
    } finally {
      loading.value = false
    }
  }

  function openCreate() {
    editingId.value = null
    Object.assign(form, { username: '', displayName: '', password: '', role: 0 })
    editVisible.value = true
  }

  function openEdit(row) {
    editingId.value = row.id
    Object.assign(form, {
      username: row.username,
      displayName: row.displayName,
      password: '',
      role: row.role
    })
    editVisible.value = true
  }

  async function save() {
    if (!form.username.trim() || !form.displayName.trim()) {
      ElMessage.warning('账号与显示名称不能为空')
      return
    }
    if (!editingId.value && form.password.length < 6) {
      ElMessage.warning('初始密码至少 6 位')
      return
    }
    saving.value = true
    try {
      if (editingId.value) {
        await adminUserApi.update(editingId.value, {
          username: form.username.trim(),
          displayName: form.displayName.trim(),
          role: form.role
        })
        // 改的是自己：同步顶栏显示名，避免信息不一致
        const target = list.value.find((item) => item.id === editingId.value)
        if (target && target.current) {
          localStorage.setItem('shuqi_admin_name', form.displayName.trim())
          window.dispatchEvent(new Event('admin-profile-updated'))
        }
        ElMessage.success('已保存')
      } else {
        await adminUserApi.create({
          username: form.username.trim(),
          displayName: form.displayName.trim(),
          password: form.password,
          role: form.role
        })
        ElMessage.success('已新增')
      }
      editVisible.value = false
      load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      saving.value = false
    }
  }

  function openReset(row) {
    resetTarget.value = row
    newPassword.value = ''
    resetVisible.value = true
  }

  async function doReset() {
    if (newPassword.value.length < 6) {
      ElMessage.warning('新密码至少 6 位')
      return
    }
    resetting.value = true
    try {
      await adminUserApi.resetPassword(resetTarget.value.id, newPassword.value)
      ElMessage.success('密码已重置')
      resetVisible.value = false
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      resetting.value = false
    }
  }

  async function remove(row) {
    await ElMessageBox.confirm(`确认删除管理员「${row.username}」？`, '删除管理员', { type: 'warning' })
    try {
      await adminUserApi.remove(row.id)
      ElMessage.success('已删除')
      load()
    } catch (e) {
      /* 拦截器已提示 */
    }
  }

  /** LocalDateTime 返回 ISO 格式，列表展示成 yyyy-MM-dd HH:mm */
  function formatTime(value) {
    if (!value) return ''
    return String(value).replace('T', ' ').slice(0, 16)
  }

  onMounted(() => { load() })
</script>
