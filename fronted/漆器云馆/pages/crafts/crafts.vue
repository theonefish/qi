<template>
	<view class="page">
		<page-head title="漆艺工艺" sub="查看材料、工序与适用范围" compact />

		<view class="craft-item" v-for="c in list" :key="c.id" hover-class="press" :hover-stay-time="80"
			@click="goDetail(c.id)">
			<view class="ci-badge"><text>工</text></view>
			<view class="ci-info">
				<text class="ci-name">{{ c.name }}</text>
				<text class="ci-overview">{{ toPlainText(c.overview) || '查看该项工艺的介绍与工序' }}</text>
			</view>
			<text class="ci-arrow">›</text>
		</view>

		<empty-state v-if="loaded && list.length === 0" text="暂无已发布工艺" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { toPlainText } from '../../utils/term.js';

	const list = ref([]);
	const loaded = ref(false);

	async function load() {
		try {
			list.value = (await api.crafts()) || [];
		} catch (e) { /* request 已提示 */ }
		loaded.value = true;
	}

	function goDetail(id) {
		uni.navigateTo({ url: '/pages/craft/craft?id=' + id });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
	.craft-item {
		display: flex; align-items: center; gap: $sp-5; background: $card-bg;
		border: $card-border; border-radius: $r-card; padding: $sp-5; margin-bottom: $gap-v;
	}
	.ci-badge {
		width: 80rpx; height: 80rpx; border-radius: $r-card; flex-shrink: 0;
		display: flex; align-items: center; justify-content: center;
		background: $grad-red; color: #e8c99a; font-size: $fs-title;
	}
	.ci-info { flex: 1; overflow: hidden; }
	.ci-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.ci-overview {
		display: block; font-size: $fs-meta; color: $muted; margin-top: $sp-1;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.ci-arrow { color: $gold-deep; font-size: 34rpx; }
</style>
