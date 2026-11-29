<template>
  <div>
    <el-card shadow="never" class="filter-bar">
      <el-radio-group v-model="pageCode" @change="load">
        <el-radio-button value="index">首页（轮播 / 品牌语）</el-radio-button>
        <el-radio-button value="exhibition">云展馆（舞台标题）</el-radio-button>
      </el-radio-group>
      <span class="tip" style="margin-left: 14px">
        线上版本：<b>v{{ onlineVersion }}</b>　未配置的字段，小程序按内置默认展示
      </span>
    </el-card>

    <el-card shadow="never" v-loading="loading">
      <!-- 首页：品牌语 + 轮播 -->
      <template v-if="pageCode === 'index'">
        <el-divider content-position="left">品牌主视觉（第一屏轮播位）</el-divider>
        <el-form label-width="90px" style="max-width: 640px">
          <el-form-item label="顶部小字">
            <el-input v-model="brand.eyebrow" maxlength="60" placeholder="如：SHU QI YUN GUAN · DIGITAL EXHIBITION" />
          </el-form-item>
          <el-form-item label="主标题">
            <el-input v-model="brand.title" maxlength="30" placeholder="如：蜀 漆 云 馆" />
          </el-form-item>
          <el-form-item label="副标题">
            <el-input v-model="brand.sub" maxlength="100" placeholder="一句话说明展馆定位" />
          </el-form-item>
        </el-form>

        <el-divider content-position="left">
          章节轮播（{{ slides.length }} 张；留空封面时自动回落到「有封面的前 3 个章节」）
        </el-divider>
        <el-empty v-if="!slides.length" description="暂无自定义轮播，小程序按章节封面自动生成"
          image-size="80">
          <el-button type="primary" plain @click="addSlide">添加轮播项</el-button>
        </el-empty>
        <el-card v-for="(s, i) in slides" :key="i" shadow="never" class="slide-card">
          <div class="slide-head">
            <b>轮播 {{ i + 1 }}</b>
            <span>
              <el-button link type="info" :disabled="i === 0" @click="moveSlide(i, -1)">上移</el-button>
              <el-button link type="info" :disabled="i === slides.length - 1" @click="moveSlide(i, 1)">下移</el-button>
              <el-button link type="danger" @click="slides.splice(i, 1)">移除</el-button>
            </span>
          </div>
          <el-form label-width="90px" style="max-width: 640px">
            <el-form-item label="顶部小字">
              <el-input v-model="s.eyebrow" maxlength="60" />
            </el-form-item>
            <el-form-item label="标题">
              <el-input v-model="s.title" maxlength="30" />
            </el-form-item>
            <el-form-item label="副标题">
              <el-input v-model="s.sub" maxlength="100" />
            </el-form-item>
            <el-form-item label="封面图">
              <el-upload :action="uploadConfig.action" :headers="uploadConfig.headers()" :show-file-list="false"
                accept="image/*" :before-upload="(f) => beforeImageUpload(f)" :on-success="(resp) => onCoverSuccess(resp, s)">
                <el-button size="small" type="primary" plain>上传封面</el-button>
              </el-upload>
              <el-image v-if="s.cover" :src="fullUrl(s.cover)" fit="cover"
                style="width: 120px; height: 72px; margin-left: 12px; border-radius: 8px" />
              <el-button v-if="s.cover" link type="danger" style="margin-left: 8px"
                @click="s.cover = ''">移除</el-button>
            </el-form-item>
            <el-form-item label="跳转章节">
              <el-select v-model="s.chapterId" clearable filterable placeholder="不选 = 展示用，不可跳章节"
                style="width: 100%">
                <el-option v-for="c in chapters" :key="c.id" :value="c.id"
                  :label="`#${c.sortOrder} ${c.title}`" />
              </el-select>
            </el-form-item>
          </el-form>
        </el-card>
        <el-button v-if="slides.length" plain @click="addSlide">继续添加轮播项</el-button>
      </template>

      <!-- 云展馆：舞台标题 -->
      <template v-else>
        <el-divider content-position="left">鉴赏舞台标题（深色展厅顶部）</el-divider>
        <el-form label-width="90px" style="max-width: 640px">
          <el-form-item label="顶部小字">
            <el-input v-model="banner.eyebrow" maxlength="60" placeholder="留空显示默认「鉴赏 · 必看」" />
          </el-form-item>
          <el-form-item label="主标题">
            <el-input v-model="banner.title" maxlength="30" placeholder="留空显示默认" />
          </el-form-item>
          <el-form-item label="副标题">
            <el-input v-model="banner.sub" maxlength="100" />
          </el-form-item>
        </el-form>
      </template>

      <div style="margin-top: 20px; display: flex; gap: 10px">
        <el-button type="primary" :loading="saving" @click="saveDraft">保存草稿</el-button>
        <el-button type="warning" @click="publishDialog = true">发布到小程序</el-button>
        <el-button @click="openVersions">版本记录</el-button>
        <el-button @click="load">重置</el-button>
      </div>
      <div class="hint" style="margin-top: 10px">
        发布后小程序端立即生效（下次进入页面时读取）；历史版本可随时回滚。
      </div>
    </el-card>

    <!-- 发布 -->
    <el-dialog v-model="publishDialog" title="发布页面配置" width="480px">
      <el-input v-model="publishSummary" type="textarea" :rows="3" placeholder="修改内容说明（必填，记入版本记录）" />
      <template #footer>
        <el-button @click="publishDialog = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <!-- 版本记录：仅查看 + 回滚入口 -->
    <el-dialog v-model="versionsVisible" title="版本记录" width="760px">
      <el-table :data="versions" size="small" max-height="300" empty-text="该页面还没有发布过任何版本">
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="modifySummary" label="修改内容" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ recordStatus(row.publishStatus) }}</template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作人" width="100" />
        <el-table-column label="发布时间" width="150">
          <template #default="{ row }">{{ (row.publishTime || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewSnapshot(row)">查看</el-button>
            <el-button link type="warning" @click="doRollback(row)">回滚</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 版本快照查看：当前线上与所选版本并排（版本对比的轻量实现） -->
    <el-dialog v-model="snapshotVisible" :title="`版本快照对比 · v${snapshotVersion || '-'}`" width="860px">
      <el-row :gutter="16">
        <el-col :span="12">
          <div class="snap-title">当前线上（v{{ onlineVersion }}）</div>
          <pre class="snap-box">{{ pretty(onlineConfig) || '（空，走静态默认）' }}</pre>
        </el-col>
        <el-col :span="12">
          <div class="snap-title">所选版本（v{{ snapshotVersion }}）</div>
          <pre class="snap-box">{{ pretty(snapshotConfig) || '（空）' }}</pre>
        </el-col>
      </el-row>
    </el-dialog>
  </div>
