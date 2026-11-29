// 编辑页未保存离开守卫（P1-B1）：路由切换与窗口关闭双重拦截
import { onBeforeUnmount, ref, watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessageBox } from 'element-plus'

/**
 * 未保存离开提示。
 * @param {Object|import('vue').Ref} source reactive 表单或 ref，深部变更即标记脏
 * @param {Object} [options]
 * @param {Function} [options.isEnabled] 返回 false 时不拦截（如非编辑态）
 * @returns {{ markClean: Function, isDirty: import('vue').Ref<boolean> }}
 *
 * 用法：const { markClean } = useUnsavedGuard(form)；load/save 成功后调 markClean()。
 */
export function useUnsavedGuard(source, options = {}) {
  const dirty = ref(false)
  let suppress = false

  const stop = watch(source, () => {
    if (!suppress) dirty.value = true
  }, { deep: true })

  /** 保存成功 / 回显完成后调用，清掉脏标记 */
  function markClean() {
    suppress = true
    dirty.value = false
    // 等本轮表单回显引发的 watch 触发完毕后再恢复监听
    setTimeout(() => { suppress = false }, 0)
  }

  function enabled() {
    return options.isEnabled ? options.isEnabled() : true
  }

  onBeforeRouteLeave(async () => {
    if (!dirty.value || !enabled()) return true
    try {
      await ElMessageBox.confirm(
        '当前页面有未保存的修改，离开将丢失这些内容。确认离开？',
        '未保存提醒',
        { type: 'warning', confirmButtonText: '离开', cancelButtonText: '留在此页' }
      )
      return true
    } catch (e) {
      return false
    }
  })

  // 关闭/刷新浏览器标签页的兜底提示
  function beforeUnload(e) {
    if (dirty.value && enabled()) {
      e.preventDefault()
      e.returnValue = ''
    }
  }
  window.addEventListener('beforeunload', beforeUnload)
  onBeforeUnmount(() => window.removeEventListener('beforeunload', beforeUnload))

  return { markClean, isDirty: dirty }
}
