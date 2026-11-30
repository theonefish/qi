// 后端接口封装：统一 BASE_URL、Result 解包、/files 文件地址补全
// 接口清单见后端工程 qi/docs/API.md

// ============================================================
// ★ 后端地址（上线前三件事之一）：全项目只有这一处需要改 ★
// - 本地开发 / 演示：保持下方 localhost 不动（微信开发者工具可直接联调）
// - 正式发布：改为已备案的 https 域名（如 https://api.example.com），
//   并在微信公众平台「开发管理 → 服务器域名」把该域名加入 request 与 uploadFile 合法域名
// - 注意：微信正式环境要求 https，http 域名无法通过校验
// ============================================================
export const BASE_URL = 'http://localhost:8080';

/** 相对文件地址（/files/...）转完整地址 */
export function fullUrl(path) {
	if (!path) return '';
	return path.indexOf('http') === 0 ? path : BASE_URL + path;
}

/** 页面模板通用短名：存量页面模板多写 full(...)，此别名统一指向 fullUrl（勿删） */
export const full = fullUrl;

function qs(params) {
	if (!params) return '';
	const parts = [];
	for (const k in params) {
		if (params[k] !== undefined && params[k] !== null && params[k] !== '') {
			parts.push(encodeURIComponent(k) + '=' + encodeURIComponent(params[k]));
		}
	}
	return parts.length ? '?' + parts.join('&') : '';
}

// 弱网兜底：15s 超时（uni.request 默认 60s，用户会长时间无反馈）
const REQUEST_TIMEOUT = 15000;

/** 面向用户的网络错误文案（原开发口吻文案只该出现在控制台） */
const NETWORK_ERROR_MSG = '网络异常，请稍后重试';

function request(path, options = {}) {
	return new Promise((resolve, reject) => {
		uni.request({
			url: BASE_URL + path,
			method: options.method || 'GET',
			data: options.data,
			timeout: REQUEST_TIMEOUT,
			success: (res) => {
				// 非 2xx（网关/代理层错误、HTML 错误页等）也按失败处理，不把错误页当业务响应解析
				if (res.statusCode < 200 || res.statusCode >= 300) {
					if (!options.silent) uni.showToast({ title: NETWORK_ERROR_MSG, icon: 'none' });
					reject(new Error('http ' + res.statusCode + ' ' + path));
					return;
				}
				const body = res.data;
				if (body && body.code === 0) {
					resolve(body.data);
				} else {
					const msg = (body && body.msg) || '请求失败';
					// silent：由调用页面自行展示空态，适合尚未开放的接口，避免重复打扰用户
					if (!options.silent) uni.showToast({ title: msg, icon: 'none' });
					reject(new Error(msg));
				}
			},
			fail: (err) => {
				const timeout = err && /timeout/i.test(err.errMsg || '');
				if (!options.silent) uni.showToast({ title: timeout ? '请求超时，请稍后重试' : NETWORK_ERROR_MSG, icon: 'none' });
				reject(new Error(timeout ? 'timeout' : 'network error'));
			}
		});
	});
}

export const api = {
	// 章节（FR-02 / FR-03）；options 透传 silent，供首页并行加载时避免重复弹错
	chapters: (options) => request('/app/chapters', options),
	chapter: (id) => request('/app/chapters/' + id),
	// 藏品（FR-07 / FR-08）
	artifacts: (params) => request('/app/artifacts' + qs(params)),
	artifact: (id) => request('/app/artifacts/' + id),
	artifactCategories: () => request('/app/artifacts/categories'),
	// 工艺（FR-10）与传承人（FR-11）
	crafts: () => request('/app/crafts'),
	craft: (id) => request('/app/crafts/' + id),
	inheritors: () => request('/app/inheritors'),
	inheritor: (id) => request('/app/inheritors/' + id),
	// 纹饰资料（FR 补充：纹饰主题页）
	motifs: () => request('/app/motifs'),
	// 文创商品（FR-13）：后端已开放；失败保持静默，由页面展示错误态与重试入口
	products: (params) => request('/app/products' + qs(params), { silent: true }),
	product: (id) => request('/app/products/' + id, { silent: true }),
	productCategories: () => request('/app/products/categories', { silent: true }),
	// 页面配置（ADM-12/13/14）：仅返回已发布配置；从未发布返回 null，页面走静态默认兜底
	pageConfig: (pageCode) => request('/app/page-configs/' + pageCode, { silent: true }),
	// 意见反馈（FR-12 补充：提交 / 我的反馈与回复）
	submitFeedback: (data) => request('/app/feedback', { method: 'POST', data }),
	myFeedbacks: (anonymousId) => request('/app/feedback' + qs({ anonymousId })),
	// 术语批量释义（FR-06，正文 [[term:ID]] 标记解析后调用）：辅助请求，各页面自行 catch，不弹网络异常
	terms: (ids) => request('/app/terms' + qs({ ids: ids.join(',') }), { silent: true }),
	// 访客：进度 / 断点续读 / 收藏 / 行为上报；summary 支持透传 silent
	summary: (anonymousId, options) => request('/app/visitor/summary' + qs({ anonymousId }), options),
	progressList: (anonymousId) => request('/app/visitor/progress' + qs({ anonymousId })),
	readPosition: (data) => request('/app/visitor/progress/read', { method: 'POST', data }),
	completeChapter: (data) => request('/app/visitor/progress/complete', { method: 'POST', data }),
	favorites: (anonymousId) => request('/app/visitor/favorites' + qs({ anonymousId })),
	addFavorite: (data) => request('/app/visitor/favorites', { method: 'POST', data }),
	removeFavorite: (params) => request('/app/visitor/favorites' + qs(params), { method: 'DELETE' }),
	// 收藏状态查询：辅助请求，页面自行 catch
	isFavorite: (anonymousId, targetType, targetId) =>
		request('/app/visitor/favorites/exists' + qs({ anonymousId, targetType, targetId }), { silent: true }),
	// 浏览记录（FR-12 P1）
	history: (anonymousId, limit) => request('/app/visitor/history' + qs({ anonymousId, limit })),
	// 浏览记录写入：辅助请求，页面自行 catch
	recordHistory: (data) => request('/app/visitor/history', { method: 'POST', data, silent: true }),
	clearHistory: (anonymousId) => request('/app/visitor/history' + qs({ anonymousId }), { method: 'DELETE' }),
	reportBehaviors: (data) => request('/app/visitor/behaviors', { method: 'POST', data })
};
