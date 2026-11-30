<template>
	<view class="page">
		<page-head title="我的收藏" sub="收藏的藏品会出现在这里" compact />

		<media-row v-for="f in list" :key="f.targetId"
			:image="f.mainImageUrl ? full(f.mainImageUrl) : ''"
			:title="f.name"
			:sub="'收藏于 ' + formatTime(f.favoriteTime)"
			fallback-char="藏"
			@select="goDetail(f.targetId)">
			<template #extra>
				<text class="unfav" hover-class="press" :hover-stay-time="80"
					@click.stop="unfavorite(f)">取消收藏</text>
			</template>
		</media-row>

		<!-- 错误态仅在无数据时显示：已有列表时保留展示，不被错误提示覆盖 -->
		<empty-state v-if="loaded && loadError && list.length === 0" text="收藏加载失败，请检查网络后重试"
			action-text="重新加载" @action="load" />
		<empty-state v-else-if="loaded && list.length === 0" text="还没有收藏藏品"
			hint="在云展馆鉴赏或藏品详情页点击「♡ 收藏」即可加入"
			action-text="去云展馆看看" @action="goExhibition" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { goPage } from '../../utils/nav.js';

	const list = ref([]);
	const loaded = ref(false);
	const loadError = ref(false);

	function formatTime(t) {
		return t ? String(t).replace('T', ' ').slice(0, 16) : '';
	}

	async function load() {
		try {
			list.value = (await api.favorites(anonymousId())) || [];
			loadError.value = false;
		} catch (e) {
			loadError.value = true;
		}
		loaded.value = true;
	}

	/** 列表内直接取消收藏：不必再点进详情页操作 */
	function unfavorite(f) {
		uni.showModal({
			title: '取消收藏',
			content: `取消收藏「${f.name}」？`,
			confirmColor: '#762d25',
			success: async (res) => {
				if (!res.confirm) return;
				try {
					await api.removeFavorite({
						anonymousId: anonymousId(), targetType: 'artifact', targetId: f.targetId
					});
					list.value = list.value.filter((x) => x.targetId !== f.targetId);
					uni.showToast({ title: '已取消收藏', icon: 'none' });
				} catch (e) { /* request 已提示 */ }
			}
		});
	}

	function goDetail(id) {
		goPage('/pages/artifact/artifact?id=' + id);
	}

	function goExhibition() {
		uni.switchTab({ url: '/pages/exhibition/exhibition' });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
	.unfav {
		font-size: $fs-meta; color: $red;
		padding: $sp-1 $sp-3; border: 1rpx solid rgba(156, 73, 57, .4); border-radius: $r-pill;
	}
</style>
