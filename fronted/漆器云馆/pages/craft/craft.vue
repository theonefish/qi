<template>
	<view class="page" v-if="craft">
		<view class="head">
			<text class="kicker">CRAFT · 工艺档案</text>
			<text class="name">{{ craft.name }}</text>
			<rich-terms class="overview" v-if="craft.overview" :text="craft.overview" dark :term-map="termMap" @term="openTerm" />
			<rich-terms class="feature" v-if="craft.feature" :text="craft.feature" dark :term-map="termMap" @term="openTerm" />
		</view>

		<!-- 适用范围说明（FR-10：工序因器而异，不宣称通用） -->
		<view class="note" v-if="craft.scope">
			<text class="note-strong">适用范围：</text>
			<rich-terms :text="craft.scope" :term-map="termMap" @term="openTerm" />
		</view>

		<!-- 工序步骤（后台配置顺序，FR-10） -->
		<view class="section" v-if="steps.length">
			<section-title title="工序流程" />
			<view class="step-item" v-for="(s, idx) in steps" :key="s.id">
				<view class="st-no"><text>{{ idx + 1 }}</text></view>
				<view class="st-body">
					<text class="st-name">{{ s.name }}</text>
					<image v-if="s.mediaUrl" :src="full(s.mediaUrl)" mode="widthFix" class="st-img" lazy-load
						@click="previewStep(s.mediaUrl)" />
					<rich-terms class="st-intro" v-if="s.intro" :text="s.intro" :term-map="termMap" @term="openTerm" />
				</view>
			</view>
		</view>

		<!-- 关联代表性藏品（仅有效目标，FR-10） -->
		<view class="section" v-if="relatedArtifacts.length">
			<section-title title="关联藏品" />
			<view class="rel-card" v-for="a in relatedArtifacts" :key="a.id" @click="goArtifact(a.id)">
				<image v-if="a.mainImageUrl" :src="full(a.mainImageUrl)" class="rel-img" mode="aspectFill" />
				<view v-else class="rel-img rel-fallback"><text>藏</text></view>
				<view class="rel-info">
					<text class="rel-name">{{ a.name }}</text>
					<text class="rel-kicker">查看器物档案</text>
				</view>
				<text class="rel-arrow">›</text>
			</view>
		</view>

		<view class="source" v-if="craft.source"><text>资料来源：{{ craft.source }}</text></view>

		<!-- 术语释义卡：点击正文中的术语词弹出 -->
		<term-sheet :term="termPopup" @close="termPopup = null" />
	</view>

	<!-- 加载失败 / 不存在兜底（口径对齐商品详情页）：失败可重试 -->
	<empty-state v-else-if="loadFailed" text="工艺加载失败，请检查网络后重试" action-text="重新加载" @action="retry" />
	<empty-state v-else-if="loaded" text="工艺不存在或已下架" />
</template>

