<template>
  <div>
    <!-- 筛选条：名称 / 类别 / 状态（ADM-15） -->
    <el-card shadow="never" class="filter-bar">
      <el-input v-model="query.name" placeholder="商品名称" clearable @keyup.enter="load(true)" />
      <el-select v-model="query.categoryId" placeholder="全部类别" clearable>
        <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable>
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
        <el-option label="已下架" :value="2" />
      </el-select>
      <el-button type="primary" @click="load(true)">查询</el-button>
      <el-button @click="resetQuery">重置</el-button>
      <el-button type="info" plain @click="openCategories">类别字典</el-button>
      <el-button type="danger" plain @click="$router.push('/products/new')">新增商品</el-button>
    </el-card>

    <el-card shadow="never">
      <el-table :data="list" v-loading="loading" stripe empty-text="暂无文创商品，点击右上角「新增商品」创建">
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column label="主图" width="90">
          <template #default="{ row }">
            <el-image v-if="row.mainImageUrl" :src="fullUrl(row.mainImageUrl)" fit="cover"
              style="width: 56px; height: 48px; border-radius: 6px"
              :preview-src-list="[fullUrl(row.mainImageUrl)]" preview-teleported />
          </template>
        </el-table-column>
        <el-table-column prop="name" label="商品名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="类别" width="120">
          <template #default="{ row }">{{ categoryName(row.categoryId) }}</template>
        </el-table-column>
        <el-table-column prop="displayPrice" label="展示价格" width="110" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push('/products/' + row.id + '/edit')">编辑</el-button>
            <el-button link type="warning" v-if="row.status !== 1" @click="publish(row)">发布</el-button>
            <el-button link type="danger" v-if="row.status === 1" @click="offShelf(row)">下架</el-button>
            <el-button link type="info" @click="openRecords(row)">记录</el-button>
            <el-button link type="danger" @click="removeProduct(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination background layout="prev, pager, next, total, sizes" :total="total"
        v-model:page-size="pageSize" :page-sizes="[10, 20, 50]"
        v-model:current-page="pageNum" @current-change="load(false)" @size-change="load(true)"
        style="margin-top: 16px" />
    </el-card>

    <!-- 类别字典：受控字典，支持新增 / 改名排序 / 删除（占用校验在后端） -->
    <el-dialog v-model="categoriesVisible" title="商品类别字典" width="520px">
      <el-table :data="categories" size="small" max-height="260">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="类别名称" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button link type="primary" @click="editCategory(row)">编辑</el-button>
            <el-button link type="danger" @click="removeCategory(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="display: flex; gap: 10px; margin-top: 14px">
        <el-input v-model="newCategoryName" placeholder="新增类别名称" maxlength="20" @keyup.enter="addCategory" />
        <el-button type="primary" :loading="categorySaving" @click="addCategory">新增</el-button>
      </div>
      <template #footer>
        <el-button @click="categoriesVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发布：修改说明必填，写入发布记录（7.14） -->
    <el-dialog v-model="publishVisible" title="发布商品" width="480px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px"
        title="发布校验：名称、类别、主图、商品介绍、图片来源与授权、至少一种购买方式" />
      <el-input v-model="publishSummary" type="textarea" :rows="3" placeholder="修改内容说明（必填）" />
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <!-- 发布记录：仅查看 -->
    <el-dialog v-model="recordsVisible" title="发布记录（仅查看）" width="720px">
      <el-table :data="records" size="small" max-height="360">
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="modifySummary" label="修改内容" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ recordStatus(row.publishStatus) }}</template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作管理员" width="110" />
        <el-table-column prop="failReason" label="失败原因" min-width="120" show-overflow-tooltip />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
  import { onMounted, reactive, ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { productApi, productCategoryApi } from '../api'
  import { fullUrl } from '../api/http'

  const list = ref([])
  const total = ref(0)
  const pageNum = ref(1)
  const pageSize = ref(10)
  const loading = ref(false)

  // 查询条件与表格分页分离：重置时只清筛选，不影响当前页
  const query = reactive({ name: '', categoryId: null, status: null })
  const categories = ref([])

  const categoriesVisible = ref(false)
  const newCategoryName = ref('')
  const categorySaving = ref(false)

  const publishVisible = ref(false)
  const publishing = ref(false)
  const publishSummary = ref('')
  let publishTarget = null

  const recordsVisible = ref(false)
  const records = ref([])

  function statusLabel(s) {
    return { 0: '草稿', 1: '已发布', 2: '已下架' }[s] || s
  }
  function statusType(s) {
    return { 0: 'info', 1: 'success', 2: 'danger' }[s] || 'info'
  }
  function recordStatus(s) {
    return { 0: '发布中', 1: '发布成功', 2: '发布失败', 3: '回滚成功', 4: '回滚失败' }[s] || s
  }
  function categoryName(id) {
    const c = categories.value.find((x) => x.id === id)
    return c ? c.name : '—'
  }

  async function loadCategories() {
    try {
      categories.value = (await productCategoryApi.list()) || []
    } catch (e) { /* 拦截器已提示 */ }
  }

  async function load(reset) {
    if (reset) pageNum.value = 1
    loading.value = true
    try {
      const page = await productApi.page({
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        name: query.name || undefined,
        categoryId: query.categoryId || undefined,
        status: query.status === null || query.status === '' ? undefined : query.status
      })
      list.value = page.list || []
      total.value = page.total || 0
    } catch (e) { /* 拦截器已提示 */ } finally {
      loading.value = false
    }
  }

  function resetQuery() {
    query.name = ''
    query.categoryId = null
    query.status = null
    load(true)
  }

  function openCategories() {
    newCategoryName.value = ''
    categoriesVisible.value = true
    loadCategories()
  }

  async function addCategory() {
    const name = newCategoryName.value.trim()
    if (!name) {
      ElMessage.warning('请输入类别名称')
      return
    }
    categorySaving.value = true
    try {
      await productCategoryApi.create(name)
      ElMessage.success('类别已新增')
      newCategoryName.value = ''
      await loadCategories()
      load(false)
    } catch (e) { /* 拦截器已提示 */ } finally {
      categorySaving.value = false
    }
  }

  /** 编辑类别：prompt 改名与排序（字典项少，轻交互够用） */
  async function editCategory(row) {
    let value
    try {
      const result = await ElMessageBox.prompt(
        '修改类别名称与排序（数字小的排前面）', '编辑类别',
        {
          inputValue: row.name,
          inputPattern: /\S+/,
          inputErrorMessage: '名称不能为空',
          inputPlaceholder: '类别名称'
        }
      )
      value = result.value
    } catch (e) {
      return
    }
    try {
      await productCategoryApi.update(row.id, { name: value.trim(), sortOrder: row.sortOrder })
      ElMessage.success('类别已更新')
      await loadCategories()
      load(false)
    } catch (e) { /* 拦截器已提示 */ }
  }

  /** 删除类别：仍被商品占用时后端拒绝并提示 */
  async function removeCategory(row) {
    try {
      await ElMessageBox.confirm(`删除类别「${row.name}」？`, '删除类别', { type: 'warning' })
    } catch (e) {
      return
    }
    try {
      await productCategoryApi.remove(row.id)
      ElMessage.success('类别已删除')
      await loadCategories()
      load(false)
    } catch (e) { /* 占用提示由拦截器弹出 */ }
  }

  /** 删除商品（逻辑删除，关联一并清理） */
  async function removeProduct(row) {
    try {
      await ElMessageBox.confirm(
        `删除商品「${row.name}」？其关联关系将一并清理，不可恢复。`, '删除商品', { type: 'warning' }
      )
    } catch (e) {
      return
    }
    try {
      await productApi.remove(row.id)
      ElMessage.success('已删除')
      load(false)
    } catch (e) { /* 拦截器已提示 */ }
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
      await productApi.publish(publishTarget.id, publishSummary.value.trim())
      ElMessage.success('发布成功')
      publishVisible.value = false
      load(false)
    } catch (e) { /* 校验失败已由拦截器提示 */ } finally {
      publishing.value = false
    }
  }

  async function offShelf(row) {
    await ElMessageBox.confirm(`下架「${row.name}」？`, '下架', { type: 'warning' })
    await productApi.offShelf(row.id)
    ElMessage.success('已下架')
    load(false)
  }

  async function openRecords(row) {
    recordsVisible.value = true
    records.value = []
    try {
      records.value = (await productApi.publishRecords(row.id)) || []
    } catch (e) { /* 拦截器已提示 */ }
  }

  onMounted(() => {
    loadCategories()
    load(true)
  })
</script>

<style scoped>
  /* 筛选条与卡片间距统一在 styles/admin.css */
</style>
