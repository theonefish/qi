<template>
	<view class="page">
		<!-- 类别筛选（FR-13：按后台维护的商品类别筛选；无类别数据时只保留「全部」） -->
		<scroll-view scroll-x class="cat-bar">
			<view class="cat-inner">
				<view class="cat-chip" :class="{ active: activeCategory === null }" @click="switchCategory(null)">全部</view>
				<view class="cat-chip" v-for="c in categories" :key="c.id"
					:class="{ active: activeCategory === c.id }" @click="switchCategory(c.id)">{{ c.name }}</view>
			</view>
		</scroll-view>

		<!-- 商品列表（仅已发布商品，分批加载） -->
		<view class="list">
			<view class="prod-card" v-for="p in list" :key="p.id" @click="goDetail(p.id)">
				<view class="pc-img-wrap">
					<image v-if="p.mainImageUrl" :src="full(p.mainImageUrl)" mode="aspectFill" class="pc-img" lazy-load />
					<view v-else class="pc-img pc-fallback"><text>文</text></view>
				</view>
				<view class="pc-info">
					<text class="pc-name">{{ p.name }}</text>
					<text class="pc-brief">{{ p.brief || '查看商品详情与购买方式' }}</text>
					<text class="pc-price" v-if="p.displayPrice">{{ p.displayPrice }}</text>
				</view>
				<text class="pc-arrow">›</text>
			</view>
		</view>

		<view class="list-end" v-if="list.length && finished"><text>已加载全部商品</text></view>
		<empty-state v-if="!loading && loadError" text="商品加载失败，请检查网络后重试"
			action-text="重新加载" @action="retry" />
		<empty-state v-else-if="!loading && list.length === 0" text="暂无已发布文创商品" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow, onReachBottom, onPullDownRefresh } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';

	const categories = ref([]);
	const activeCategory = ref(null);
	const list = ref([]);
	const pageNum = ref(1);
	const pageSize = 10;
	const finished = ref(false);
	const loading = ref(false);
	/** 最近一次加载是否失败：用于区分「没有商品」与「请求出问题」 */
	const loadError = ref(false);

	/**
	 * 加载商品类别。
	 * 后端商品接口尚未开放时该请求会静默失败，此时仅保留「全部」筛选，不影响列表可用性。
	 */
	async function loadCategories() {
		try {
			categories.value = (await api.productCategories()) || [];
		} catch (e) { /* 静默降级 */ }
	}

	/**
	 * 加载商品列表，支持首屏重置与滚动续页。
	 * @param {boolean} reset 为 true 时从第一页重新加载
	 */
	async function load(reset) {
		if (loading.value) return;
		if (reset) {
			pageNum.value = 1;
			finished.value = false;
			list.value = [];
		}
		if (finished.value) return;
		loading.value = true;
		try {
			const page = await api.products({
				pageNum: pageNum.value,
				pageSize: pageSize,
				categoryId: activeCategory.value
			});
			loadError.value = false;
			list.value = list.value.concat(page.list || []);
			if (list.value.length >= (page.total || 0)) finished.value = true;
			pageNum.value += 1;
		} catch (e) {
			// 保留重试入口，不把请求失败伪装成「没有商品」
			loadError.value = true;
			finished.value = true;
		} finally {
			loading.value = false;
		}
	}

	/**
	 * 静默刷新已加载的商品：返回页面或下拉时调用，保持列表不闪空。
	 * 失败时保留旧数据，避免把用户正在看的内容清掉。
	 */
	async function refresh() {
		if (loading.value || !list.value.length) return;
		const keep = list.value.length;
		const categoryId = activeCategory.value;
		loading.value = true;
		try {
			const page = await api.products({ pageNum: 1, pageSize: Math.min(keep, 50), categoryId });
			// 请求期间用户切换了类别，则丢弃这次结果，由切换逻辑重新加载
			if (activeCategory.value !== categoryId) return;
			const next = page.list || [];
			const total = page.total || 0;
			list.value = next;
			finished.value = next.length >= total;
			pageNum.value = Math.ceil(next.length / pageSize) + 1;
			loadError.value = false;
		} catch (e) {
			// 刷新失败保留原列表
		} finally {
			loading.value = false;
		}
	}

	/** 加载失败后的重试入口 */
	function retry() {
		loadError.value = false;
		finished.value = false;
		load(true);
	}

	function switchCategory(id) {
		if (activeCategory.value === id) return;
		activeCategory.value = id;
		load(true);
	}

	function goDetail(id) {
		uni.navigateTo({ url: '/pages/product/product?id=' + id });
	}

	onShow(() => {
		if (!list.value.length) {
			loadCategories();
			load(true);
		} else {
			refresh();
		}
	});
	onReachBottom(() => { load(false); });
	onPullDownRefresh(() => {
		const task = list.value.length ? refresh() : load(true);
		Promise.resolve(task).finally(() => uni.stopPullDownRefresh());
	});
</script>

<style lang="scss" scoped>
	.page { padding-bottom: $sp-7; }
	.cat-bar {
		position: sticky; top: 0; z-index: 10; background: rgba(246, 241, 232, .97);
		padding: $sp-3 $gutter; border-bottom: 1rpx solid $line; white-space: nowrap;
	}
	.cat-inner { display: flex; gap: $sp-2; }
	.cat-chip {
		display: inline-block; border: 1rpx solid #ddd0be; color: #786b5f; border-radius: $r-pill;
		padding: $sp-2 $sp-5; font-size: $fs-meta;
	}
	.cat-chip.active { background: $red; border-color: $red; color: #fff5e8; }
	.list { padding: $sp-5 $gutter 0; }
	.prod-card {
		display: flex; align-items: center; gap: $sp-5; background: $card-bg;
		border: $card-border; border-radius: $r-card; padding: $sp-4; margin-bottom: $gap-v;
	}
	.pc-img-wrap {
		width: 160rpx; height: 160rpx; border-radius: $r-thumb;
		overflow: hidden; flex-shrink: 0; background: #e8dfd2;
	}
	.pc-img { width: 100%; height: 100%; display: block; }
	.pc-fallback {
		display: flex; align-items: center; justify-content: center;
		color: #e8c99a; font-size: $fs-title; background: $grad-red;
	}
	.pc-info { flex: 1; overflow: hidden; }
	.pc-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.pc-brief {
		display: block; font-size: $fs-meta; color: $muted; margin-top: $sp-1;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.pc-price { display: block; font-size: $fs-body; color: $red; font-weight: 600; margin-top: $sp-2; }
	.pc-arrow { color: $gold-deep; font-size: 34rpx; }
	.list-end { text-align: center; padding: $sp-6 0 $sp-2; font-size: $fs-meta; color: $muted; }
</style>
