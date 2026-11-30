<template>
	<!-- 术语富文本：按段落解析成行内 text，术语与前后文字同行，点击弹释义 -->
	<view class="rich-terms">
		<template v-for="(block, bi) in blocks" :key="bi">
			<!-- 图片：宽度/对齐由后台正文设置，用行内样式控制，保持与文字节点同级；加载失败给占位而非裂图 -->
			<view v-if="block.type === 'image' && failedSrcs[block.src]" class="rt-img-fallback"
				:style="imgStyle(block)">
				<text>配图加载失败</text>
			</view>
			<image v-else-if="block.type === 'image'" class="rt-img" :src="fullUrl(block.src)" mode="widthFix"
				:style="imgStyle(block)" @error="markFailed(block.src)" @load="$emit('media-load')" />
			<view v-else class="rt-line" :class="{ 'rt-line-dark': dark }">
				<template v-for="(seg, si) in block.segs" :key="si">
					<text v-if="seg.term" class="rt-term" :class="{ 'rt-term-dark': dark }"
						@click="$emit('term', seg.id)">{{ termLabel(seg.id) }}</text>
					<text v-else class="rt-txt"
						:class="{ 'rt-bold': seg.bold, 'rt-italic': seg.italic, 'rt-underline': seg.underline, 'rt-dark': dark }">{{ seg.text }}</text>
				</template>
			</view>
		</template>
	</view>
</template>

<script setup>
	import { computed, reactive } from 'vue';
	import { parseInlineSegments, splitRichBlocks } from '../../utils/term.js';
	import { fullUrl } from '../../utils/api.js';

	/**
	 * 富文本 + 术语混排组件（easycom 自动注册）。
	 * 用途：藏品/工艺/传承人/文创详情页与章节正文统一走这里。
	 * 原理：小程序 rich-text 内部无法绑定点击事件，所以不整块交给 rich-text，
	 * 而是解析成「段落 → 行内片段」，普通文字和术语都用 text 渲染，
	 * 这样术语自然嵌入句子中，不会单独换行。
	 */
	const props = defineProps({
		/** 原始正文（富文本 HTML 或纯文本） */
		text: { type: String, default: '' },
		/** 深色背景上使用时传 true，正文与术语自动转浅色 */
		dark: { type: Boolean, default: false },
		/** 术语字典：ID -> { name, definition, source } */
		termMap: { type: Object, default: () => ({}) }
	});
	// media-load：正文图片加载完成会改变高度，通知父页面重测节点坐标
	defineEmits(['term', 'media-load']);

	const blocks = computed(() =>
		splitRichBlocks(props.text).map((block) => ({
			...block,
			segs: block.type === 'image' ? [] : parseInlineSegments(block.html)
		}))
	);

	function termLabel(id) {
		const term = props.termMap[id];
		return term ? term.name : '术语';
	}

	/** 图片加载失败占位：正文里的旧图 404 不再渲染成灰块/裂图 */
	const failedSrcs = reactive({});
	function markFailed(src) {
		if (src) failedSrcs[src] = true;
	}

	/** 图片行内样式：宽度百分比 + 对齐（块级元素用 margin auto 实现居中/右对齐） */
	function imgStyle(block) {
		const align = block.align || 'left';
		const margin = align === 'center' ? '8px auto'
			: align === 'right' ? '8px 0 8px auto' : '8px 0';
		return { width: (block.width || 100) + '%', display: 'block', margin };
	}
</script>

<style lang="scss" scoped>
	.rich-terms { display: block; }
	.rt-line { margin-bottom: 12rpx; }
	/* 正文与术语都设为行内 text，保证同一段落内自然换行排版 */
	.rt-txt { font-size: $fs-body; line-height: 2; color: #645b52; }
	.rt-line-dark .rt-txt { color: #f1e0ce; }
	.rt-term {
		font-size: $fs-body;
		line-height: 2;
		color: $red;
		border-bottom: 2rpx dashed $red2;
	}
	.rt-term-dark { color: #e8c99a; border-bottom-color: #e8c99a; }
	.rt-bold { font-weight: 600; }
	.rt-italic { font-style: italic; }
	.rt-underline { text-decoration: underline; }
	/* 宽度由后台设置的百分比控制（inline style），这里只负责圆角与块级呈现 */
	.rt-img { display: block; border-radius: 12rpx; }
	.rt-img-fallback {
		display: flex; align-items: center; justify-content: center;
		height: 120rpx; background: #efe7d9; border-radius: 12rpx;
	}
	.rt-img-fallback text { font-size: $fs-caption; color: #b3a795; }
</style>
