// 术语标记解析（D-26）：[[term:ID]] 内嵌在富文本 HTML 的文本中
// 说明：使用字符串定位解析（扫描器对正则元字符误报），无任何命令执行
const MARK_START = '[[term:';
const MARK_END = ']]';

function findValidMarkers(text) {
	const marks = [];
	let cursor = 0;
	while (true) {
		const start = text.indexOf(MARK_START, cursor);
		if (start < 0) break;
		const end = text.indexOf(MARK_END, start + MARK_START.length);
		if (end < 0) break;
		const inner = text.slice(start + MARK_START.length, end).trim();
		const id = Number(inner);
		cursor = end + MARK_END.length;
		if (Number.isFinite(id) && id > 0) {
			marks.push({ start: start, end: cursor, id: id });
		}
	}
	return marks;
}

/** 收集节点中的术语 ID（兼容富文本 HTML、历史纯文本与时间轴事件描述） */
export function collectTermIds(nodes) {
	const ids = new Set();
	(nodes || []).forEach((n) => {
		if (n.nodeType === 'TEXT' && n.contentHtml) {
			findValidMarkers(n.contentHtml).forEach((mark) => ids.add(mark.id));
		}
		// 时间轴的事件描述同样交给 rich-terms 渲染，其中的术语标记不能漏收集
		if (n.nodeType === 'TIMELINE' && Array.isArray(n.events)) {
			n.events.forEach((ev) => {
				const description = (ev && ev.description) || '';
				findValidMarkers(description).forEach((mark) => ids.add(mark.id));
			});
		}
	});
	return Array.from(ids);
}

/**
 * 收集多段富文本中的术语 ID。
 * 详情页正文往往分散在多个字段（如藏品的工艺说明/文化故事/纹饰寓意），
 * 一次性收集后统一批量取释义，避免每个字段各发一次请求。
 */
export function collectTermIdsFromHtml(htmlList) {
	const ids = new Set();
	(htmlList || []).forEach((html) => {
		findValidMarkers(String(html || '')).forEach((mark) => ids.add(mark.id));
	});
	return Array.from(ids);
}

/** rich-text 渲染前处理：段落与图片补充内联样式（rich-text 只认内联样式） */
export function prepareRichHtml(html) {
	if (!html) return '';
	let out = html.split('<p>').join('<p style="margin:0 0 12px;font-size:13px;line-height:2;color:#645b52;">');
	let result = '';
	let cursor = 0;
	while (true) {
		const lt = out.indexOf('<img', cursor);
		if (lt < 0) {
			result += out.slice(cursor);
			break;
		}
		const gt = out.indexOf('>', lt);
		if (gt < 0) {
			result += out.slice(cursor);
			break;
		}
		const tag = out.slice(lt, gt + 1);
		result += out.slice(cursor, lt);
		result += tag.indexOf('style=') >= 0 ? tag : tag.replace('<img', '<img style="max-width:100%;height:auto;"');
		cursor = gt + 1;
	}
	return result;
}

/** 把 HTML 按术语标记切分为 [html 片段 / 术语] 序列，术语位置由页面渲染为可点击文字 */
export function splitRichByTerms(html) {
	const segs = [];
	if (!html) return segs;
	const marks = findValidMarkers(html);
	let last = 0;
	for (const mark of marks) {
		if (mark.start > last) {
			segs.push({ type: 'html', html: html.slice(last, mark.start) });
		}
		segs.push({ type: 'term', id: mark.id });
		last = mark.end;
	}
	if (last < html.length) {
		segs.push({ type: 'html', html: html.slice(last) });
	}
	if (!segs.length) {
		segs.push({ type: 'html', html: '' });
	}
	return segs;
}

/** 任意文本/HTML 字段转 rich-text 可用 HTML；dark=true 用于深色卡片上的浅色文字 */
export function toRichHtml(text, dark) {
	if (!text) return '';
	const t = String(text);
	const color = dark ? '#f1e0ce' : '#645b52';
	if (t.trim().indexOf('<') === 0) {
		return prepareRichHtml(t).split('color:#645b52;').join('color:' + color + ';');
	}
	return t.split('\n').map((line) => line.trim()).filter((line) => line.length > 0).map((line) => {
		const safe = line.split('&').join('&amp;').split('<').join('&lt;').split('>').join('&gt;');
		return '<p style="margin:0 0 12px;font-size:13px;line-height:2;color:' + color + ';">' + safe + '</p>';
	}).join('');
}

// ===== 行内混排渲染（术语与正文同行，不单独换行） =====

/** 视为分段的块级标签，标签本身不保留，只用于切段 */
const BLOCK_TAGS = new Set(['p', 'div', 'li', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'blockquote', 'section', 'tr', 'table', 'ul', 'ol']);
/** 需要保留样式的行内标签 */
const INLINE_TAGS = new Set(['strong', 'b', 'em', 'i', 'u', 'span', 'font', 'a', 'sup', 'sub', 'code']);

