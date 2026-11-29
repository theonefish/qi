<template>
  <div>
    <!-- 数据加载失败：卡片与图表都无法渲染时给重试入口 -->
    <el-card v-if="loadFailed" shadow="never" class="block">
      <el-empty description="统计数据加载失败，请检查网络后重试">
        <el-button type="primary" @click="load(true)">重新加载</el-button>
      </el-empty>
    </el-card>

    <template v-else>
      <!-- 总览卡片（ADM-02）；访客数为全生命周期累计口径 -->
      <el-row :gutter="16" class="stat-row" v-loading="loading">
        <el-col :xs="12" :sm="8" :md="6" :lg="4" :xl="3" v-for="card in cards" :key="card.label">
          <el-card shadow="never" class="stat-card">
            <div class="stat-num">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 章节维度行为统计（ADM-11）：表格 + 转化率 + 条形图 -->
      <el-card shadow="never" class="block">
        <template #header>章节参观行为（进入 / 节点浏览 / 完成 / 回到主线）</template>
        <el-row :gutter="16">
          <el-col :span="14">
            <el-table :data="chapterStats" size="small" stripe
              empty-text="暂无章节行为数据（小程序端产生访问后展示）">
              <el-table-column prop="chapterId" label="ID" width="64" />
              <el-table-column prop="title" label="章节" min-width="160" show-overflow-tooltip />
              <el-table-column prop="enterCount" label="进入" width="80" />
              <el-table-column prop="viewNodeCount" label="节点浏览" width="90" />
              <el-table-column prop="completeCount" label="完成" width="80" />
              <el-table-column prop="backMainCount" label="回主线" width="80" />
              <el-table-column label="完成转化率" width="100">
                <template #default="{ row }">{{ conversionRate(row) }}</template>
              </el-table-column>
            </el-table>
          </el-col>
          <el-col :span="10">
            <div ref="chapterChartEl" class="chart-box" />
          </el-col>
        </el-row>
      </el-card>

      <!-- 分支决策分析（后续功能规划第 5 项）：编排 → 收集 choose_branch → 分析 → 再编排 -->
      <el-card shadow="never" class="block">
        <template #header>分支决策分析（每个分支节点的选项被选次数，choose_branch 已实测入库）</template>
        <div v-if="branchStats.length" ref="branchChartEl" class="chart-box chart-tall" />
        <el-empty v-else description="暂无分支选择数据：含分支的章节被参观后，此处展示各选项的受欢迎程度" />
      </el-card>

      <!-- 关联跳转 Top 50（后端 /admin/stats/relations 已有，本次接入展示） -->
      <el-card shadow="never" class="block">
        <template #header>关联跳转 Top 50（7.11：按来源章节与目标内容统计）</template>
        <el-table :data="relationStats" size="small" stripe empty-text="暂无关联跳转数据">
          <el-table-column prop="chapterId" label="来源章节 ID" width="110" />
          <el-table-column label="目标类型" width="110">
            <template #default="{ row }">{{ relationTargetLabel(row.targetType) }}</template>
          </el-table-column>
          <el-table-column prop="targetId" label="目标 ID" width="90" />
          <el-table-column prop="count" label="跳转次数" width="100" />
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup>
  import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
  import { statsApi } from '../api'

  // echarts 按需动态加载：独立 chunk，不拖慢后台首屏
  let echarts = null
  async function ensureEcharts() {
    if (!echarts) echarts = await import('echarts')
    return echarts
  }

  const overview = ref({})
  const chapterStats = ref([])
  const branchStats = ref([])
  const relationStats = ref([])
  const loading = ref(false)
  const loadFailed = ref(false)

  const chapterChartEl = ref(null)
  const branchChartEl = ref(null)
  let chapterChart = null
  let branchChart = null

  function relationTargetLabel(t) {
    return { chapter: '章节', artifact: '藏品', craft: '工艺', inheritor: '传承人' }[t] || t
  }

  /** 完成转化率：完成次数 / 进入次数（进入为 0 时不展示，避免误导） */
  function conversionRate(row) {
    if (!row.enterCount) return '-'
    return Math.round((row.completeCount / row.enterCount) * 100) + '%'
  }

  const cards = computed(() => {
    const o = overview.value
    return [
      { label: '已发布章节', value: o.publishedChapters ?? '-' },
      { label: '已发布藏品', value: o.publishedArtifacts ?? '-' },
      { label: '草稿藏品', value: o.draftArtifacts ?? '-' },
      { label: '已发布工艺', value: o.publishedCrafts ?? '-' },
      { label: '已发布传承人', value: o.publishedInheritors ?? '-' },
      { label: '到访访客数（累计）', value: o.visitorCount ?? '-' },
      { label: '今日行为事件', value: o.todayEventCount ?? '-' }
    ]
  })

  /** 章节行为条形图：进入 vs 完成，直观展示漏斗损耗 */
  async function renderChapterChart() {
    if (!chapterChartEl.value) return
    const lib = await ensureEcharts()
    if (!chapterChart) chapterChart = lib.init(chapterChartEl.value)
    const titles = chapterStats.value.map((c) =>
      c.title && c.title.length > 8 ? c.title.slice(0, 8) + '…' : (c.title || '#' + c.chapterId))
    chapterChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['进入次数', '完成次数'], top: 0 },
      grid: { left: 8, right: 16, top: 32, bottom: 8, containLabel: true },
      xAxis: { type: 'category', data: titles, axisLabel: { interval: 0, rotate: 24 } },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        { name: '进入次数', type: 'bar', barMaxWidth: 26, itemStyle: { color: '#a75c42' },
          data: chapterStats.value.map((c) => c.enterCount) },
        { name: '完成次数', type: 'bar', barMaxWidth: 26, itemStyle: { color: '#e8c99a' },
          data: chapterStats.value.map((c) => c.completeCount) }
      ]
    })
  }

  /** 分支决策横向条形图：每个「分支节点 · 选项」一条，按次数倒序取前 15 */
  async function renderBranchChart() {
    if (!branchChartEl.value) return
    const lib = await ensureEcharts()
    if (!branchChart) branchChart = lib.init(branchChartEl.value)
    const rows = [...branchStats.value]
      .sort((a, b) => b.count - a.count)
      .slice(0, 15)
      .reverse() // 横向条形图 y 轴自下而上渲染，反转后次数最多的在最上
    const labels = rows.map((r) => {
      const node = r.nodeTitle || ('#' + r.nodeId)
      return `${node} · ${r.label || '选项 #' + r.choiceId}`
    })
    branchChart.setOption({
      tooltip: {
        trigger: 'item',
        formatter: (p) => {
          const r = rows[p.dataIndex]
          return `${r.chapterTitle || '章节 #' + r.chapterId}<br/>${p.name}：<b>${r.count}</b> 次`
        }
      },
      grid: { left: 8, right: 24, top: 8, bottom: 8, containLabel: true },
      xAxis: { type: 'value', minInterval: 1 },
      yAxis: { type: 'category', data: labels, axisLabel: { width: 150, overflow: 'truncate' } },
      series: [{
        type: 'bar', barMaxWidth: 16, itemStyle: { color: '#9c4939' },
        data: rows.map((r) => r.count)
      }]
    })
  }

  function disposeCharts() {
    if (chapterChart) { chapterChart.dispose(); chapterChart = null }
    if (branchChart) { branchChart.dispose(); branchChart = null }
  }

  function handleResize() {
    chapterChart && chapterChart.resize()
    branchChart && branchChart.resize()
  }

  async function load(reset) {
    if (reset) loadFailed.value = false
    loading.value = true
    try {
      overview.value = (await statsApi.overview()) || {}
      chapterStats.value = (await statsApi.chapters()) || []
      branchStats.value = (await statsApi.branches()) || []
      relationStats.value = (await statsApi.relations()) || []
      loadFailed.value = false
      await nextTick()
      renderChapterChart()
      if (branchStats.value.length) renderBranchChart()
      else if (branchChart) { branchChart.dispose(); branchChart = null }
    } catch (e) {
      // 与拦截器提示并行：页面级失败态给重试入口
      loadFailed.value = true
    } finally {
      loading.value = false
    }
  }

  onMounted(() => {
    load(true)
    window.addEventListener('resize', handleResize)
  })
  onBeforeUnmount(() => {
    window.removeEventListener('resize', handleResize)
    disposeCharts()
  })
</script>

<style scoped>
  /* 统计卡样式统一在 styles/admin.css */
  .block { margin-top: var(--sp-2); }
  /* gutter 只给水平间距，换行后需补行距；卡片自身不再留底边距 */
  .stat-row .el-col { margin-bottom: var(--sp-4); }
  .stat-row .el-col > .stat-card { margin-bottom: 0; height: 100%; }
  .chart-box { height: 280px; }
  .chart-tall { height: 360px; }
</style>
