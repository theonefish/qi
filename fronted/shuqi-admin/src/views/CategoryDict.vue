<template>
  <div>
    <el-card shadow="never">
      <template #header>
        <div class="page-toolbar">
          <span class="page-toolbar__title">藏品类别字典（D-27：受控字典，藏品表单从此选择）</span>
          <div class="page-toolbar__actions">
            <el-button type="primary" size="small" @click="openCreate">新增类别</el-button>
          </div>
        </div>
      </template>
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="类别名称" min-width="180" />
        <el-table-column prop="sortOrder" label="排序" width="100" />
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增与编辑共用：类别名称 + 排序 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑类别' : '新增类别'" width="400px">
      <el-form label-width="76px">
        <el-form-item label="类别名称" required>
          <el-input v-model="form.name" maxlength="20" placeholder="如：漆器、漆画、漆盒" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" :step="1" />
          <span class="hint" style="margin-left: 10px">数字越小越靠前</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
  import { onMounted, reactive, ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { categoryApi } from '../api'

  const list = ref([])
  const loading = ref(false)
  const dialogVisible = ref(false)
  const saving = ref(false)
  const editingId = ref(null)
  const form = reactive({ name: '', sortOrder: 0 })

  async function load() {
    loading.value = true
    try {
      list.value = (await categoryApi.list()) || []
    } finally {
      loading.value = false
    }
  }

  function openCreate() {
    editingId.value = null
    form.name = ''
    form.sortOrder = 0
    dialogVisible.value = true
  }

  function openEdit(row) {
    editingId.value = row.id
    form.name = row.name
    form.sortOrder = row.sortOrder || 0
    dialogVisible.value = true
  }

  async function save() {
    const name = form.name.trim()
    if (!name) {
      ElMessage.warning('类别名称必填')
      return
    }
    saving.value = true
    try {
      const payload = { name, sortOrder: form.sortOrder }
      if (editingId.value) {
        await categoryApi.update(editingId.value, payload)
        ElMessage.success('已保存')
      } else {
        await categoryApi.create(payload)
        ElMessage.success('已新增')
      }
      dialogVisible.value = false
      load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      saving.value = false
    }
  }

  async function remove(row) {
    await ElMessageBox.confirm(`确认删除类别「${row.name}」？该类别下还有藏品时将无法删除。`, '删除', { type: 'warning' })
    try {
      await categoryApi.remove(row.id)
      ElMessage.success('已删除')
      load()
    } catch (e) {
      /* 拦截器已提示 */
    }
  }

  onMounted(() => { load() })
</script>
