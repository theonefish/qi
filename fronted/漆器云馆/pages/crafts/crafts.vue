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

		<empty-state v-if="loaded && loadError" text="工艺资料加载失败，请检查网络后重试"
			action-text="重新加载" @action="retry" />
		<empty-state v-else-if="loaded && list.length === 0" text="暂无已发布工艺" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onPullDownRefresh, onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { toPlainText } from '../../utils/term.js';
	import { goPage } from '../../utils/nav.js';

	const list = ref([]);
	const loaded = ref(false);
	const loadError = ref(false);
	/** 竞态门闩：onShow 频繁触发时避免旧响应晚到覆盖新数据 */
	let loadSeq = 0;

	async function load() {
		const seq = ++loadSeq;
		try {
			const data = (await api.crafts()) || [];
			if (seq !== loadSeq) return;
			list.value = data;
			loadError.value = false;
		} catch (e) {
			if (seq !== loadSeq) return;
			// 失败不再伪装成空态，给重试入口
			loadError.value = true;
		}
		loaded.value = true;
	}

	function retry() {
		load();
	}

	function goDetail(id) {
		goPage('/pages/craft/craft?id=' + id);
	}

	onShow(() => { load(); });

	onPullDownRefresh(async () => {
		await load();
		uni.stopPullDownRefresh();
	});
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