<script setup>
	import { ref } from 'vue';
	import { onLoad } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { collectTermIdsFromHtml } from '../../utils/term.js';

	const craft = ref(null);
	const steps = ref([]);
	const relatedArtifacts = ref([]);
	const termMap = ref({});
	const termPopup = ref(null);
	/** 详情加载状态：loadFailed 提供重试，loaded 且无数据说明工艺不存在/已下架 */
	const loadFailed = ref(false);
	const loaded = ref(false);
	let currentId = null;

	/** 批量取术语释义：正文里没有 [[term:ID]] 标记时不发请求 */
	async function loadTerms(fields) {
		const ids = collectTermIdsFromHtml(fields);
		if (!ids.length) return;
		try {
			const list = (await api.terms(ids)) || [];
			const map = {};
			list.forEach((t) => { map[t.id] = t; });
			termMap.value = map;
		} catch (e) { /* 释义加载失败不影响正文阅读 */ }
	}

	/** 点击术语词：未发布或已删除的术语给兜底提示 */
	function openTerm(id) {
		termPopup.value = termMap.value[id] || { name: '术语', definition: '暂无释义数据' };
	}

	async function load(id) {
		loadFailed.value = false;
		try {
			const detail = await api.craft(id);
			craft.value = detail.craft;
			steps.value = detail.steps || [];
			relatedArtifacts.value = detail.relatedArtifacts || [];
			// 浏览记录（FR-12 P1）：进入详情即记录，重复浏览只刷新时间
			api.recordHistory({ anonymousId: anonymousId(), targetType: 'craft', targetId: id }).catch(() => {});
			// 术语释义按需加载（含工序说明），不阻塞正文展示
			loadTerms([
				detail.craft.overview,
				detail.craft.feature,
				detail.craft.scope,
				...(detail.steps || []).map((s) => s.intro)
			]);
		} catch (e) {
			// 区分失败与不存在：失败给重试入口，不再整页空白
			loadFailed.value = true;
		} finally {
			loaded.value = true;
		}
	}

	/** 失败重试：按上次请求的 id 重新拉取 */
	function retry() {
		if (currentId) load(currentId);
	}

	/** 工序配图全屏预览 */
	function previewStep(url) {
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	function goArtifact(id) {
		uni.navigateTo({ url: '/pages/artifact/artifact?id=' + id });
	}

	onLoad((options) => {
		const id = Number(options.id);
		// 非法 id（旧链接、参数被截断）不发请求，直接按「不存在」兜底
		if (!Number.isFinite(id) || id <= 0) {
			loaded.value = true;
			return;
		}
		currentId = id;
		load(currentId);
	});
</script>

<style lang="scss" scoped>
	.page { padding-bottom: $sp-7; }
	.head {
		padding: $sp-5 $gutter; color: $cream;
		/* 工艺档案头渐变属特例（暖一档），不并入 $grad-red */
		background: radial-gradient(ellipse at 75% 20%, #a75c42 0%, #7e352d 45%, #351b1b 100%);
	}
	.kicker { font-size: $fs-kicker; letter-spacing: 4rpx; color: #e8c99a; display: block; }
	.name {
		display: block; font-size: $fs-title; font-weight: 500;
		letter-spacing: 6rpx; margin: 14rpx 0 $sp-3; color: $cream;
	}
	.overview { display: block; font-size: $fs-body; color: #f1e0ce; line-height: 1.9; }
	.feature { display: block; font-size: $fs-meta; color: $cream-2; line-height: 1.9; margin-top: $sp-2; }
	.note {
		margin: $sp-5 $gutter 0; background: $paper3; border-radius: $r-card;
		padding: $sp-4 $sp-5; font-size: $fs-meta; color: #685e52; line-height: 1.9;
	}
	.note-strong { color: #5a4030; font-weight: 600; }
	.section { padding: $sp-6 $gutter 0; }
	.step-item { display: flex; gap: $sp-5; padding: $sp-4 0; border-bottom: 1rpx solid $line; }
	.step-item:last-child { border-bottom: none; }
	.st-no {
		width: 56rpx; height: 56rpx; border-radius: $r-pill; flex-shrink: 0;
		display: flex; align-items: center; justify-content: center;
		background: #f1e6d7; color: $red; font-size: $fs-meta;
	}
	.st-body { flex: 1; }
	.st-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.st-img { width: 100%; border-radius: $r-thumb; margin: $sp-3 0; }
	.st-intro { display: block; font-size: $fs-meta; color: #6b6258; line-height: 1.9; margin-top: $sp-1; }
	.rel-card {
		display: flex; align-items: center; gap: $sp-4; background: $card-bg;
		border: 1rpx solid $line-soft; border-radius: $r-card; padding: $sp-4; margin-bottom: $sp-3;
	}
	.rel-img { width: $thumb-w; height: $thumb-h; border-radius: $r-thumb; background: #e8dfd2; flex-shrink: 0; }
	.rel-fallback { display: flex; align-items: center; justify-content: center; color: $gold-deep; font-size: $fs-title; }
	.rel-info { flex: 1; }
	.rel-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.rel-kicker { display: block; font-size: $fs-caption; color: $gold-deep; margin-top: 4rpx; }
	.rel-arrow { color: $gold-deep; font-size: 34rpx; }
	.source { margin: $sp-6 $gutter 0; font-size: $fs-caption; color: #9b8c7c; }
</style>
