<template>
  <el-dialog :model-value="modelValue" title="插入术语" width="540px"
    @update:model-value="(v) => emit('update:modelValue', v)" @open="onOpen">
    <div v-if="selectionText" class="tp-tip">
      将把选中的「{{ selectionText }}」替换为该术语
    </div>
    <el-input v-model="keyword" placeholder="搜索术语名称或释义" clearable autofocus
      @keyup.enter="pickActive" />
    <div v-if="filtered.length" class="tp-list">
      <div v-for="(t, i) in filtered" :key="t.id" class="tp-item"
        :class="{ active: i === activeIndex }" @mouseenter="activeIndex = i" @click="pick(t)">
        <div class="tp-name">
          <span>{{ t.name }}</span>
          <el-tag v-if="t.status !== 1" size="small" type="warning">未发布</el-tag>
        </div>
        <div class="tp-def">{{ plainText(t.definition) || '（暂无释义）' }}</div>
      </div>
    </div>
    <el-empty v-else :image-size="60"
      :description="keyword ? '没有匹配的术语' : '术语库为空，请先在「专业术语」中新增并发布'" />
    <template #footer>
      <span class="tp-foot">回车选第一个 · 未发布的术语在小程序里没有释义</span>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
/**
 * 术语选择弹窗：搜索 + 名称/释义预览，供各个富文本编辑器统一调用。
 * 打开时若正文有选中文字，会自动用它做搜索词，方便"选中原文→替换为术语"。
 */
import { computed, nextTick, watch, ref } from 'vue'
import { termApi } from '../api'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  /** 打开前编辑器里选中的文字，用于预填搜索 */
  selectionText: { type: String, default: '' }
})
const emit = defineEmits(['update:modelValue', 'pick'])

const keyword = ref('')
const activeIndex = ref(0)
const terms = ref([])
// 同一页面可能有多个编辑器，术语列表做模块级缓存，避免反复请求
let cache = null

/** 释义是富文本，列表里只显示纯文本摘要 */
function plainText(html) {
  return String(html || '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
}

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return terms.value
  return terms.value.filter((t) =>
    String(t.name || '').toLowerCase().includes(kw) ||
    plainText(t.definition).toLowerCase().includes(kw))
})

watch(keyword, () => { activeIndex.value = 0 })

async function onOpen() {
  if (cache) {
    terms.value = cache
  } else {
    try {
      const page = await termApi.page({ pageNum: 1, pageSize: 500 })
      cache = (page && page.list) || []
    } catch (e) {
      cache = []
    }
    terms.value = cache
  }
  keyword.value = (props.selectionText || '').trim()
  activeIndex.value = 0
  await nextTick()
}

function pickActive() {
  const t = filtered.value[activeIndex.value]
  if (t) pick(t)
}

function pick(t) {
  emit('pick', t)
  emit('update:modelValue', false)
}
</script>

<style scoped>
.tp-tip {
  margin-bottom: 10px; padding: 6px 10px; font-size: 12px; color: #a05f38;
  background: #fff8ef; border: 1px solid #f0dcc2; border-radius: 6px;
}
.tp-list { margin-top: 10px; max-height: 320px; overflow-y: auto; }
.tp-item {
  padding: 8px 10px; border-radius: 6px; cursor: pointer;
  border: 1px solid transparent;
}
.tp-item.active, .tp-item:hover { background: #fff7ec; border-color: #f0dcc2; }
.tp-name {
  display: flex; align-items: center; gap: 6px;
  font-size: 13px; font-weight: 600; color: #4a3a2c;
}
.tp-def {
  margin-top: 2px; font-size: 12px; color: #8a7b6b; line-height: 1.6;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.tp-foot { float: left; font-size: 12px; color: #a08a70; line-height: 32px; }
</style>
