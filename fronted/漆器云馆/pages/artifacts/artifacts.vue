<template>
	<view class="page">
		<!-- 类别标签页（对应参考图的「精选 / 商品 / 分类」横向标签） -->
		<scroll-view scroll-x class="tabs">
			<view class="tab-inner">
				<view class="tab tab-cat" @click="catSheet = true">
					<text>分类</text><text class="tab-caret">▾</text>
				</view>
				<view class="tab" :class="{ on: activeCategory === null }" @click="switchCategory(null)">全部</view>
				<view class="tab" v-for="c in categories" :key="c.id"
					:class="{ on: activeCategory === c.id }" @click="switchCategory(c.id)">{{ c.name }}</view>
			</view>
		</scroll-view>

		<!-- 排序栏（对应参考图的「综合 / 上新 / 价格」） -->
		<view class="sort">
			<text class="sort-item" :class="{ on: sortKey === 'default' }" @click="setSort('default')">综合</text>
			<text class="sort-item" :class="{ on: sortKey === 'new' }" @click="setSort('new')">上新</text>
			<text class="sort-item" :class="{ on: sortKey === 'price' }" @click="setSort('price')">
				价格 {{ sortKey === 'price' ? (priceAsc ? '↑' : '↓') : '↕' }}
			</text>
		</view>

		<!-- 说明条（参考图的促销条位置，改为交易说明，避免误导） -->
		<view class="notice">
			<text>本馆仅提供展示与购买引导，下单、支付与售后由合作商家提供</text>
		</view>

		<!-- 商品双列网格 -->
		<view class="grid">
			<view class="gcard" v-for="p in sortedList" :key="p.id" hover-class="press" :hover-stay-time="80"
				@click="goDetail(p.id)">
				<view class="gc-img-wrap">
					<image v-if="p.mainImageUrl" :src="full(p.mainImageUrl)" mode="aspectFill" class="gc-img" lazy-load />
					<view v-else class="gc-img gc-fallback"><text>文</text></view>
				</view>
				<view class="gc-body">
					<text class="gc-name">{{ p.name }}</text>
					<text class="gc-brief">{{ p.brief || '查看商品详情与购买方式' }}</text>
					<view class="gc-bottom">
						<text class="gc-price" v-if="p.displayPrice">{{ p.displayPrice }}</text>
						<text class="gc-cat" v-if="catName(p.categoryId)">{{ catName(p.categoryId) }}</text>
					</view>
				</view>
			</view>
		</view>

		<view class="list-end" v-if="list.length && finished"><text>已加载全部商品</text></view>
		<empty-state v-if="!loading && loadError" text="商品加载失败，请检查网络后重试"
			action-text="重新加载" @action="retry" />
		<empty-state v-else-if="!loading && list.length === 0" text="暂无已发布文创商品" />

		<!-- 分类面板：从标签行的「分类」入口打开，选中后回到列表筛选 -->
		<view class="cat-mask" v-if="catSheet" @click="catSheet = false">
			<view class="cat-panel" @click.stop>
				<view class="cp-head">
					<text class="cp-title">商品分类</text>
					<text class="cp-close" @click="catSheet = false">关闭</text>
				</view>
				<view class="cp-grid">
					<view class="cp-item" :class="{ on: activeCategory === null }" @click="pickCategory(null)">全部</view>
					<view class="cp-item" v-for="c in categories" :key="c.id"
						:class="{ on: activeCategory === c.id }" @click="pickCategory(c.id)">{{ c.name }}</view>
				</view>
				<text class="cp-empty" v-if="!categories.length">暂无可选分类，可在后台「商品分类」中维护</text>
			</view>
		</view>
	</view>
</template>

