<template>
	<!-- 页面标题区：统一各页首屏层级，替代各页零散的 .page-head / 裸标题 -->
	<view class="page-head" :class="{ compact }">
		<view class="ph-main">
			<text class="ph-kicker" v-if="kicker">{{ kicker }}</text>
			<text class="ph-title">{{ title }}</text>
			<text class="ph-sub" v-if="sub">{{ sub }}</text>
		</view>
		<view class="ph-extra">
			<slot></slot>
		</view>
	</view>
</template>

<script setup>
	/**
	 * 页面标题区（easycom 自动注册，无需 import）
	 * 用途：给列表页与详情页提供统一的标题层级，避免页面开头直接堆卡片。
	 */
	defineProps({
		/** 主标题（必填） */
		title: { type: String, required: true },
		/** 副标题，通常写数量或说明 */
		sub: { type: String, default: '' },
		/** 英文小标，可选 */
		kicker: { type: String, default: '' },
		/** 紧凑模式：列表页用 true，上留白收一档 */
		compact: { type: Boolean, default: false }
	});
</script>

<style lang="scss" scoped>
	.page-head {
		display: flex;
		align-items: flex-end;
		justify-content: space-between;
		gap: $sp-3;
		/* 左右留白由所在页面的 .page 提供，避免与页面内边距叠加 */
		padding: $sp-4 0;
	}
	.page-head.compact { padding-top: $sp-2; }
	.ph-main { flex: 1; min-width: 0; }
	.ph-kicker {
		display: block;
		font-size: $fs-kicker;
		letter-spacing: 4rpx;
		color: $gold;
		margin-bottom: $sp-1;
	}
	.ph-title {
		display: block;
		font-size: $fs-title;
		font-weight: 600;
		color: $ink;
		line-height: 1.3;
	}
	.ph-sub {
		display: block;
		font-size: $fs-meta;
		color: $muted;
		margin-top: $sp-1;
	}
	.ph-extra { flex-shrink: 0; }
</style>
