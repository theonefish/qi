// 管理端接口清单（与 qi/docs/API.md 对应）
import http, { BASE_URL } from './http'

export const authApi = {
  login: (data) => http.post('/admin/auth/login', data),
  logout: () => http.post('/admin/auth/logout'),
  // 修改自己的密码（所有管理员可用，需原密码）
  changePassword: (data) => http.put('/admin/auth/password', data)
}

export const statsApi = {
  overview: () => http.get('/admin/stats/overview'),
  chapters: () => http.get('/admin/stats/chapters'),
  relations: () => http.get('/admin/stats/relations'),
  branches: () => http.get('/admin/stats/branches')
}

// 页面配置（ADM-12/13/14）：首页/云展馆运营位，草稿-发布-版本-回滚
export const pageConfigApi = {
  list: () => http.get('/admin/page-configs'),
  get: (pageCode) => http.get(`/admin/page-configs/${pageCode}`),
  saveDraft: (pageCode, draft) => http.put(`/admin/page-configs/${pageCode}/draft`, draft),
  publish: (pageCode, modifySummary) => http.post(`/admin/page-configs/${pageCode}/publish`, { modifySummary }),
  versions: (pageCode) => http.get(`/admin/page-configs/${pageCode}/publish-records`),
  rollback: (pageCode, targetVersion, modifySummary) =>
    http.post(`/admin/page-configs/${pageCode}/rollback`, { targetVersion, modifySummary })
}

export const categoryApi = {
  list: () => http.get('/admin/artifact-categories'),
  create: (data) => http.post('/admin/artifact-categories', data),
  update: (id, data) => http.put(`/admin/artifact-categories/${id}`, data),
  remove: (id) => http.delete(`/admin/artifact-categories/${id}`)
}

export const artifactApi = {
  page: (params) => http.get('/admin/artifacts', { params }),
  detail: (id) => http.get(`/admin/artifacts/${id}`),
  create: (data) => http.post('/admin/artifacts', data),
  update: (id, data) => http.put(`/admin/artifacts/${id}`, data),
  audit: (id, pass) => http.post(`/admin/artifacts/${id}/audit`, { pass }),
  publish: (id, modifySummary) => http.post(`/admin/artifacts/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/artifacts/${id}/off-shelf`),
  setRelations: (id, targets) => http.put(`/admin/artifacts/${id}/relations`, { targets }),
  publishRecords: (id) => http.get(`/admin/artifacts/${id}/publish-records`),
  contentRecords: (params) => http.get('/admin/artifacts/publish-records', { params })
}

export const mediaApi = {
  page: (params) => http.get('/admin/media', { params }),
  rename: (id, name) => http.put(`/admin/media/${id}/name`, null, { params: { name } }),
  remove: (id) => http.delete(`/admin/media/${id}`)
}

export const chapterApi = {
  page: (params) => http.get('/admin/chapters', { params }),
  detail: (id) => http.get(`/admin/chapters/${id}`),
  create: (data) => http.post('/admin/chapters', data),
  update: (id, data) => http.put(`/admin/chapters/${id}`, data),
  remove: (id) => http.delete(`/admin/chapters/${id}`),
  publish: (id, modifySummary) => http.post(`/admin/chapters/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/chapters/${id}/off-shelf`),
  setRelations: (id, targets) => http.put(`/admin/chapters/${id}/relations`, { targets }),
  publishRecords: (id) => http.get(`/admin/chapters/${id}/publish-records`),
  // 一键创建分支剧情：建分支+选项+接前序+自动汇合，服务端单事务完成
  createBranch: (id, data) => http.post(`/admin/chapters/${id}/branch`, data)
}

export const nodeApi = {
  list: (chapterId) => http.get(`/admin/chapters/${chapterId}/nodes`),
  detail: (chapterId, nodeId) => http.get(`/admin/chapters/${chapterId}/nodes/${nodeId}`),
  create: (chapterId, data) => http.post(`/admin/chapters/${chapterId}/nodes`, data),
  update: (chapterId, nodeId, data) => http.put(`/admin/chapters/${chapterId}/nodes/${nodeId}`, data),
  remove: (chapterId, nodeId) => http.delete(`/admin/chapters/${chapterId}/nodes/${nodeId}`),
  move: (chapterId, nodeId, direction) =>
    http.post(`/admin/chapters/${chapterId}/nodes/${nodeId}/move?direction=${direction}`)
}

export const craftApi = {
  list: () => http.get('/admin/crafts'),
  create: (data) => http.post('/admin/crafts', data),
  update: (id, data) => http.put(`/admin/crafts/${id}`, data),
  remove: (id) => http.delete(`/admin/crafts/${id}`),
  publish: (id, modifySummary) => http.post(`/admin/crafts/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/crafts/${id}/off-shelf`),
  setRelations: (id, targets) => http.put(`/admin/crafts/${id}/relations`, { targets }),
  steps: (id) => http.get(`/admin/crafts/${id}/steps`),
  createStep: (id, data) => http.post(`/admin/crafts/${id}/steps`, data),
  updateStep: (id, stepId, data) => http.put(`/admin/crafts/${id}/steps/${stepId}`, data),
  deleteStep: (id, stepId) => http.delete(`/admin/crafts/${id}/steps/${stepId}`),
  moveStep: (id, stepId, direction) =>
    http.post(`/admin/crafts/${id}/steps/${stepId}/move?direction=${direction}`)
}

