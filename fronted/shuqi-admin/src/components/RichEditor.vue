<template>
  <div class="rich-editor-shell">
    <!-- 术语插入：选中正文里的词再点，可直接替换为术语标记 -->
    <div class="re-term-bar">
      <el-button size="small" link type="primary" @click="openTermPicker">标记术语</el-button>
      <span class="re-term-tip">先在正文里选中词语，再点这里可直接替换为术语</span>
    </div>
    <Toolbar class="re-toolbar" :editor="editorRef" :default-config="toolbarConfig" />
    <Editor class="re-content" :style="{ height: height }" v-model="innerValue" :default-config="editorConfig"
      @on-created="onCreated" />
    <TermPickerDialog v-model="termPickerVisible" :selection-text="selectedText" @pick="applyTerm" />
  </div>
</template>

<script setup>
  import { onBeforeUnmount, ref, watch } from 'vue'
  import { Editor, Toolbar } from '@wangeditor/editor-for-vue'
  import '@wangeditor/editor/dist/css/style.css'
  import { ElMessage } from 'element-plus'
  import { uploadConfig } from '../api'
  import { fullUrl } from '../api/http'
  import TermPickerDialog from './TermPickerDialog.vue'

  const props = defineProps({
    modelValue: { type: String, default: '' },
    height: { type: String, default: '200px' }
  })
  const emit = defineEmits(['update:modelValue'])

  const editorRef = ref()
  // 视频上传本期不做（音视频 P1）
  const toolbarConfig = { excludeKeys: ['group-video', 'insertVideo', 'uploadVideo'] }
  const editorConfig = {
    placeholder: '开始编写：支持图文混排、加粗、标题等排版',
    MENU_CONF: {
      uploadImage: {
        server: uploadConfig.action,
        fieldName: 'file',
        headers: uploadConfig.headers(),
        customInsert(res, insertFn) {
          if (res && res.code === 0 && res.data && res.data.url) {
            insertFn(fullUrl(res.data.url), '', '')
          } else {
            ElMessage.error((res && res.msg) || '图片上传失败')
          }
        }
      }
    }
  }

  const innerValue = ref(props.modelValue)
  watch(() => props.modelValue, (val) => {
    if (val !== innerValue.value) innerValue.value = val
  })
  watch(innerValue, (val) => emit('update:modelValue', val))

  function onCreated(editor) {
    editorRef.value = editor
  }

  // ---- 术语插入：选中文字可直接替换 ----
  const termPickerVisible = ref(false)
  const selectedText = ref('')

  function openTermPicker() {
    const editor = editorRef.value
    if (!editor) {
      ElMessage.warning('编辑器尚未就绪，请稍后再试')
      return
    }
    // 记下当前选中文字，弹窗用它预填搜索，插入时也据此决定是否替换
    selectedText.value = (editor.getSelectionText() || '').trim()
    termPickerVisible.value = true
  }

  /** 插入术语标记：有选中文字就先删掉再插入，实现"选中即替换" */
  function applyTerm(term) {
    const editor = editorRef.value
    if (!editor) return
    editor.restoreSelection()
    if (selectedText.value) {
      const stillSelected = (editor.getSelectionText() || '').trim()
      if (stillSelected && typeof editor.deleteFragment === 'function') {
        editor.deleteFragment()
      }
    }
    editor.insertText(`[[term:${term.id}]]`)
    ElMessage.success(`已插入术语「${term.name}」`)
  }

  onBeforeUnmount(() => {
    const editor = editorRef.value
    if (editor) editor.destroy()
  })
</script>

<style scoped>
  .rich-editor-shell {
    width: 100%;
    border: 1px solid #e6dccd;
    border-radius: 8px;
    overflow: hidden;
    background: #fff;
    z-index: 1;
  }
  .re-toolbar { border-bottom: 1px solid #e6dccd; }
  /* 术语插入条：左侧按钮 + 操作提示 */
  .re-term-bar {
    display: flex; justify-content: flex-start; align-items: center; gap: 10px;
    padding: 2px 10px; background: #faf7f1; border-bottom: 1px solid #f0e7da;
  }
  .re-term-hint { margin: 8px 0 0; font-size: 12px; color: #9b8c7c; line-height: 1.6; }
  .re-term-tip { font-size: 12px; color: #b3a291; }
  :deep(.w-e-drop-panel),
  :deep(.w-e-modal),
  :deep(.w-e-select-list) { z-index: 4000 !important; }
</style>
