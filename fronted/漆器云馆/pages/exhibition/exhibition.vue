<template>
	<view class="page">
		<!-- 鉴赏舞台：深色展厅 + 聚光，单品居中，左右切换（参考鉴赏页版式） -->
		<view class="stage">
			<view class="stage-top">
				<view class="stage-heading">
					<text class="stage-title">{{ banner.title || '鉴赏 · 必看' }}</text>
					<text class="stage-sub" v-if="banner.sub">{{ banner.sub }}</text>
				</view>
				<text class="stage-count" v-if="list.length">{{ pad(current + 1) }} / {{ pad(list.length) }}</text>
			</view>

			<swiper class="showcase" :current="current" :circular="list.length > 1" @change="onChange">
				<swiper-item v-for="(a, i) in list" :key="a.id">
					<view class="slide" @click="goDetail(a.id)">
						<view class="spotlight"></view>
						<image v-if="a.mainImageUrl" class="art-img" :src="full(a.mainImageUrl)" mode="aspectFit"
							@click.stop="previewArtifact(a.mainImageUrl)" />
						<view v-else class="art-img art-fallback"><text>藏</text></view>
						<view class="pedestal"></view>
						<text class="art-name">{{ a.name }}</text>
						<text class="art-meta">
							{{ catName(a.categoryId) }}<template v-if="a.era"> · {{ a.era }}</template>
						</text>
					</view>
				</swiper-item>
			</swiper>

			<view class="arrow arrow-left" v-if="list.length > 1" @click="step(-1)"><text>‹</text></view>
			<view class="arrow arrow-right" v-if="list.length > 1" @click="step(1)"><text>›</text></view>

			<view class="scroll-hint" v-if="list.length" @click="scrollToStory">
				<text class="hint-arrow">︿</text>
				<text class="hint-text">下滑，走进藏品的故事</text>
			</view>
		</view>

		<empty-state v-if="!loading && loadError && list.length === 0" text="藏品加载失败，请检查网络后重试"
			action-text="重新加载" @action="loadList" />
		<empty-state v-else-if="!loading && list.length === 0" text="暂无已发布藏品" />

		<!-- 藏品故事：沿用章节介绍的叙述版式（白色内容卡 + 分割线 + 正文） -->
		<view class="story" v-if="currentArtifact">
			<view class="story-head">
				<text class="story-kicker">THE STORY OF THE OBJECT</text>
				<text class="story-title">藏品的故事</text>
				<text class="story-name">{{ currentArtifact.name }}</text>
				<view class="story-meta">
					<text class="sm-item" v-if="catName(currentArtifact.categoryId)">{{ catName(currentArtifact.categoryId) }}</text>
					<text class="sm-item" v-if="currentArtifact.era">{{ currentArtifact.era }}</text>
					<text class="sm-item" v-if="currentArtifact.material">{{ currentArtifact.material }}</text>
				</view>
			</view>

			<view class="story-divider"></view>

			<view class="story-body">
				<rich-terms v-if="storyText" :text="storyText" :term-map="termMap" @term="openTerm" />
				<text class="story-empty" v-else>这件藏品的故事还在整理中。</text>
			</view>

			<!-- 折叠区块：工艺说明 / 纹饰寓意（数据已有，鉴赏页补齐展示维度） -->
			<view class="fold" v-if="detail && detail.craftDesc">
				<view class="fold-head" @click="toggleFold('craft')">
					<text class="fold-title">工艺说明</text>
					<text class="fold-caret">{{ folds.craft ? '︿' : '﹀' }}</text>
				</view>
				<view class="fold-body" v-if="folds.craft">
					<rich-terms :text="detail.craftDesc" :term-map="termMap" @term="openTerm" />
				</view>
			</view>
			<view class="fold" v-if="detail && detail.motifMeaning">
				<view class="fold-head" @click="toggleFold('motif')">
					<text class="fold-title">纹饰寓意</text>
					<text class="fold-caret">{{ folds.motif ? '︿' : '﹀' }}</text>
				</view>
				<view class="fold-body" v-if="folds.motif">
					<rich-terms :text="detail.motifMeaning" :term-map="termMap" @term="openTerm" />
				</view>
			</view>

			<view class="story-source" v-if="detail && detail.source">
				<text>资料来源：{{ detail.source }}</text>
			</view>

			<view class="archive-btn" hover-class="press" :hover-stay-time="80" @click="goDetail(currentArtifact.id)">
				<text>查看完整藏品档案 ›</text>
			</view>
		</view>

		<!-- 触底加载状态提示 -->
		<view class="list-status" v-if="list.length" @click="!finished && loadMore()">
			<text>{{ finished ? '已浏览全部藏品' : (loadingMore ? '加载中…' : '上滑加载更多') }}</text>
		</view>

		<!-- 术语释义卡：点击故事中的术语词弹出 -->
		<term-sheet :term="termPopup" @close="termPopup = null" />
	</view>
