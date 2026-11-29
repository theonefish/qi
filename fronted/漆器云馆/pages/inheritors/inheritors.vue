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

		<empty-state v-if="loaded && list.length === 0" text="暂无已发布的传承人" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { toPlainText } from '../../utils/term.js';

	const list = ref([]);
	const loaded = ref(false);

	async function load() {
		try {
			list.value = (await api.inheritors()) || [];
		} catch (e) { /* request 已提示 */ }
		loaded.value = true;
	}

	function goDetail(id) {
		uni.navigateTo({ url: '/pages/inheritor/inheritor?id=' + id });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
</style>
