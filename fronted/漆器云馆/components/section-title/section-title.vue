<template>
	<!-- 区块标题：详情页各内容段的统一标题，带金色竖线 -->
	<view class="section-title">
		<text class="st-kicker" v-if="kicker">{{ kicker }}</text>
		<text class="st-text">{{ title }}</text>
	</view>
</template>

<script setup>
	/**
	 * 区块标题（easycom 自动注册）
	 * 用途：替换藏品/工艺/传承人/文创详情页里各自复制的 .s-title，
	 * 统一字号、金色竖线与下间距。
	 */
	defineProps({
		/** 区块名称（必填） */
		title: { type: String, required: true },
		/** 可选的英文小标 */
		kicker: { type: String, default: '' }
	});
</script>

<style lang="scss" scoped>
	.section-title {
		padding-left: 18rpx;
		border-left: 6rpx solid $gold;
		margin-bottom: $sp-3;
	}
	.st-kicker {
		display: block;
		font-size: $fs-kicker;
		letter-spacing: 4rpx;
		color: $gold;
		margin-bottom: $sp-1;
	}
	.st-text {
		display: block;
		font-size: $fs-section;
		font-weight: 600;
		color: $ink;
		line-height: 1.3;
	}
</style>