<script setup>
	import { ref, computed } from 'vue';
	import { onShow, onReachBottom } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { goPage } from '../../utils/nav.js';

	const categories = ref([]);
	const activeCategory = ref(null);
	/** 分类面板是否展开 */
	const catSheet = ref(false);
	const list = ref([]);
	const pageNum = ref(1);
	const pageSize = 10;
	const finished = ref(false);
	const loading = ref(false);
	/** 最近一次加载是否失败：用于区分「没有商品」与「请求出问题」 */
	const loadError = ref(false);
	/** 排序：综合（后台默认）/ 上新 / 价格 */
	const sortKey = ref('default');
	const priceAsc = ref(true);
	const catMap = ref({});

	function catName(id) {
		return catMap.value[id] || '';
	}

	/**
	 * 排序后的展示列表。
	 * 后端列表接口未提供排序参数，这里对已加载数据做客户端排序（商品量小，足够用）。
	 */
	const sortedList = computed(() => {
		const arr = list.value.slice();
		if (sortKey.value === 'new') {
			arr.sort((a, b) => (b.id || 0) - (a.id || 0));
		} else if (sortKey.value === 'price') {
			const priceOf = (p) => {
				const num = String(p.displayPrice || '').replace(/[^\d.]/g, '');
				return num ? Number(num) : Number.POSITIVE_INFINITY;
			};
			arr.sort((a, b) => (priceAsc.value ? priceOf(a) - priceOf(b) : priceOf(b) - priceOf(a)));
		}
		return arr;
	});

	/** 类别字典：接口未开放时静默降级，只保留「全部」 */
	async function loadCategories() {
		try {
			const cats = (await api.productCategories()) || [];
			categories.value = cats;
			const map = {};
			cats.forEach((c) => { map[c.id] = c.name; });
			catMap.value = map;
		} catch (e) { /* 静默降级 */ }
	}

	/**
	 * 加载商品列表，支持首屏重置与滚动续页。
	 * 用请求序号丢弃过期响应：切换分类/重试时，旧请求晚到不会覆盖新筛选结果。
	 * @param {boolean} reset 为 true 时从第一页重新加载
	 */
	let loadSeq = 0;
	async function load(reset) {
		if (!reset && (loading.value || finished.value)) return;
		if (reset) {
			pageNum.value = 1;
			finished.value = false;
			loadError.value = false;
			list.value = [];
		}
		const seq = ++loadSeq;
		const categoryId = activeCategory.value;
		loading.value = true;
		try {
			const page = await api.products({
				pageNum: pageNum.value,
				pageSize: pageSize,
				categoryId
			});
			if (seq !== loadSeq || categoryId !== activeCategory.value) return;
			loadError.value = false;
			list.value = list.value.concat(page.list || []);
			if (list.value.length >= (page.total || 0)) finished.value = true;
			pageNum.value += 1;
		} catch (e) {
			// 保留重试入口，不把请求失败伪装成「没有商品」；也不置 finished，失败后仍可重试
			if (seq !== loadSeq) return;
			loadError.value = true;
		} finally {
			if (seq === loadSeq) loading.value = false;
		}
	}

	/**
	 * 静默刷新已加载商品：切回 tab 时保持列表不闪空，失败保留旧数据。
	 * 按 50 条分批拉取到与已加载相同的条数，避免超出单页上限导致内容"消失"。
	 */
	async function refresh() {
		if (loading.value || !list.value.length) return;
		const keep = list.value.length;
		const categoryId = activeCategory.value;
		const seq = ++loadSeq;
		loading.value = true;
		try {
			let collected = [];
			let fetchPage = 1;
			let total = 0;
			while (collected.length < keep) {
				const page = await api.products({ pageNum: fetchPage, pageSize: 50, categoryId });
				if (seq !== loadSeq || categoryId !== activeCategory.value) return;
				total = page.total || 0;
				const batch = page.list || [];
				collected = collected.concat(batch);
				if (batch.length < 50 || collected.length >= total) break;
				fetchPage += 1;
			}
			if (seq !== loadSeq || categoryId !== activeCategory.value) return;
			const next = collected.slice(0, keep);
			list.value = next;
			finished.value = next.length >= total;
			pageNum.value = Math.ceil(next.length / pageSize) + 1;
			loadError.value = false;
		} catch (e) { /* 刷新失败保留原列表 */ } finally {
			if (seq === loadSeq) loading.value = false;
		}
	}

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

	/** 分类面板选择：关闭面板并按所选分类重新筛选 */
	function pickCategory(id) {
		catSheet.value = false;
		switchCategory(id);
	}

	/** 排序切换：再次点击「价格」在升/降序之间切换 */
	function setSort(key) {
		if (key === 'price' && sortKey.value === 'price') {
			priceAsc.value = !priceAsc.value;
			return;
		}
		sortKey.value = key;
		if (key === 'price') priceAsc.value = true;
	}

	function goDetail(id) {
		goPage('/pages/product/product?id=' + id);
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
</script>

<style lang="scss" scoped>
	.page { padding-bottom: $sp-7; }

	/* ---------- 类别标签页 ---------- */
	.tabs { white-space: nowrap; padding: $sp-4 $gutter 0; }
	.tab-inner { display: flex; gap: $sp-6; }
	.tab {
		display: inline-block; font-size: $fs-section; color: $muted;
		padding-bottom: $sp-2; border-bottom: 4rpx solid transparent;
	}
	.tab.on { color: $ink; font-weight: 600; border-bottom-color: $red; }
	/* 「分类」入口：带下拉箭头，点击展开分类面板 */
	.tab-cat { display: inline-flex; align-items: center; gap: 6rpx; color: $ink; font-weight: 600; }
	.tab-caret { font-size: $fs-caption; color: $muted; }

	/* ---------- 分类面板 ---------- */
	.cat-mask {
		position: fixed; left: 0; top: 0; right: 0; bottom: 0; z-index: 60;
		background: rgba(28, 20, 17, .45); display: flex; align-items: flex-end;
	}
	.cat-panel {
		width: 100%; background: $paper2; border-radius: 32rpx 32rpx 0 0;
		padding: $sp-5 $gutter calc($sp-6 + env(safe-area-inset-bottom));
	}
	.cp-head { display: flex; align-items: center; justify-content: space-between; }
	.cp-title { font-size: $fs-section; font-weight: 600; color: $ink; }
	.cp-close { font-size: $fs-meta; color: $muted; }
	.cp-grid { display: flex; flex-wrap: wrap; gap: $sp-3; margin-top: $sp-4; }
	.cp-item {
		min-width: 160rpx; text-align: center; padding: $sp-3 $sp-4;
		font-size: $fs-meta; color: #5f564c; background: $paper3; border-radius: $r-input;
	}
	.cp-item.on { background: $red; color: #fff5e8; }
	.cp-empty { display: block; margin-top: $sp-4; font-size: $fs-caption; color: $muted; }

	/* ---------- 排序栏 ---------- */
	.sort {
		display: flex; gap: $sp-6; padding: $sp-3 $gutter;
		border-top: 1rpx solid $line; border-bottom: 1rpx solid $line; background: $paper2;
	}
	.sort-item { font-size: $fs-meta; color: $muted; }
	.sort-item.on { color: $red; font-weight: 600; }

	/* ---------- 说明条 ---------- */
	.notice {
		margin: $sp-3 $gutter 0; padding: $sp-3 $sp-4;
		background: rgba(156, 73, 57, .08); border-radius: $r-input;
	}
	.notice text { font-size: $fs-caption; color: #8a4a3c; line-height: 1.6; }

	/* ---------- 商品双列网格 ---------- */
	.grid { display: flex; flex-wrap: wrap; justify-content: space-between; padding: $sp-4 $gutter 0; }
	.gcard {
		/* 两列：750 - 2×32 = 686，单卡 332 + 列间 22 正好铺满 */
		width: 332rpx; margin-bottom: $gap; background: $paper2;
		border: $card-border; border-radius: $r-card; overflow: hidden;
	}
	.gc-img-wrap { width: 100%; height: 332rpx; background: #e8dfd2; }
	.gc-img { width: 100%; height: 100%; display: block; }
	.gc-fallback {
		display: flex; align-items: center; justify-content: center;
		color: #e8c99a; font-size: $fs-title; background: $grad-red;
	}
	.gc-body { padding: $sp-3 $sp-4 $sp-4; }
	.gc-name {
		display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2;
		overflow: hidden; font-size: $fs-item; font-weight: 600; color: $ink; line-height: 1.45;
	}
	.gc-brief {
		display: block; margin-top: 8rpx; font-size: $fs-caption; color: $muted;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.gc-bottom { display: flex; align-items: baseline; justify-content: space-between; gap: $sp-2; margin-top: $sp-2; }
	.gc-price { font-size: $fs-section; font-weight: 600; color: $red; }
	.gc-cat { font-size: $fs-kicker; color: $gold-deep; flex-shrink: 0; }
	.list-end { text-align: center; padding: $sp-6 0 $sp-2; font-size: $fs-meta; color: $muted; }
</style>
