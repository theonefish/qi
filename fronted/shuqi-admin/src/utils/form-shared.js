// 编辑页共享工具：表单校验、富文本空值判断、上传前置检查（P1-B 表单健壮性）
import { ElMessage } from 'element-plus'

/**
 * 富文本是否有实际内容：wangeditor 空内容会输出 <p><br></p> 等空壳标签，
 * 直接用 required 规则永远通过，这里按剔除标签后的文本判断。
 */
export function richHasText(html) {
  if (!html) return false
  const text = String(html)
    .replace(/<[^>]*>/g, ' ')
    .replace(/&nbsp;/gi, ' ')
    .trim()
  return text.length > 0
}

/** 富文本必填规则（与 el-form rules 兼容）：配合 richHasText 使用 */
export function richRequiredRule(message) {
  return {
    validator: (_rule, value, callback) => {
      richHasText(value) ? callback() : callback(new Error(message))
    },
    trigger: 'blur'
  }
}

/**
 * el-form validate() 的安全包装：校验失败不再产生 unhandled rejection。
 * @returns {Promise<boolean>} 是否通过
 */
export async function safeValidate(formRef) {
  try {
    await formRef.validate()
    return true
  } catch (e) {
    return false
  }
}

/** 图片类型白名单（与后端 LocalStorageServiceImpl 白名单一致） */
const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/gif', 'image/webp', 'image/bmp']

/**
 * el-upload before-upload：图片类型与体积前置校验，避免整传到后端才被拒。
 * @param {number} maxMB 体积上限（默认 20MB，与后端一致）
 */
export function beforeImageUpload(file, maxMB = 20) {
  const typeOk = IMAGE_TYPES.includes(file.type) ||
    /\.(jpe?g|png|gif|webp|bmp)$/i.test(file.name || '')
  if (!typeOk) {
    ElMessage.error('仅支持 jpg/png/gif/webp/bmp 图片')
    return false
  }
  if (file.size > maxMB * 1024 * 1024) {
    ElMessage.error(`图片不能超过 ${maxMB}MB`)
    return false
  }
  return true
}

/** 音视频/文档类上传前置检查（媒体库用），类型以后端白名单为准 */
export function beforeMediaUpload(file, maxMB = 100) {
  const ok = /\.(jpe?g|png|gif|webp|bmp|mp3|mp4|wav|m4a|pdf)$/i.test(file.name || '')
  if (!ok) {
    ElMessage.error('仅支持 jpg/png/gif/webp/bmp/mp3/mp4/wav/m4a/pdf')
    return false
  }
  const isVideo = /\.(mp4)$/i.test(file.name || '')
  const limit = isVideo ? maxMB : 20
  if (file.size > limit * 1024 * 1024) {
    ElMessage.error(`${isVideo ? '视频' : '文件'}不能超过 ${limit}MB`)
    return false
  }
  return true
}

/**
 * 购买/跳转链接校验：允许为空，填写时必须是 http(s) 开头的合法 URL。
 * @returns {string|null} 错误提示，null 表示通过
 */
export function validateHttpUrl(value) {
  const url = (value || '').trim()
  if (!url) return null
  if (!/^https?:\/\/\S+\.\S+/.test(url)) {
    return '链接需以 http:// 或 https:// 开头'
  }
  return null
}
