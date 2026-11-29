<template>
  <div>
    <el-card shadow="never" class="filter-bar">
      <el-input v-model="keyword" placeholder="姓名 / 简介关键词" clearable style="width: 220px" />
      <el-select v-model="status" placeholder="状态" clearable style="width: 130px">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
        <el-option label="已下架" :value="2" />
      </el-select>
      <el-button type="danger" plain @click="$router.push('/inheritors/new')">新增传承人</el-button>
    </el-card>

    <el-card shadow="never">
      <el-table :data="pagedList" v-loading="loading" stripe
        empty-text="暂无传承人资料，点击右上角「新增传承人」创建">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column label="照片" width="90">
          <template #default="{ row }">
            <el-image v-if="row.photoUrl" :src="fullUrl(row.photoUrl)" fit="cover"
              style="width: 48px; height: 48px; border-radius: 50%"
              :preview-src-list="[fullUrl(row.photoUrl)]" preview-teleported />
          </template>
        </el-table-column>
        <el-table-column prop="name" label="姓名" width="120" />
        <el-table-column label="简介" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ plain(row.intro) }}</template>
        </el-table-column>
        <el-table-column prop="source" label="资料来源" min-width="140" show-overflow-tooltip />
        <el-table-column label="审核" width="90">
          <template #default="{ row }">
            <el-tag :type="row.auditStatus === 1 ? 'success' : 'warning'" size="small">
              {{ row.auditStatus === 1 ? '已审核' : '未审核' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push('/inheritors/' + row.id + '/edit')">编辑</el-button>
            <el-button link type="success" @click="audit(row)">审核</el-button>
            <el-button link type="warning" @click="publish(row)">发布</el-button>
            <el-button link type="danger" v-if="row.status === 1" @click="offShelf(row)">下架</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination background layout="prev, pager, next, total, sizes" :total="filteredList.length"
        v-model:page-size="pageSize" :page-sizes="[10, 20, 50]" v-model:current-page="pageNum"
        style="margin-top: 16px" />
    </el-card>

    <el-dialog v-model="publishVisible" title="发布传承人" width="480px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px"
        title="发布校验：姓名/简介/照片/资料来源 + 审核通过（5.2 / D-20）" />
      <el-input v-model="publishSummary" type="textarea" :rows="3" placeholder="修改内容说明（必填）" />
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">确认发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
  import { computed, onMounted, ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { useRouter } from 'vue-router'
  import { inheritorApi } from '../api'
  import { fullUrl } from '../api/http'

  const router = useRouter()
  const list = ref([])
  const loading = ref(false)
  const publishing = ref(false)
  // 列表接口为全量返回，关键词与状态在前端过滤（数据量为演示级，够用）
  const keyword = ref('')
  const status = ref(null)
  const pageNum = ref(1)
  const pageSize = ref(10)

  const filteredList = computed(() => list.value.filter((p) => {
    if (status.value !== null && status.value !== '' && p.status !== status.value) return false
    if (keyword.value) {
      const kw = keyword.value.toLowerCase()
      const hit = String(p.name || '').toLowerCase().includes(kw) ||
        plain(p.intro).toLowerCase().includes(kw)
      if (!hit) return false
    }
    return true
  }))
  const pagedList = computed(() => {
    const start = (pageNum.value - 1) * pageSize.value
    return filteredList.value.slice(start, start + pageSize.value)
  })

  const publishVisible = ref(false)
  const publishSummary = ref('')
  let publishTarget = null

  function statusLabel(s) {
    return { 0: '草稿', 1: '已发布', 2: '已下架' }[s] || s
  }
  function statusType(s) {
    return { 0: 'info', 1: 'success', 2: 'danger' }[s] || 'info'
  }
  function plain(html) {
    return String(html || '').replace(/<[^>]+>/g, ' ').trim()
  }

  async function load() {
    loading.value = true
    try {
      list.value = (await inheritorApi.list()) || []
    } finally {
      loading.value = false
    }
  }

  function audit(row) {
    const action = row.auditStatus === 1 ? '撤销审核' : '审核通过'
    ElMessageBox.confirm(`确认对传承人「${row.name}」执行：${action}？`, '简单自审', { type: 'warning' })
      .then(async () => {
        await inheritorApi.audit(row.id, row.auditStatus !== 1)
        ElMessage.success('已更新审核状态')
        load()
      })
      .catch(() => {})
  }

  function publish(row) {
    publishTarget = row
    publishSummary.value = ''
    publishVisible.value = true
  }

  async function doPublish() {
    if (!publishSummary.value.trim()) {
      ElMessage.warning('修改内容说明必填（7.14）')
      return
    }
    publishing.value = true
    try {
      await inheritorApi.publish(publishTarget.id, publishSummary.value.trim())
      ElMessage.success('发布成功')
      publishVisible.value = false
      load()
    } catch (e) { /* 拦截器已提示 */ } finally {
      publishing.value = false
    }
  }

  async function offShelf(row) {
    await ElMessageBox.confirm(`下架「${row.name}」？`, '下架', { type: 'warning' })
    await inheritorApi.offShelf(row.id)
    ElMessage.success('已下架')
    load()
  }

  async function remove(row) {
    await ElMessageBox.confirm(`删除传承人「${row.name}」？`, '删除', { type: 'warning' })
    await inheritorApi.remove(row.id)
    ElMessage.success('已删除')
    load()
  }

  onMounted(() => { load() })
</script>

<style scoped>
  /* 筛选条样式统一在 styles/admin.scss */
</style>