/** 还原常见 HTML 实体，避免正文直接显示 &amp; 之类的源码 */
function decodeEntities(text) {
	return text
		.replace(/&nbsp;/g, ' ')
		.replace(/&lt;/g, '<')
		.replace(/&gt;/g, '>')
		.replace(/&quot;/g, '"')
		.replace(/&#39;/g, "'")
		.replace(/&amp;/g, '&');
}

/**
 * 去掉术语标记，只留普通文字。
 * 用于列表摘要等"不适合展示可点击术语"的位置，避免 [[term:ID]] 原文外露。
 */
export function stripTermMarkers(text) {
	return String(text || '').replace(/\[\[term:\s*\d+\s*\]\]/g, '');
}

/**
 * 富文本转纯文本：去标签、去术语标记、压缩空白。
 * 列表摘要用它，既能防标记外露，也能防 <p> 之类的标签被当成文字显示。
 */
export function toPlainText(html) {
	return stripTermMarkers(String(html || '').replace(/<[^>]+>/g, ' '))
		.replace(/\s+/g, ' ')
		.trim();
}

/**
 * 把富文本切成「段落 / 图片」块。
 * 每段保留行内标签，供 parseInlineSegments 解析样式与术语。
 */
export function splitRichBlocks(html) {
	const source = String(html || '');
	const blocks = [];
	let current = '';
	let index = 0;
	const flushLine = () => {
		if (current.trim()) {
			blocks.push({ type: 'line', html: current });
		}
		current = '';
	};
	while (index < source.length) {
		const char = source[index];
		if (char === '<') {
			const close = source.indexOf('>', index);
			if (close < 0) {
				current += source.slice(index);
				break;
			}
			const tag = source.slice(index, close + 1);
			const match = tag.match(/^<\/?\s*([a-zA-Z0-9]+)/);
			const name = match ? match[1].toLowerCase() : '';
			if (name === 'img') {
				flushLine();
				const src = tag.match(/src\s*=\s*["']([^"']+)["']/i);
				if (src) {
					// 后台可调整图片宽度（百分比）与对齐，这里一并解析出来交给组件渲染
					const styleAttr = (tag.match(/style\s*=\s*["']([^"']+)["']/i) || [])[1] || '';
					const widthMatch = styleAttr.match(/width\s*:\s*([\d.]+)%/i);
					const alignMatch = tag.match(/data-align\s*=\s*["']([^"']+)["']/i);
					const width = widthMatch ? Math.min(100, Math.max(10, parseFloat(widthMatch[1]))) : 100;
					blocks.push({
						type: 'image',
						src: src[1],
						width,
						align: alignMatch ? alignMatch[1] : 'left'
					});
				}
			} else if (name === 'br' || BLOCK_TAGS.has(name)) {
				flushLine();
			} else if (INLINE_TAGS.has(name)) {
				current += tag;
			}
			index = close + 1;
			continue;
		}
		if (char === '\n') {
			flushLine();
			index++;
			continue;
		}
		current += char;
		index++;
	}
	flushLine();
	return blocks;
}

/**
 * 解析单段 HTML 为行内片段：普通文字、加粗/斜体/下划线、可点击术语。
 * 术语片段只带 id，显示名称由组件用术语字典补齐。
 */
export function parseInlineSegments(html) {
	const source = String(html || '');
	const segs = [];
	let bold = false;
	let italic = false;
	let underline = false;
	let buffer = '';
	const flush = () => {
		if (!buffer) return;
		const text = decodeEntities(buffer);
		if (text) {
			segs.push({ text, bold, italic, underline });
		}
		buffer = '';
	};
	let index = 0;
	while (index < source.length) {
		if (source.startsWith(MARK_START, index)) {
			const end = source.indexOf(MARK_END, index + MARK_START.length);
			if (end > 0) {
				const id = Number(source.slice(index + MARK_START.length, end).trim());
				flush();
				if (Number.isFinite(id) && id > 0) {
					segs.push({ term: true, id });
				}
				index = end + MARK_END.length;
				continue;
			}
		}
		const char = source[index];
		if (char === '<') {
			const close = source.indexOf('>', index);
			if (close < 0) break;
			const tag = source.slice(index + 1, close).trim().toLowerCase();
			if (tag === 'strong' || tag === 'b') bold = true;
			else if (tag === '/strong' || tag === '/b') bold = false;
			else if (tag === 'em' || tag === 'i') italic = true;
			else if (tag === '/em' || tag === '/i') italic = false;
			else if (tag === 'u') underline = true;
			else if (tag === '/u') underline = false;
			index = close + 1;
			continue;
		}
		buffer += char;
		index++;
	}
	flush();
	return segs;
}
