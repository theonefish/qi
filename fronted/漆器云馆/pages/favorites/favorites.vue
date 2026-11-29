<template>
	<view class="page">
		<page-head title="我的收藏" sub="收藏的藏品会出现在这里" compact />

		<media-row v-for="f in list" :key="f.targetId"
			:image="f.mainImageUrl ? full(f.mainImageUrl) : ''"
			:title="f.name"
			:sub="'收藏于 ' + formatTime(f.favoriteTime)"
			fallback-char="藏"
			@select="goDetail(f.targetId)" />

		<empty-state v-if="loaded && list.length === 0" text="还没有收藏藏品，去藏品页看看吧" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';

	const list = ref([]);
	const loaded = ref(false);

	function formatTime(t) {
		return t ? String(t).replace('T', ' ').slice(0, 16) : '';
	}

	async function load() {
		try {
			list.value = (await api.favorites(anonymousId())) || [];
		} catch (e) { /* request 已提示 */ }
		loaded.value = true;
	}

	function goDetail(id) {
		uni.navigateTo({ url: '/pages/artifact/artifact?id=' + id });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
</style>
