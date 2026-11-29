// 页面跳转防抖：列表卡片/入口快速双击时不再压入两个相同页面
// （配合请求层的 15s 超时，弱网下的重复点击尤其容易复现）
let lastNavAt = 0;

/**
 * navigateTo 防抖包装
 * @param {string} url 页面路径（含参数）
 * @param {number} [interval] 最小间隔毫秒数，默认 600
 */
export function goPage(url, interval = 600) {
	const now = Date.now();
	if (now - lastNavAt < interval) return;
	lastNavAt = now;
	uni.navigateTo({ url });
}
