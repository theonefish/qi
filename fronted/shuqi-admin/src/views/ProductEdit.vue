<template>
  <div>
    <el-row :gutter="20">
      <!-- ============ 左栏：编辑区 ============ -->
      <el-col :span="15">
        <el-card shadow="never" class="block">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>{{ productId ? '编辑商品' : '新增商品' }}</span>
              <div style="display: flex; gap: 10px">
                <el-button size="small" @click="$router.push('/products')">返回列表</el-button>
                <el-button size="small" @click="recordsVisible = true" v-if="productId">发布记录</el-button>
                <el-button size="small" type="info" plain @click="openRelations" v-if="productId">关联管理</el-button>
                <el-button size="small" type="warning" @click="publishDialog = true" v-if="productId">发布商品</el-button>
              </div>
            </div>
          </template>

          <el-form :model="form" :rules="rules" ref="formRef" label-width="110px">
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="商品名称" prop="name">
                  <el-input v-model="form.name" maxlength="100" />
                </el-form-item>
                <el-form-item label="商品类别" prop="categoryId">
                  <el-select v-model="form.categoryId" placeholder="选择类别（类别字典维护）" style="width: 100%">
                    <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="展示价格">
                  <el-input v-model="form.displayPrice" placeholder="选填，纯文本，如：￥128" maxlength="50" />
                </el-form-item>
                <el-form-item label="展示顺序">
                  <el-input-number v-model="form.sortOrder" :min="0" :max="9999" controls-position="right" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="主图" prop="mainImageUrl">
                  <el-upload :action="uploadConfig.action" :headers="uploadConfig.headers()" :show-file-list="false"
                    accept="image/*" :before-upload="(f) => beforeImageUpload(f)"
                    :on-success="onMainUpload" :on-error="() => ElMessage.error('上传失败')">
                    <el-button type="primary" plain>上传主图</el-button>
                  </el-upload>
                  <el-image v-if="form.mainImageUrl" :src="fullUrl(form.mainImageUrl)" fit="cover"
                    style="width: 120px; height: 90px; margin-left: 12px; border-radius: 8px" />
                  <el-button v-if="form.mainImageUrl" link type="danger" style="margin-left: 8px"
                    @click="removeMainImage">移除图片</el-button>
                </el-form-item>
                <el-form-item label="图片来源授权" prop="imageAuthNote">
                  <el-input v-model="form.imageAuthNote" placeholder="发布必填：图片来源与授权说明" maxlength="500" />
                </el-form-item>
                <el-form-item label="购买链接">
                  <el-input v-model="form.purchaseUrl" placeholder="http(s):// 开头，与联系方式二选一" />
                </el-form-item>
                <el-form-item label="商家联系方式">
                  <el-input v-model="form.contact" placeholder="联系方式或购买说明" maxlength="200" />
                </el-form-item>
              </el-col>
            </el-row>

            <!-- 图片组：竖版画廊常用多图，上传后可排序/移除 -->
            <el-form-item label="图片组">
              <div class="gallery">
                <div class="gallery-item" v-for="(img, i) in form.images" :key="img + '-' + i">
                  <el-image :src="fullUrl(img)" fit="cover" class="gallery-img"
                    :preview-src-list="[fullUrl(img)]" preview-teleported />
                  <span class="gallery-del" @click="removeImage(i)">×</span>
                  <span class="gallery-ops">
                    <span class="gallery-op" :class="{ off: i === 0 }" title="前移"
                      @click="moveImage(i, -1)">‹</span>
                    <span class="gallery-op" :class="{ off: i === form.images.length - 1 }" title="后移"
                      @click="moveImage(i, 1)">›</span>
                  </span>
                </div>
                <el-upload :action="uploadConfig.action" :headers="uploadConfig.headers()" :show-file-list="false"
                  accept="image/*" :before-upload="(f) => beforeImageUpload(f)"
                  :on-success="onGalleryUpload" :on-error="() => ElMessage.error('上传失败')">
                  <div class="gallery-add">＋</div>
                </el-upload>
              </div>
            </el-form-item>

            <el-form-item label="简短介绍">
              <el-input v-model="form.brief" type="textarea" :rows="2" maxlength="300" show-word-limit
                placeholder="列表展示用，一两句话说明这是什么" />
            </el-form-item>
            <el-form-item label="详细介绍">
              <RichEditor v-model="form.description" height="200px" />
            </el-form-item>

            <el-button type="primary" :loading="saving" @click="save">
              {{ productId ? '保存商品' : '创建商品' }}
            </el-button>
            <span class="hint" v-if="!productId">创建后可维护关联、发布商品，并在右侧预览效果</span>
          </el-form>
        </el-card>
      </el-col>

      <!-- ============ 右栏：小程序实时预览 ============ -->
      <el-col :span="9">
        <PhonePreview>
          <img v-if="form.mainImageUrl" :src="fullUrl(form.mainImageUrl)" class="pv-main-img" />
          <div v-else class="pv-main-img pv-main-fallback"><span>文</span></div>
          <div class="pv-head">
            <span class="pv-name">{{ form.name || '商品名称' }}</span>
            <div class="pv-chips">
              <span class="pv-chip" v-if="categoryName">{{ categoryName }}</span>
              <span class="pv-chip pv-chip-price" v-if="form.displayPrice">{{ form.displayPrice }}</span>
            </div>
          </div>
          <div class="pv-section" v-if="form.brief">
            <span class="pv-s-title">商品简介</span>
            <div class="pv-rich">{{ form.brief }}</div>
          </div>
          <div class="pv-section" v-if="form.description">
            <span class="pv-s-title">详细介绍</span>
            <div class="pv-rich" v-html="previewTextHtml(form.description)"></div>
          </div>
          <div class="pv-section" v-if="relationDraft.length">
            <span class="pv-s-title">与成都漆艺的联系</span>
            <div class="pv-rel" v-for="r in relationDraft" :key="r.targetType + '-' + r.targetId">
              <span class="pv-rel-thumb">{{ typeChar(r.targetType) }}</span>
              <span class="pv-rel-name">{{ relationLabel(r.targetType) }} #{{ r.targetId }}</span>
            </div>
          </div>
          <div class="pv-buy" v-if="form.purchaseUrl || form.contact">
            <span class="pv-buy-btn">{{ form.purchaseUrl ? '前往购买' : '联系商家' }}</span>
          </div>
          <div class="pv-source" v-if="form.imageAuthNote">图片来源与授权：{{ form.imageAuthNote }}</div>
        </PhonePreview>
      </el-col>
    </el-row>

    <!-- 关联管理：商品 → 章节 / 工艺 / 藏品，均为选填 -->
    <el-dialog v-model="relationsVisible" title="关联管理（商品 → 章节/工艺/藏品）" width="600px">
      <el-table :data="relationDraft" size="small" max-height="240">
        <el-table-column label="目标类型" width="110">
          <template #default="{ row }">{{ relationLabel(row.targetType) }}</template>
        </el-table-column>
        <el-table-column label="目标" min-width="160">
          <template #default="{ row }">{{ targetName(row.targetType, row.targetId) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ $index }">
            <el-button link type="danger" @click="relationDraft.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="display: flex; gap: 10px; margin-top: 14px">
        <el-select v-model="newRelation.targetType" style="width: 130px" @change="newRelation.targetId = null">
          <el-option label="章节" value="chapter" />
          <el-option label="工艺" value="craft" />
          <el-option label="藏品" value="artifact" />
        </el-select>
        <el-select v-model="newRelation.targetId" filterable placeholder="选择目标" style="width: 240px">
          <el-option v-for="opt in targetOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <el-button @click="addRelation">添加</el-button>
      </div>
      <template #footer>
        <el-button @click="relationsVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRelations">保存关联</el-button>
      </template>
    </el-dialog>

    <!-- 发布 -->
    <el-dialog v-model="publishDialog" title="发布商品" width="480px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px"
        title="发布校验：名称、类别、主图、商品介绍、图片来源与授权、至少一种购买方式" />
      <el-input v-model="publishSummary" type="textarea" :rows="3" placeholder="修改内容说明（必填，将记入发布记录）" />
      <template #footer>
        <el-button @click="publishDialog = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <!-- 发布记录 -->
    <el-dialog v-model="recordsVisible" title="发布记录（仅查看）" width="720px" @open="loadRecords">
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
  import { computed, onMounted, reactive, ref } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { artifactApi, chapterApi, craftApi, productApi, productCategoryApi, uploadConfig } from '../api'
  import { fullUrl } from '../api/http'
  import RichEditor from '../components/RichEditor.vue'
  import PhonePreview from '../components/PhonePreview.vue'
  import { previewTextHtml } from '../utils/preview-shared'
  import { beforeImageUpload, safeValidate, validateHttpUrl } from '../utils/form-shared'
  import { useUnsavedGuard } from '../composables/use-unsaved-guard'

  const route = useRoute()
  const router = useRouter()
  const productId = route.params.id ? Number(route.params.id) : null

  const form = reactive({
    id: null, categoryId: null, name: '', brief: '', description: '',
    mainImageUrl: '', images: [], displayPrice: '', purchaseUrl: '', contact: '',
    imageAuthNote: '', sortOrder: 0
  })
  const formRef = ref()
  const categories = ref([])
  const chapters = ref([])
  const crafts = ref([])
  const artifacts = ref([])
  const saving = ref(false)
  const publishing = ref(false)

  const relationDraft = ref([])
  const newRelation = reactive({ targetType: 'chapter', targetId: null })
  const relationsVisible = ref(false)

  // 未保存守卫：主表单、图片组与关联草稿任一变更即视为脏
  const { markClean, isDirty } = useUnsavedGuard([form, relationDraft])

  const publishDialog = ref(false)
  const publishSummary = ref('')
  const recordsVisible = ref(false)
  const records = ref([])

  // 表单阶段只校验“能不能建出来”，发布必填项交给后端 5.2 校验统一提示
  const rules = {
    name: [{ required: true, message: '商品名称必填', trigger: 'blur' }],
    categoryId: [{ required: true, message: '请选择商品类别', trigger: 'change' }],
    purchaseUrl: [{
      validator: (_rule, value, callback) => {
        const err = validateHttpUrl(value)
        err ? callback(new Error(err)) : callback()
      },
      trigger: 'blur'
    }]
  }

  const categoryName = computed(() => {
    const c = categories.value.find((x) => x.id === form.categoryId)
    return c ? c.name : ''
  })

  const targetOptions = computed(() => {
    if (newRelation.targetType === 'chapter') {
      return chapters.value.map((c) => ({ value: c.id, label: c.title }))
    }
    if (newRelation.targetType === 'craft') {
      return crafts.value.map((c) => ({ value: c.id, label: c.name }))
    }
    return artifacts.value.map((a) => ({ value: a.id, label: a.name }))
  })

  function relationLabel(t) {
    return { chapter: '关联章节', craft: '相关工艺', artifact: '相关藏品' }[t] || '关联内容'
  }
  function typeChar(t) {
    return { chapter: '章', craft: '工', artifact: '藏' }[t] || '·'
  }
  function targetName(type, id) {
    if (type === 'chapter') {
      const c = chapters.value.find((x) => x.id === id)
      return c ? c.title : '#' + id
    }
    if (type === 'craft') {
      const c = crafts.value.find((x) => x.id === id)
      return c ? c.name : '#' + id
    }
    const a = artifacts.value.find((x) => x.id === id)
    return a ? a.name : '#' + id
  }
  function recordStatus(s) {
    return { 0: '发布中', 1: '发布成功', 2: '发布失败', 3: '回滚成功', 4: '回滚失败' }[s] || s
  }

  async function load() {
    try { categories.value = (await productCategoryApi.list()) || [] } catch (e) { /* 拦截器已提示 */ }
    try { chapters.value = (await chapterApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { /* 略 */ }
    try { crafts.value = (await craftApi.list()) || [] } catch (e) { /* 略 */ }
    try { artifacts.value = (await artifactApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { /* 略 */ }
    if (!productId) return
    try {
      const detail = await productApi.detail(productId)
      Object.assign(form, detail.product)
      // 详情里的图片组已由后端解析为数组，直接回填
      form.images = detail.images || []
      relationDraft.value = (detail.relations || []).map((r) => ({
        targetType: r.targetType, targetId: r.targetId
      }))
      markClean()
    } catch (e) { /* 拦截器已提示 */ }
  }

  function onMainUpload(resp) {
    if (resp && resp.code === 0 && resp.data && resp.data.url) {
      form.mainImageUrl = resp.data.url
    } else {
      ElMessage.error((resp && resp.msg) || '上传失败')
    }
  }

  /** 移除主图（上传后可清空，不必换图覆盖） */
  function removeMainImage() {
    form.mainImageUrl = ''
  }

  function onGalleryUpload(resp) {
    if (resp && resp.code === 0 && resp.data && resp.data.url) {
      form.images.push(resp.data.url)
    } else {
      ElMessage.error((resp && resp.msg) || '上传失败')
    }
  }

  function removeImage(index) {
    form.images.splice(index, 1)
  }

  /** 图片组排序：画廊顺序即小程序展示顺序，上移/下移替代拖拽 */
  function moveImage(index, dir) {
    const target = index + dir
    if (target < 0 || target >= form.images.length) return
    const arr = form.images
    ;[arr[index], arr[target]] = [arr[target], arr[index]]
  }

  async function save() {
    if (!(await safeValidate(formRef.value))) return
    saving.value = true
    try {
      if (productId) {
        await productApi.update(productId, { ...form })
        markClean()
        ElMessage.success('商品已保存')
      } else {
        const id = await productApi.create({ ...form })
        markClean()
        ElMessage.success('商品已创建，可维护关联并发布')
        router.replace('/products/' + id + '/edit')
      }
    } catch (e) {
      return
    } finally {
      saving.value = false
    }
  }

  function openRelations() {
    relationsVisible.value = true
  }

  function addRelation() {
    if (!newRelation.targetId) {
      ElMessage.warning('请选择目标')
      return
    }
    const exists = relationDraft.value.some((r) =>
      r.targetType === newRelation.targetType && r.targetId === newRelation.targetId)
    if (exists) {
      ElMessage.warning('该目标已在关联列表中')
      return
    }
    relationDraft.value.push({ targetType: newRelation.targetType, targetId: newRelation.targetId })
    newRelation.targetId = null
  }

  async function saveRelations() {
    saving.value = true
    try {
      await productApi.setRelations(productId, relationDraft.value)
      ElMessage.success('关联已保存')
      relationsVisible.value = false
    } catch (e) { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  }

  async function doPublish() {
    if (!publishSummary.value.trim()) {
      ElMessage.warning('修改内容说明必填（7.14）')
      return
    }
    // 有未保存修改时先确认：发布的是服务端当前内容，不是编辑区内容
    if (isDirty.value) {
      try {
        await ElMessageBox.confirm(
          '存在未保存的修改，发布将使用最近一次保存的内容。先保存再发布？',
          '未保存提醒',
          { type: 'warning', confirmButtonText: '保存并发布', cancelButtonText: '按当前内容发布' }
        )
        saving.value = true
        try {
          await productApi.update(productId, { ...form })
          markClean()
        } finally {
          saving.value = false
        }
      } catch (e) {
        // 「按当前内容发布」或关闭弹窗：不保存，直接走发布
      }
    }
    publishing.value = true
    try {
      await productApi.publish(productId, publishSummary.value.trim())
      ElMessage.success('发布成功')
      publishDialog.value = false
      load() // 发布后同步详情状态与发布记录
    } catch (e) { /* 校验失败已由拦截器提示 */ } finally {
      publishing.value = false
    }
  }

  // 发布记录弹窗打开时按需拉取，避免每次进页面都请求
  function loadRecords() {
    if (!productId) return
    records.value = []
    productApi.publishRecords(productId)
      .then((list) => { records.value = list || [] })
      .catch(() => {})
  }

  onMounted(() => {
    load()
  })
</script>

<style scoped>
  /* .block / .hint / .pv-section 等公共样式统一在 styles/admin.css */
  .gallery { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
  .gallery-item { position: relative; width: 96px; height: 96px; }
  .gallery-img { width: 96px; height: 96px; border-radius: 8px; display: block; }
  .gallery-del {
    position: absolute; top: -6px; right: -6px; width: 20px; height: 20px; line-height: 18px;
    text-align: center; border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff;
    font-size: 14px; cursor: pointer;
  }
  .gallery-ops {
    position: absolute; left: 0; right: 0; bottom: 0; display: flex; justify-content: space-between;
    background: rgba(0, 0, 0, .35); border-radius: 0 0 8px 8px; padding: 0 4px;
  }
  .gallery-op {
    color: #fff; font-size: 14px; line-height: 20px; cursor: pointer; user-select: none;
  }
  .gallery-op.off { color: rgba(255, 255, 255, .3); cursor: default; }
  .gallery-add {
    width: 96px; height: 96px; border: 1px dashed #d6c8b4; border-radius: 8px;
    display: flex; align-items: center; justify-content: center;
    color: #a58b6e; font-size: 26px; background: #faf7f1;
  }
  .pv-main-img { width: 100%; height: 240px; object-fit: cover; display: block; }
  .pv-main-fallback {
    display: flex; align-items: center; justify-content: center;
    background: radial-gradient(ellipse at 70% 30%, #a75c42, #351b1b); color: #e8c99a; font-size: 60px;
  }
  .pv-head { padding: 24px 24px 8px; }
  .pv-name { font-size: 20px; font-weight: 600; color: #28231f; display: block; }
  .pv-chips { display: flex; gap: 6px; margin-top: 8px; flex-wrap: wrap; }
  .pv-chip { font-size: 10px; background: rgba(118, 45, 37, .08); color: #762d25; border-radius: 12px; padding: 2px 10px; }
  .pv-chip-price { background: rgba(181, 138, 74, .16); color: #8a6a34; font-weight: 600; }
  .pv-buy { padding: 16px 24px 0; text-align: center; }
  .pv-buy-btn {
    display: block; background: #762d25; color: #fff5e9; border-radius: 18px;
    font-size: 13px; line-height: 34px; letter-spacing: 2px;
  }
</style>