export const relationApi = {
  listBySource: (params) => http.get('/admin/relations', { params }),
  listByTarget: (params) => http.get('/admin/relations/targets', { params })
}

export const inheritorApi = {
  list: () => http.get('/admin/inheritors'),
  create: (data) => http.post('/admin/inheritors', data),
  update: (id, data) => http.put(`/admin/inheritors/${id}`, data),
  remove: (id) => http.delete(`/admin/inheritors/${id}`),
  audit: (id, pass) => http.post(`/admin/inheritors/${id}/audit`, { pass }),
  publish: (id, modifySummary) => http.post(`/admin/inheritors/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/inheritors/${id}/off-shelf`),
  setRelations: (id, targets) => http.put(`/admin/inheritors/${id}/relations`, { targets })
}

export const eventApi = {
  page: (params) => http.get('/admin/timeline-events', { params }),
  detail: (id) => http.get(`/admin/timeline-events/${id}`),
  create: (data) => http.post('/admin/timeline-events', data),
  update: (id, data) => http.put(`/admin/timeline-events/${id}`, data),
  remove: (id) => http.delete(`/admin/timeline-events/${id}`),
  publish: (id, modifySummary) => http.post(`/admin/timeline-events/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/timeline-events/${id}/off-shelf`)
}

export const termApi = {
  page: (params) => http.get('/admin/terms', { params }),
  detail: (id) => http.get(`/admin/terms/${id}`),
  create: (data) => http.post('/admin/terms', data),
  update: (id, data) => http.put(`/admin/terms/${id}`, data),
  remove: (id) => http.delete(`/admin/terms/${id}`),
  audit: (id, pass) => http.post(`/admin/terms/${id}/audit`, { pass }),
  publish: (id, modifySummary) => http.post(`/admin/terms/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/terms/${id}/off-shelf`)
}

export const motifApi = {
  page: (params) => http.get('/admin/motifs', { params }),
  detail: (id) => http.get(`/admin/motifs/${id}`),
  create: (data) => http.post('/admin/motifs', data),
  update: (id, data) => http.put(`/admin/motifs/${id}`, data),
  remove: (id) => http.delete(`/admin/motifs/${id}`),
  publish: (id, modifySummary) => http.post(`/admin/motifs/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/motifs/${id}/off-shelf`)
}

// 文创商品（ADM-15）：图文与购买引导；库存、订单、支付仍在外部商家
export const productApi = {
  page: (params) => http.get('/admin/products', { params }),
  detail: (id) => http.get(`/admin/products/${id}`),
  create: (data) => http.post('/admin/products', data),
  update: (id, data) => http.put(`/admin/products/${id}`, data),
  remove: (id) => http.delete(`/admin/products/${id}`),
  setRelations: (id, targets) => http.put(`/admin/products/${id}/relations`, { targets }),
  publish: (id, modifySummary) => http.post(`/admin/products/${id}/publish`, { modifySummary }),
  offShelf: (id) => http.post(`/admin/products/${id}/off-shelf`),
  publishRecords: (id) => http.get(`/admin/products/${id}/publish-records`)
}

// 文创商品类别字典：查询 / 新增 / 改名排序 / 删除（占用校验在后端）
export const productCategoryApi = {
  list: () => http.get('/admin/product-categories'),
  create: (name, sortOrder) => http.post('/admin/product-categories', { name, sortOrder }),
  update: (id, data) => http.put(`/admin/product-categories/${id}`, data),
  remove: (id) => http.delete(`/admin/product-categories/${id}`)
}

// 意见反馈（FR-12 补充）：分页查看、回复、删除
export const feedbackApi = {
  page: (params) => http.get('/admin/feedbacks', { params }),
  reply: (id, reply) => http.post(`/admin/feedbacks/${id}/reply`, { reply }),
  remove: (id) => http.delete(`/admin/feedbacks/${id}`)
}

// 管理员账号维护（仅超级管理员，后端另有角色校验）
export const adminUserApi = {
  list: () => http.get('/admin/users'),
  create: (data) => http.post('/admin/users', data),
  update: (id, data) => http.put(`/admin/users/${id}`, data),
  resetPassword: (id, password) => http.put(`/admin/users/${id}/password`, { password }),
  remove: (id) => http.delete(`/admin/users/${id}`)
}

// 上传接口由 el-upload 直接调用，这里提供地址与请求头
export const uploadConfig = {
  action: BASE_URL + '/admin/media/upload',
  headers: () => ({ Authorization: localStorage.getItem('shuqi_admin_token') || '' })
}
