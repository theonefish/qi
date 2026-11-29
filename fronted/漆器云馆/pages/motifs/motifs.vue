<template>
	<view class="page">
		<page-head title="纹饰资料" sub="漆器纹样背后的文化与寓意" compact />

		<view class="motif-card" v-for="m in list" :key="m.id">
			<image v-if="m.imageUrl" :src="full(m.imageUrl)" mode="aspectFill" class="motif-img" lazy-load />
			<view v-else class="motif-img motif-img-fallback"><text>纹</text></view>
			<view class="motif-body">
				<text class="motif-name">{{ m.name }}</text>
				<text class="motif-explain">{{ toPlainText(m.culturalExplain) || '暂无文化解释' }}</text>
				<text class="motif-src" v-if="m.source">来源：{{ m.source }}</text>
			</view>
		</view>

		<empty-state v-if="!loading && list.length === 0" text="暂无已发布纹饰资料" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { toPlainText } from '../../utils/term.js';

	const list = ref([]);
	const loading = ref(false);

	async function load() {
		loading.value = true;
		try {
			list.value = (await api.motifs()) || [];
		} catch (e) { /* request 已提示 */ } finally {
			loading.value = false;
		}
	}

	onShow(() => {
		load();
	});
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-7; }
	.motif-card {
		background: $card-bg; border: $card-border; border-radius: $r-card;
		overflow: hidden; margin-bottom: $gap-v;
	}
	.motif-img { width: 100%; height: 340rpx; background: #e8dfd2; display: block; }
	.motif-img-fallback {
		display: flex; align-items: center; justify-content: center;
		color: #e8c99a; font-size: $fs-title; background: $grad-red;
	}
	.motif-body { padding: $sp-4 $sp-5 $sp-5; }
	.motif-name { display: block; font-size: $fs-section; font-weight: 600; color: $ink; }
	.motif-explain { display: block; font-size: $fs-body; color: $text-2; line-height: 1.9; margin-top: $sp-2; }
	.motif-src { display: block; font-size: $fs-caption; color: #9b8c7c; margin-top: $sp-2; }
</style>
