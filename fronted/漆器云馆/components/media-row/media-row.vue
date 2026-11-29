<template>
	<!-- 列表横卡：缩略图 + 标题 + 副标 + 可选扩展区，供工艺/传承人/收藏/记录等列表复用 -->
	<view class="media-row" hover-class="press" :hover-stay-time="80" @click="onSelect">
		<image v-if="image" :class="['mr-thumb', { round }]" :src="image" mode="aspectFill" lazy-load />
		<view v-else :class="['mr-thumb', 'mr-fallback', { round }]">
			<text>{{ fallbackChar }}</text>
		</view>
		<view class="mr-body">
			<text class="mr-title">{{ title }}</text>
			<text class="mr-sub" v-if="sub">{{ sub }}</text>
		</view>
		<view class="mr-extra">
			<slot name="extra"></slot>
		</view>
		<text class="mr-arrow" v-if="arrow">›</text>
	</view>
</template>

<script setup>
	/**
	 * 列表横卡（easycom 自动注册）
	 * 用途：字为主的列表统一成同一套横卡结构，避免每页各写一份 flex 卡片。
	 * 图为主的网格（藏品）与大图（纹饰）不使用本组件。
	 */
	defineProps({
		/** 缩略图地址，为空时用 fallbackChar 占位 */
		image: { type: String, default: '' },
		/** 标题 */
		title: { type: String, default: '' },
		/** 副标题 */
		sub: { type: String, default: '' },
		/** 是否显示右箭头 */
		arrow: { type: Boolean, default: true },
		/** 圆形缩略图（传承人头像） */
		round: { type: Boolean, default: false },
		/** 无图时的占位字 */
		fallbackChar: { type: String, default: '·' }
	});

	// 事件名不用 tap/click，避免与原生事件同名导致小程序端重复触发
	const emit = defineEmits(['select']);

	function onSelect() {
		emit('select');
	}
</script>

<style lang="scss" scoped>
	.media-row {
		display: flex;
		align-items: center;
		gap: $sp-5;
		background: $card-bg;
		border: $card-border;
		border-radius: $r-card;
		padding: $sp-4;
		margin-bottom: $gap-v;
	}
	.mr-thumb {
		width: $thumb-w;
		height: $thumb-h;
		border-radius: $r-thumb;
		flex-shrink: 0;
		background: #e8dfd2;
	}
	.mr-thumb.round {
		width: $thumb-w;
		height: $thumb-w;
		border-radius: $r-pill;
	}
	.mr-fallback {
		display: flex;
		align-items: center;
		justify-content: center;
		background: $grad-red;
		color: #e8c99a;
		font-size: $fs-title;
	}
	.mr-body { flex: 1; min-width: 0; overflow: hidden; }
	.mr-title {
		display: block;
		font-size: $fs-item;
		font-weight: 600;
		color: $ink;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}
	.mr-sub {
		display: block;
		font-size: $fs-meta;
		color: $muted;
		margin-top: $sp-1;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}
	.mr-extra { flex-shrink: 0; }
	.mr-arrow { color: $gold-deep; font-size: 34rpx; flex-shrink: 0; }
</style>
