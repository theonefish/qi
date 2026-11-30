// 页面跳转防抖：列表卡片/入口快速双击时不再压入两个相同页面
// （配合请求层的 15s 超时，弱网下的重复点击尤其容易复现）
// 按目标 URL 分别记录时间戳，不同页面之间的跳转互不影响
const lastNavAt = {};

// tabBar 页面：这类页面只能用 switchTab 打开，navigateTo 会直接失败
const TAB_PAGES = [
	'/pages/index/index',
	'/pages/exhibition/exhibition',
	'/pages/artifacts/artifacts',
	'/pages/member/member'
];

/** 判断目标路径是否属于 tabBar 页（忽略 query 参数） */
function isTabPage(url) {
	const path = String(url || '').split('?')[0];
	return TAB_PAGES.indexOf(path) >= 0;
}

/**
 * 页面跳转包装：自动区分 tabBar 页与普通页，并按目标 URL 防抖
 * @param {string} url 页面路径（含参数）
 * @param {number} [interval] 同一目标的最小间隔毫秒数，默认 600
 */
export function goPage(url, interval = 600) {
	const now = Date.now();
	if (now - (lastNavAt[url] || 0) < interval) return;
	lastNavAt[url] = now;
	if (isTabPage(url)) {
		// switchTab 不支持带参数，这里只传路径
		uni.switchTab({ url: String(url).split('?')[0] });
		return;
	}
	uni.navigateTo({ url });
}
