<template>
	<view class="page">
		<page-head title="传承人" sub="认识技艺背后的人" compact />

		<media-row v-for="p in list" :key="p.id"
			:image="p.photoUrl ? full(p.photoUrl) : ''"
			:title="p.name"
			:sub="toPlainText(p.intro) || '查看人物介绍'"
			round
			fallback-char="匠"
			@select="goDetail(p.id)" />

		<empty-state v-if="loaded && loadError" text="传承人资料加载失败，请检查网络后重试"
			action-text="重新加载" @action="retry" />
		<empty-state v-else-if="loaded && list.length === 0" text="暂无已发布的传承人" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onPullDownRefresh, onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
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
			const data = (await api.inheritors()) || [];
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
		goPage('/pages/inheritor/inheritor?id=' + id);
	}

	onShow(() => { load(); });

	onPullDownRefresh(async () => {
		await load();
		uni.stopPullDownRefresh();
	});
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
</style>
