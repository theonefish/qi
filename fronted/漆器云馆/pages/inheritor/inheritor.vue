<template>
	<view class="page" v-if="person">
		<view class="head">
			<image v-if="person.photoUrl" :src="full(person.photoUrl)" class="photo" mode="aspectFill"
				lazy-load @click="previewPhoto" />
			<view v-else class="photo photo-fallback"><text>匠</text></view>
			<view class="head-info">
				<text class="kicker">INHERITOR · 传承人</text>
				<text class="name">{{ person.name }}</text>
				<rich-terms class="intro" v-if="person.intro" :text="person.intro" dark :term-map="termMap" @term="openTerm" />
			</view>
		</view>

		<view class="section" v-if="person.career">
			<section-title title="从艺经历" />
			<rich-terms :text="person.career" :term-map="termMap" @term="openTerm" />
		</view>
		<view class="section" v-if="person.story">
			<section-title title="传承故事" />
			<rich-terms :text="person.story" :term-map="termMap" @term="openTerm" />
		</view>

		<!-- 代表作品（FR-11：进入藏品详情） -->
		<view class="section" v-if="works.length">
			<section-title title="代表作品" />
			<view class="rel-card" v-for="w in works" :key="w.id" @click="goArtifact(w.id)">
				<image v-if="w.mainImageUrl" :src="full(w.mainImageUrl)" class="rel-img" mode="aspectFill" />
				<view v-else class="rel-img rel-fallback"><text>藏</text></view>
				<view class="rel-info">
					<text class="rel-name">{{ w.name }}</text>
					<text class="rel-kicker">查看器物档案</text>
				</view>
				<text class="rel-arrow">›</text>
			</view>
		</view>

		<!-- 擅长技艺（FR-11：进入工艺详情） -->
		<view class="section" v-if="crafts.length">
			<section-title title="擅长技艺" />
			<view class="craft-chips">
				<view class="craft-chip" v-for="c in crafts" :key="c.id" @click="goCraft(c.id)">
					<text>{{ c.name }}</text>
				</view>
			</view>
		</view>

		<view class="source" v-if="person.source"><text>资料来源：{{ person.source }}</text></view>

		<!-- 术语释义卡：点击正文中的术语词弹出 -->
		<term-sheet :term="termPopup" @close="termPopup = null" />
	</view>

	<!-- 加载失败 / 不存在兜底（口径对齐商品详情页）：失败可重试 -->
	<empty-state v-else-if="loadFailed" text="传承人加载失败，请检查网络后重试" action-text="重新加载" @action="retry" />
	<empty-state v-else-if="loaded" text="传承人不存在或已下架" />
</template>

<script setup>
	import { ref } from 'vue';
	import { onLoad } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { collectTermIdsFromHtml } from '../../utils/term.js';

	const person = ref(null);
	const works = ref([]);
	const crafts = ref([]);
	const termMap = ref({});
	const termPopup = ref(null);
	/** 详情加载状态：loadFailed 提供重试，loaded 且无数据说明传承人不存在/已下架 */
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
			const detail = await api.inheritor(id);
			person.value = detail.inheritor;
			works.value = detail.works || [];
			crafts.value = detail.crafts || [];
			// 浏览记录（FR-12 P1）：进入详情即记录，重复浏览只刷新时间
			api.recordHistory({ anonymousId: anonymousId(), targetType: 'inheritor', targetId: id }).catch(() => {});
			// 术语释义按需加载，不阻塞正文展示
			loadTerms([detail.inheritor.intro, detail.inheritor.career, detail.inheritor.story]);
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

	/** 人物照片全屏预览 */
	function previewPhoto() {
		const url = person.value && person.value.photoUrl;
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	function goArtifact(id) {
		uni.navigateTo({ url: '/pages/artifact/artifact?id=' + id });
	}

	function goCraft(id) {
		uni.navigateTo({ url: '/pages/craft/craft?id=' + id });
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
		padding: $sp-5 $gutter; display: flex; gap: $sp-6; align-items: center;
		color: $cream; background: $grad-ink;
	}
	.photo { width: 150rpx; height: 150rpx; border-radius: $r-pill; flex-shrink: 0; }
	.photo-fallback {
		display: flex; align-items: center; justify-content: center;
		background: #bd9360; color: #3a2924; font-size: $fs-display;
	}
	.head-info { flex: 1; min-width: 0; }
	.kicker { font-size: $fs-kicker; letter-spacing: 3rpx; color: $cream-2; display: block; }
	.name {
		display: block; font-size: $fs-title; font-weight: 500;
		letter-spacing: 4rpx; margin: 10rpx 0 $sp-2; color: $cream;
	}
	.intro { display: block; font-size: $fs-meta; color: #f1e0ce; line-height: 1.8; }
	.section { padding: $sp-6 $gutter 0; }
	.rich { display: block; }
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
	.craft-chips { display: flex; flex-wrap: wrap; gap: $sp-3; }
	.craft-chip {
		border: 1rpx solid $red2; color: $red; border-radius: $r-pill;
		padding: $sp-2 $sp-5; font-size: $fs-meta; background: rgba(156, 73, 57, .05);
	}
	.source { margin: $sp-6 $gutter 0; font-size: $fs-caption; color: #9b8c7c; }
</style>
