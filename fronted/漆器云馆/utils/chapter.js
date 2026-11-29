// 章节展示口径工具：让不同页面用同一套章号规则
// 背景：云展馆与参观进度页都需要把「列表下标」翻译成「第几章」，
// 序章不占章号；两处若各写一份，很容易出现同一个章节显示不同编号。

/**
 * 计算某个列表项对应的正章序号。
 * 序章（chapterType === 0）不占号，返回 0；正章返回其前面（含自身）的正章累计数。
 * @param {Array} chapterList 按后台顺序排列的章节数组
 * @param {number} index 当前项在数组中的下标
 * @returns {number} 正章序号，序章为 0
 */
export function chapterOrderAt(chapterList, index) {
	let order = 0;
	for (let i = 0; i <= index; i++) {
		if (chapterList[i] && chapterList[i].chapterType === 1) order++;
	}
	return order;
}