</template>

<script setup>
  import { computed, onMounted, reactive, ref } from 'vue'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { chapterApi, pageConfigApi, uploadConfig } from '../api'
  import { fullUrl } from '../api/http'
  import { beforeImageUpload } from '../utils/form-shared'

  const pageCode = ref('index')
  const loading = ref(false)
  const saving = ref(false)
  const publishing = ref(false)

  const brand = reactive({ eyebrow: '', title: '', sub: '' })
  const slides = ref([])
  const banner = reactive({ eyebrow: '', title: '', sub: '' })
  const onlineVersion = ref(0)
  const onlineConfig = ref(null)
  const chapters = ref([])

  const publishDialog = ref(false)
  const publishSummary = ref('')

  const versionsVisible = ref(false)
  const versions = ref([])
  const snapshotVisible = ref(false)
  const snapshotVersion = ref(null)
  const snapshotConfig = ref(null)

  function recordStatus(s) {
    return { 0: '发布中', 1: '发布成功', 2: '发布失败' }[s] || s
  }

  function pretty(value) {
    return value ? JSON.stringify(value, null, 2) : ''
  }

  /** 后端返回的草稿结构 → 表单状态（仅取已知字段，规避白名单外的历史数据） */
  function applyDraft(draft) {
    brand.eyebrow = ''
    brand.title = ''
    brand.sub = ''
    slides.value = []
    banner.eyebrow = ''
    banner.title = ''
    banner.sub = ''
    if (!draft) return
    if (pageCode.value === 'index') {
      const b = draft.brand || {}
      brand.eyebrow = b.eyebrow || ''
      brand.title = b.title || ''
      brand.sub = b.sub || ''
      slides.value = (draft.slides || []).map((s) => ({
        eyebrow: s.eyebrow || '', title: s.title || '', sub: s.sub || '',
        cover: s.cover || '', chapterId: s.chapterId ?? null
      }))
    } else {
      const b = draft.banner || {}
      banner.eyebrow = b.eyebrow || ''
      banner.title = b.title || ''
      banner.sub = b.sub || ''
    }
  }

  /** 表单状态 → 提交结构：空段落不下发（后端按白名单校验） */
  function buildDraft() {
    if (pageCode.value === 'index') {
      const draft = {}
      if (brand.eyebrow || brand.title || brand.sub) {
        draft.brand = { eyebrow: brand.eyebrow || '', title: brand.title || '', sub: brand.sub || '' }
      }
      if (slides.value.length) {
        draft.slides = slides.value.map((s) => {
          const item = { eyebrow: s.eyebrow || '', title: s.title || '', sub: s.sub || '' }
          if (s.cover) item.cover = s.cover
          if (s.chapterId) item.chapterId = s.chapterId
          return item
        })
      }
      return draft
    }
    const draft = {}
    if (banner.eyebrow || banner.title || banner.sub) {
      draft.banner = { eyebrow: banner.eyebrow || '', title: banner.title || '', sub: banner.sub || '' }
    }
    return draft
  }

  async function load() {
    loading.value = true
    try {
      const overview = await pageConfigApi.get(pageCode.value)
      applyDraft(overview.draftConfig)
      onlineVersion.value = overview.onlineVersion || 0
      onlineConfig.value = overview.onlineConfig || null
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      loading.value = false
    }
  }

  async function saveDraft() {
    saving.value = true
    try {
      await pageConfigApi.saveDraft(pageCode.value, buildDraft())
      ElMessage.success('草稿已保存')
      load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      saving.value = false
    }
  }

  async function doPublish() {
    if (!publishSummary.value.trim()) {
      ElMessage.warning('修改内容说明必填（7.14）')
      return
    }
    publishing.value = true
    try {
      await pageConfigApi.publish(pageCode.value, publishSummary.value.trim())
      ElMessage.success('发布成功，小程序端已生效')
      publishDialog.value = false
      publishSummary.value = ''
      load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      publishing.value = false
    }
  }

  async function openVersions() {
    versionsVisible.value = true
    versions.value = []
    try {
      versions.value = (await pageConfigApi.versions(pageCode.value)) || []
    } catch (e) { /* 拦截器已提示 */ }
  }

  /** 查看某版本快照，并与当前线上并排对比 */
  function viewSnapshot(row) {
    snapshotVersion.value = row.version
    try {
      snapshotConfig.value = row.snapshot ? JSON.parse(row.snapshot) : null
    } catch (e) {
      snapshotConfig.value = null
    }
    snapshotVisible.value = true
  }

  /** 回滚：快照写回草稿并作为新版本发布（后端完成），确认时补充回滚说明 */
  function doRollback(row) {
    ElMessageBox.prompt(`回滚到 v${row.version} 将覆盖当前线上配置并发布为新版本。请输入回滚说明：`,
      '版本回滚', { inputPlaceholder: '如：恢复上一版轮播文案', inputValue: '回滚到 v' + row.version })
      .then(async (result) => {
        await pageConfigApi.rollback(pageCode.value, row.version, result.value.trim())
        ElMessage.success('已回滚并发布为新版本')
        versionsVisible.value = false
        load()
      })
      .catch(() => {})
  }

  function addSlide() {
    slides.value.push({ eyebrow: '', title: '', sub: '', cover: '', chapterId: null })
  }

  function moveSlide(i, dir) {
    const target = i + dir
    if (target < 0 || target >= slides.value.length) return
    const arr = slides.value
    ;[arr[i], arr[target]] = [arr[target], arr[i]]
  }

  function onCoverSuccess(resp, slide) {
    if (resp && resp.code === 0 && resp.data && resp.data.url) {
      slide.cover = resp.data.url
    } else {
      ElMessage.error((resp && resp.msg) || '上传失败')
    }
  }

  onMounted(async () => {
    load()
    try { chapters.value = (await chapterApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { /* 略 */ }
  })
</script>

<style scoped>
  /* .block / .hint / .tip 统一在 styles/admin.scss */
  .slide-card { margin-bottom: 12px; background: #faf7f1; border: 1px solid #eee0cb; }
  .slide-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
  .snap-title { font-size: 12px; color: #6b5b48; margin-bottom: 6px; }
  .snap-box {
    margin: 0; padding: 10px; max-height: 380px; overflow: auto;
    background: #faf7f1; border: 1px solid #eee0cb; border-radius: 8px;
    font-size: 12px; line-height: 1.7; white-space: pre-wrap; word-break: break-all;
  }
</style>
