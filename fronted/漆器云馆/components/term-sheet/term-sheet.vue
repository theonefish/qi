<template>
	<!-- 术语释义卡：底部弹出，点遮罩或按钮关闭，关闭后停留在原阅读位置 -->
	<view class="overlay" v-if="term" @click="$emit('close')">
		<view class="sheet" @click.stop>
			<view class="sheet-handle"></view>
			<text class="sheet-kicker">TERM · 术语释义</text>
			<text class="sheet-title">{{ term.name }}</text>
			<rich-text class="sheet-body" :nodes="toRichHtml(term.definition)"></rich-text>
			<text class="sheet-src" v-if="term.source">来源：{{ term.source }}</text>
			<button class="sheet-close" @click="$emit('close')">返回</button>
		</view>
	</view>
</template>

<script setup>
	import { toRichHtml } from '../../utils/term.js';

	/**
	 * 术语释义弹层（easycom 自动注册）
	 * 用途：详情页点击术语词后展示名称、释义与来源；term 为空时不渲染任何内容。
	 */
	defineProps({
		/** 术语对象：{ name, definition, source }，传 null 即关闭弹层 */
		term: { type: Object, default: null }
	});
	defineEmits(['close']);
</script>

<style lang="scss" scoped>
	.overlay {
		position: fixed; top: 0; left: 0; right: 0; bottom: 0; z-index: 60;
		background: rgba(28, 20, 17, .5); display: flex; align-items: flex-end;
	}
	.sheet {
		width: 100%; background: $paper2; border-radius: 32rpx 32rpx 0 0;
		padding: 20rpx 40rpx calc(40rpx + env(safe-area-inset-bottom));
	}
	.sheet-handle { width: 70rpx; height: 8rpx; border-radius: 6rpx; background: #ded2c1; margin: 0 auto 26rpx; }
	.sheet-kicker { font-size: 18rpx; color: $gold; letter-spacing: 3rpx; display: block; }
	.sheet-title { display: block; font-size: 40rpx; font-weight: 500; margin: 8rpx 0 16rpx; }
	.sheet-body { display: block; font-size: 26rpx; line-height: 1.9; color: #6b6157; }
	.sheet-src { display: block; font-size: 20rpx; color: #9b8c7c; margin-top: 16rpx; }
	.sheet-close { margin-top: 30rpx; background: #eee6da; color: #695b4d; border-radius: 44rpx; font-size: 24rpx; }
</style>
