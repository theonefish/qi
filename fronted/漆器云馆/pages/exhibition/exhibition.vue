<template>
	<view class="page">
		<!-- 鉴赏舞台：深色展厅 + 聚光，单品居中，左右切换（参考鉴赏页版式） -->
		<view class="stage">
			<view class="stage-top">
				<view class="stage-heading">
					<text class="stage-eyebrow" v-if="banner.eyebrow">{{ banner.eyebrow }}</text>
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

		<!-- 首次加载列表期间给个占位，避免深色舞台下没有任何反馈 -->
		<view class="list-status" v-if="loading && list.length === 0">
			<text>展厅准备中…</text>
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
		// 记下发请求时的藏品 id，慢响应回来时若已切换藏品就丢弃，避免释义贴错对象
		const requestId = currentArtifact.value && currentArtifact.value.id;
		try {
			const terms = (await api.terms(ids)) || [];
			if (!currentArtifact.value || currentArtifact.value.id !== requestId) return;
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
	// 详情已成功加载的藏品 id：箭头与 swiper change 可能都触发切换，用它判断是否重复请求
	let loadedDetailId = null;
	async function loadDetail(id) {
		if (!id || loadingId === id) return;
		loadingId = id;
		try {
			const d = await api.artifact(id);
			if (!currentArtifact.value || currentArtifact.value.id !== id) return;
			detail.value = d.artifact;
			loadedDetailId = id;
			loadTerms(d.artifact && d.artifact.story);
		} catch (e) {
			if (currentArtifact.value && currentArtifact.value.id === id) {
				detail.value = null;
				loadedDetailId = null;
			}
		} finally {
			if (loadingId === id) loadingId = null;
		}
	}

	/** 展示当前藏品详情：切到别的藏品先清空旧故事，同一件已加载过则不重复请求 */
	function showCurrentDetail() {
		const id = currentArtifact.value && currentArtifact.value.id;
		// detail 已被清空（比如快速切走又切回）时即便 id 相同也要重新拉，避免故事空白
		const sameArtifact = id && loadedDetailId === id && !!detail.value;
		// 新藏品名配旧藏品故事会误导用户，切换瞬间先清空，等新详情返回再渲染
		if (!sameArtifact) detail.value = null;
		if (!id || sameArtifact) return;
		loadDetail(id);
	}

	async function loadList() {
		loading.value = true;
		loadError.value = false;
		// 舞台标题配置：后台已发布则覆盖，失败/未发布静默走默认
		api.pageConfig('exhibition')
			.then((conf) => { pageConf.value = conf; })
			.catch(() => {});
		// 分类单独请求并静默降级：拿不到分类时 catName() 返回空字符串，不能拖垮整个展厅
		api.artifactCategories()
			.then((cats) => {
				const map = {};
				(cats || []).forEach((c) => { map[c.id] = c.name; });
				catMap.value = map;
			})
			.catch(() => {});
		try {
			const page = await api.artifacts({ pageNum: 1, pageSize });
			list.value = (page && page.list) || [];
			const total = (page && page.total) || 0;
			pageNum.value = 1;
			finished.value = list.value.length >= total;
			if (list.value.length) loadDetail(list.value[0].id);
		} catch (e) {
			// 仅列表失败才显示错误态，保留重试入口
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
		} catch (e) { /* 加载更多失败：接口层已提示网络异常，已加载内容保留，用户可再次触底重试 */ } finally {
			loadingMore.value = false;
		}
	}

	/** 切回 tab 的静默刷新：按已加载页数逐页重拉，藏品上下架、新内容可见；失败保留旧列表，不打断当前浏览位置 */
	async function refreshSilently() {
		try {
			// 已经加载了多少页就重拉多少页，避免只取第 1 页把触底加载的内容全丢掉
			const loadedPages = Math.max(1, Math.ceil(list.value.length / pageSize));
			// 记住正在看的藏品，刷新后尽量停留在同一件上
			const keepId = currentArtifact.value && currentArtifact.value.id;
			const pages = [];
			for (let i = 1; i <= loadedPages; i++) {
				const page = await api.artifacts({ pageNum: i, pageSize });
				pages.push(page);
				// 不满一页说明后面没有更多了，提前结束，减少无意义请求
				if (!page || !page.list || page.list.length < pageSize) break;
			}
			// 分类失败不影响列表刷新，最多分类名暂时为空
			const cats = await api.artifactCategories().catch(() => null);
			const next = pages.reduce((acc, page) => acc.concat((page && page.list) || []), []);
			const total = (pages[0] && pages[0].total) || 0;
			list.value = next;
			pageNum.value = pages.length || 1;
			finished.value = next.length >= total;
			if (cats) {
				const map = {};
				cats.forEach((c) => { map[c.id] = c.name; });
				catMap.value = map;
			}
			// 原藏品还在就停在它身上；已下架则回到第 0 件
			const keepIndex = keepId ? next.findIndex((a) => a.id === keepId) : -1;
			current.value = keepIndex >= 0 ? keepIndex : 0;
			showCurrentDetail();
		} catch (e) { /* 静默刷新失败保留旧列表 */ }
	}

	function onChange(e) {
		current.value = e.detail.current;
		// 统一切换入口：换藏品先清空旧故事，再按需加载新详情
		showCurrentDetail();
	}

	/** 左右箭头切换：首尾循环。只改 current，详情交给 onChange；部分平台不触发 change 时这里兜底 */
	function step(dir) {
		if (!list.value.length) return;
		const total = list.value.length;
		current.value = (current.value + dir + total) % total;
		// 与 onChange 共用同一套去重判断，同一件藏品不会请求两次
		showCurrentDetail();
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
	/* 舞台英文眉题：沿用 kicker 小字尺寸，颜色与副标题一致，深色底上更协调 */
	.stage-eyebrow { font-size: $fs-kicker; letter-spacing: 4rpx; color: rgba(232, 201, 154, .55); }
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
