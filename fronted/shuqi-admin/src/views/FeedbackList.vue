<template>
  <el-card shadow="never">
    <template #header>
      <div class="page-toolbar">
        <span class="page-toolbar__title">意见反馈（访客提交，回复后状态置为已回复）</span>
        <div class="page-toolbar__actions">
          <el-radio-group v-model="statusFilter" size="small" @change="load(true)">
            <el-radio-button :value="-1">全部</el-radio-button>
            <el-radio-button :value="0">待处理</el-radio-button>
            <el-radio-button :value="1">已回复</el-radio-button>
          </el-radio-group>
          <el-input v-model="keyword" size="small" placeholder="内容关键词" style="width: 180px" clearable
            @keyup.enter="load(true)" @clear="load(true)" />
          <el-button size="small" type="primary" @click="load(true)">查询</el-button>
        </div>
      </div>
    </template>

    <el-table :data="list" size="small" v-loading="loading" empty-text="暂无访客反馈">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="content" label="反馈内容" min-width="260" show-overflow-tooltip />
      <el-table-column prop="contact" label="联系方式" width="140" show-overflow-tooltip />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'warning'">
            {{ row.status === 1 ? '已回复' : '待处理' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="回复" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ row.reply || '—' }}</template>
      </el-table-column>
      <el-table-column prop="createTime" label="提交时间" width="160">
        <template #default="{ row }">{{ (row.createTime || '').replace('T', ' ').slice(0, 19) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openReply(row)">{{ row.status === 1 ? '修改回复' : '回复' }}</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="prev, pager, next, total, sizes" :total="total"
        v-model:page-size="pageSize" :page-sizes="[10, 20, 50]"
      v-model:current-page="pageNum" @current-change="load(false)" @size-change="load(true)"
      style="margin-top: 16px" />
  </el-card>

  <!-- 回复弹窗 -->
  <el-dialog v-model="replyVisible" :title="replyTarget && replyTarget.status === 1 ? '修改回复' : '回复反馈'"
    width="560px">
    <div v-if="replyTarget" style="margin-bottom: 14px">
      <div class="reply-quote">{{ replyTarget.content }}</div>
      <div class="hint" style="margin-top: 6px">
        访客：{{ replyTarget.contact || '未留联系方式' }} · {{ (replyTarget.createTime || '').replace('T', ' ').slice(0, 19) }}
      </div>
    </div>
    <el-input v-model="replyText" type="textarea" :rows="4" maxlength="500" show-word-limit
      placeholder="回复内容（1-500 字，将展示在小程序该访客的反馈记录中）" />
    <template #footer>
      <el-button @click="replyVisible = false">取消</el-button>
      <el-button type="primary" :loading="replying" @click="doReply">发送回复</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
  import { ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { feedbackApi } from '../api'

  const list = ref([])
  const total = ref(0)
  const pageNum = ref(1)
  const pageSize = ref(10)
  const statusFilter = ref(-1)
  const keyword = ref('')
  const loading = ref(false)

  const replyVisible = ref(false)
  const replyTarget = ref(null)
  const replyText = ref('')
  const replying = ref(false)

  async function load(reset) {
    if (reset) pageNum.value = 1
    loading.value = true
    try {
      const page = await feedbackApi.page({
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        status: statusFilter.value === -1 ? null : statusFilter.value,
        keyword: keyword.value || null
      })
      list.value = page.list || []
      total.value = page.total || 0
    } catch (e) { /* 拦截器已提示 */ } finally {
      loading.value = false
    }
  }

  function openReply(row) {
    replyTarget.value = row
    replyText.value = row.reply || ''
    replyVisible.value = true
  }

  async function doReply() {
    if (!replyText.value.trim()) {
      ElMessage.warning('回复内容不能为空')
      return
    }
    replying.value = true
    try {
      await feedbackApi.reply(replyTarget.value.id, replyText.value.trim())
      ElMessage.success('回复已发送')
      replyVisible.value = false
      load(false)
    } catch (e) { /* 拦截器已提示 */ } finally {
      replying.value = false
    }
  }

  async function remove(row) {
    await ElMessageBox.confirm(`删除这条反馈（提交于 ${(row.createTime || '').replace('T', ' ').slice(0, 19)}）？删除后不可恢复。`, '删除', { type: 'warning' })
    await feedbackApi.remove(row.id)
    ElMessage.success('已删除')
    load(false)
  }

  load(true)
</script>

<style scoped>
  .reply-quote {
    background: var(--paper3);
    border-left: 3px solid var(--red);
    border-radius: var(--r-sm);
    padding: var(--sp-3) var(--sp-4);
    font-size: 13px;
    color: var(--ink-2);
    line-height: 1.8;
  }
</style>
