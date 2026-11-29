<template>
	<!-- 通用空状态：统一各页面的空列表提示与可选操作按钮，避免每页各写一套样式 -->
	<view class="empty-state">
		<text class="es-text">{{ text }}</text>
		<text class="es-hint" v-if="hint">{{ hint }}</text>
		<view class="es-action" v-if="actionText" @click="onAction">
			<text>{{ actionText }}</text>
		</view>
	</view>
</template>

<script setup>
	/**
	 * 空状态组件（easycom 自动注册，无需 import）
	 * 用途：列表无数据、筛选无结果时给出统一提示；带操作时提供清除筛选等出口。
	 */
	const props = defineProps({
		/** 提示文案 */
		text: { type: String, default: '暂无内容' },
		/** 补充说明，为空时不显示 */
		hint: { type: String, default: '' },
		/** 操作按钮文案，为空时不显示按钮 */
		actionText: { type: String, default: '' }
	});

	const emit = defineEmits(['action']);

	function onAction() {
		emit('action');
	}
</script>

<style lang="scss" scoped>
	/* 空态上下留白比常规间距大，保持视觉居中；左右留白由页面容器提供 */
	.empty-state { text-align: center; padding: 120rpx 0; }
	.es-text { color: $muted; font-size: $fs-meta; }
	.es-hint {
		display: block; font-size: $fs-meta; color: $muted; margin-top: $sp-2;
		line-height: 1.8; padding: 0 $sp-8;
	}
	.es-action {
		display: inline-block; margin-top: $sp-5; border: 1rpx solid $red2; color: $red;
		border-radius: $r-pill; padding: $sp-1 $sp-6; font-size: $fs-meta;
	}
</style>