</template>

<script setup>
	import { ref, reactive, computed } from 'vue';
	import { onLoad, onShow, onReachBottom } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { collectTermIdsFromHtml } from '../../utils/term.js';
	import { goPage } from '../../utils/nav.js';

	const list = ref([]);
	const catMap = ref({});
	const current = ref(0);
	const detail = ref(null);
	const termMap = ref({});
	const termPopup = ref(null);
	const loading = ref(false);
	/** 列表加载失败标记：区分「没有藏品」与「请求失败」，失败时提供重试 */
	const loadError = ref(false);
	// 页面配置（ADM-12/13/14）：后台发布的舞台标题；未发布时走静态默认「鉴赏 · 必看」
	const pageConf = ref(null);
	const banner = computed(() => (pageConf.value && pageConf.value.banner) || {});
	// 触底分页：鉴赏列表超过 20 件时滑动到底部继续加载
	const pageNum = ref(1);
	const pageSize = 20;
	const finished = ref(false);
	const loadingMore = ref(false);
	// 折叠区块展开状态（切换藏品时保持用户偏好）
	const folds = reactive({ craft: false, motif: false });

	function toggleFold(key) {
		folds[key] = !folds[key];
	}

	/** 当前展示的藏品（列表项，含主图/名称/年代） */
	const currentArtifact = computed(() => list.value[current.value] || null);
	/** 当前藏品的故事正文（接口详情返回，story 可能带术语标记） */
	const storyText = computed(() => (detail.value && detail.value.story) || '');

	function pad(n) {
		return String(n || 0).padStart(2, '0');
	}

	function catName(id) {
		return catMap.value[id] || '';
	}

	/** 批量取术语释义：故事里没有 [[term:ID]] 标记时不发请求 */
	async function loadTerms(html) {
		const ids = collectTermIdsFromHtml([html]);
		if (!ids.length) return;
		try {
			const terms = (await api.terms(ids)) || [];
			const map = {};
			terms.forEach((t) => { map[t.id] = t; });
			termMap.value = map;
		} catch (e) { /* 释义加载失败不影响故事阅读 */ }
	}

	/** 点击术语词：未发布或已删除的术语给兜底提示 */
	function openTerm(id) {
		termPopup.value = termMap.value[id] || { name: '术语', definition: '暂无释义数据' };
	}

	/**
	 * 加载当前藏品的详情（故事正文、资料来源）。
	 * 左右快速切换时只保留最后一次请求的结果，避免旧响应覆盖新藏品。
	 */
	let loadingId = null;
	async function loadDetail(id) {
		if (!id || loadingId === id) return;
		loadingId = id;
		try {
			const d = await api.artifact(id);
			if (!currentArtifact.value || currentArtifact.value.id !== id) return;
			detail.value = d.artifact;
			loadTerms(d.artifact && d.artifact.story);
		} catch (e) {
			if (currentArtifact.value && currentArtifact.value.id === id) detail.value = null;
		} finally {
			if (loadingId === id) loadingId = null;
		}
	}

	async function loadList() {
		loading.value = true;
		loadError.value = false;
		// 舞台标题配置：后台已发布则覆盖，失败/未发布静默走默认
		api.pageConfig('exhibition')
			.then((conf) => { pageConf.value = conf; })
			.catch(() => {});
		try {
			const [page, cats] = await Promise.all([
				api.artifacts({ pageNum: 1, pageSize }),
				api.artifactCategories()
			]);
			list.value = (page && page.list) || [];
			const total = (page && page.total) || 0;
			pageNum.value = 1;
			finished.value = list.value.length >= total;
			const map = {};
			(cats || []).forEach((c) => { map[c.id] = c.name; });
			catMap.value = map;
			if (list.value.length) loadDetail(list.value[0].id);
		} catch (e) {
			// 失败不再伪装成「暂无藏品」，保留重试入口
			loadError.value = true;
		} finally {
			loading.value = false;
		}
	}

	/** 触底加载更多：藏品超过 20 件时不再只能看前 20 件（盘点 #4） */
	async function loadMore() {
		if (finished.value || loadingMore.value || loading.value || loadError.value) return;
		loadingMore.value = true;
		try {
			const page = await api.artifacts({ pageNum: pageNum.value + 1, pageSize });
			const batch = (page && page.list) || [];
			const total = (page && page.total) || 0;
			list.value = list.value.concat(batch);
			pageNum.value += 1;
			finished.value = list.value.length >= total || batch.length < pageSize;
		} catch (e) { /* 加载更多失败静默，用户可再次触底重试 */ } finally {
			loadingMore.value = false;
		}
	}

	/** 切回 tab 的静默刷新：藏品上下架、新内容可见；失败保留旧列表，不打断当前浏览位置 */
	async function refreshSilently() {
		try {
			const [page, cats] = await Promise.all([
				api.artifacts({ pageNum: 1, pageSize }),
				api.artifactCategories()
			]);
			const next = (page && page.list) || [];
			list.value = next;
			const total = (page && page.total) || 0;
			pageNum.value = 1;
			finished.value = next.length >= total;
			const map = {};
			(cats || []).forEach((c) => { map[c.id] = c.name; });
			catMap.value = map;
			if (current.value >= next.length) current.value = next.length ? next.length - 1 : 0;
			detail.value = null;
			loadDetail(currentArtifact.value && currentArtifact.value.id);
		} catch (e) { /* 静默刷新失败保留旧列表 */ }
	}

	function onChange(e) {
		current.value = e.detail.current;
		// 不再先置空 detail：旧故事保留到新详情到达，避免故事区白屏闪烁
		loadDetail(currentArtifact.value && currentArtifact.value.id);
	}

	/** 左右箭头切换：首尾循环 */
	function step(dir) {
		if (!list.value.length) return;
		const total = list.value.length;
		current.value = (current.value + dir + total) % total;
		loadDetail(currentArtifact.value && currentArtifact.value.id);
	}

	/** 下滑提示：定位到故事区顶部 */
	function scrollToStory() {
		const query = uni.createSelectorQuery();
		query.select('.story').boundingClientRect();
		query.selectViewport().scrollOffset();
		query.exec((res) => {
			if (res[0] && res[1]) {
				uni.pageScrollTo({ scrollTop: res[1].scrollTop + res[0].top - 8, duration: 300 });
			}
		});
	}

	function goDetail(id) {
		if (id) goPage('/pages/artifact/artifact?id=' + id);
	}

	/** 鉴赏大图全屏预览（阻止冒泡，不触发进详情） */
	function previewArtifact(url) {
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	onLoad(() => {
		loadList();
	});

	onShow(() => {
		// 首次进入由 onLoad 加载；之后每次切回 tab 静默刷新已加载列表
		if (list.value.length) {
			refreshSilently();
		} else if (!loading.value) {
			loadList();
		}
	});

	onReachBottom(() => {
		loadMore();
	});
</script>

<style lang="scss" scoped>
	/* 鉴赏页为深色展厅特例：主色取漆器金与墨褐，不套用米纸底 */
	.page { min-height: 100vh; background: #16100d; padding-bottom: $sp-8; }

	/* 折叠区块（工艺说明 / 纹饰寓意） */
	.fold {
		margin: $sp-3 $gutter 0; background: #fffdf8; border-radius: $r-card; overflow: hidden;
	}
	.fold-head { display: flex; justify-content: space-between; align-items: center; padding: $sp-4 $sp-5; }
	.fold-title { font-size: $fs-item; font-weight: 600; color: $ink; }
	.fold-caret { font-size: $fs-caption; color: $muted; }
	.fold-body { padding: 0 $sp-5 $sp-4; }
	.list-status {
		text-align: center; padding: $sp-4 0 $sp-1;
	}
	.list-status text { font-size: $fs-caption; color: rgba(232, 201, 154, .55); }

	.stage { position: relative; height: 900rpx; box-sizing: border-box; padding: 24rpx 32rpx 0; }
	.stage-top { display: flex; justify-content: space-between; align-items: baseline; padding: 0 8rpx; }
	.stage-heading { display: flex; flex-direction: column; gap: 4rpx; }
	.stage-title { font-size: 40rpx; font-weight: 500; letter-spacing: 6rpx; color: #e8c99a; }
	.stage-sub { font-size: $fs-caption; color: rgba(232, 201, 154, .55); }
	.stage-count { font-size: $fs-caption; letter-spacing: 2rpx; color: rgba(232, 201, 154, .55); }

	.showcase { height: 700rpx; margin-top: 8rpx; }
	.slide {
		position: relative; height: 100%; padding-top: 24rpx;
		display: flex; flex-direction: column; align-items: center;
	}
	/* 聚光：顶部椭圆光晕，让器物像悬浮展示 */
	.spotlight {
		position: absolute; left: 50%; top: 60rpx; width: 700rpx; height: 620rpx;
		transform: translateX(-50%); pointer-events: none;
		background: radial-gradient(ellipse at 50% 30%, rgba(232, 201, 154, .18) 0%, rgba(232, 201, 154, .05) 45%, rgba(232, 201, 154, 0) 72%);
	}
	.art-img { position: relative; z-index: 2; width: 560rpx; height: 500rpx; }
	.art-fallback {
		display: flex; align-items: center; justify-content: center;
		color: rgba(232, 201, 154, .35); font-size: 120rpx; font-family: Georgia, serif;
	}
	/* 展台碟：器物下方的椭圆阴影 */
	.pedestal {
		position: relative; z-index: 1; width: 420rpx; height: 44rpx; margin-top: -28rpx;
		border-radius: 50%;
		background: radial-gradient(ellipse at center, rgba(0, 0, 0, .7) 0%, rgba(0, 0, 0, 0) 70%);
	}
	.art-name {
		display: block; text-align: center; margin-top: 34rpx;
		font-size: 44rpx; font-weight: 500; letter-spacing: 4rpx; color: #f0dcb6;
	}
	.art-meta { display: block; text-align: center; margin-top: 12rpx; font-size: $fs-caption; letter-spacing: 2rpx; color: rgba(232, 201, 154, .6); }

	.arrow {
		position: absolute; top: 320rpx; width: 64rpx; height: 64rpx;
		display: flex; align-items: center; justify-content: center;
		color: #c9a25f; font-size: 56rpx; line-height: 1;
	}
	.arrow-left { left: 6rpx; }
	.arrow-right { right: 6rpx; }

	.scroll-hint { position: absolute; left: 0; right: 0; bottom: 0; text-align: center; }
	.hint-arrow { display: block; font-size: 34rpx; color: #c9a25f; }
	.hint-text { display: block; margin-top: 4rpx; font-size: $fs-caption; letter-spacing: 2rpx; color: rgba(232, 201, 154, .55); }

	/* ---------- 藏品故事（沿用章节介绍的叙述卡） ---------- */
	.story {
		position: relative; margin-top: 20rpx;
		background: $paper2; border-radius: 36rpx 36rpx 0 0;
		padding: 44rpx 40rpx calc(56rpx + env(safe-area-inset-bottom));
	}
	.story-kicker { display: block; font-size: $fs-kicker; letter-spacing: 4rpx; color: $gold-deep; }
	.story-title {
		display: block; margin-top: 10rpx;
		font-size: 52rpx; font-weight: 600; letter-spacing: 2rpx; line-height: 1.35; color: $ink;
	}
	.story-name { display: block; margin-top: 12rpx; font-size: 26rpx; color: $muted; line-height: 1.7; }
	.story-meta { display: flex; flex-wrap: wrap; gap: $sp-2; margin-top: 14rpx; }
	.sm-item {
		font-size: $fs-caption; color: $red; background: rgba(118, 45, 37, .08);
		border-radius: $r-pill; padding: 4rpx 18rpx;
	}
	.story-divider { height: 1rpx; background: $line; margin: 32rpx 0 0; }
	.story-body { padding-top: 28rpx; }
	.story-empty { display: block; font-size: 26rpx; color: $muted; line-height: 1.9; }
	.story-source { margin-top: $sp-5; font-size: $fs-caption; color: #9b8c7c; line-height: 1.8; }
	.archive-btn {
		margin-top: $sp-6; height: $btn-h; line-height: $btn-h; text-align: center;
		border: 1rpx solid $red2; color: $red; border-radius: $r-pill; font-size: $fs-body;
	}
</style>
