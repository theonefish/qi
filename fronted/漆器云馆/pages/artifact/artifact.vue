<template>
	<view class="page" v-if="artifact">
		<!-- 主图（多角度图片 P2，本期以高清主图 + 局部观察为准） -->
		<view class="main-img-wrap">
			<image v-if="artifact.mainImageUrl" :src="full(artifact.mainImageUrl)" mode="aspectFill"
				class="main-img" @click="previewMain" />
			<view v-else class="main-img-fallback"><text>藏</text></view>
		</view>

		<view class="head">
			<text class="name">{{ artifact.name }}</text>
			<view class="meta-chips">
				<text class="chip" v-if="categoryName">{{ categoryName }}</text>
				<text class="chip" v-if="artifact.era">{{ artifact.era }}</text>
				<text class="chip" v-if="artifact.material">{{ artifact.material }}</text>
			</view>
			<!-- 收藏（FR-09：仅藏品，状态与我的收藏一致） -->
			<view class="fav-btn" :class="{ active: favorited }" @click="toggleFavorite">
				<text>{{ favorited ? '♥ 已收藏' : '♡ 收藏' }}</text>
			</view>
		</view>

		<!-- 档案模块：无数据整块隐藏（FR-08）；富文本图文混排 -->
		<view class="section" v-if="artifact.craftDesc">
			<section-title title="工艺说明" />
			<rich-terms :text="artifact.craftDesc" :term-map="termMap" @term="openTerm" />
		</view>
		<view class="section" v-if="artifact.story">
			<section-title title="文化故事" />
			<rich-terms :text="artifact.story" :term-map="termMap" @term="openTerm" />
		</view>
		<view class="section" v-if="artifact.motifMeaning">
			<section-title title="纹饰寓意" />
			<rich-terms :text="artifact.motifMeaning" :term-map="termMap" @term="openTerm" />
		</view>

		<!-- 关联内容（5.4：仅有效目标） -->
		<view class="section" v-if="relations.length">
			<section-title title="相关内容" />
			<view class="relation-card" v-for="r in relations" :key="r.targetType + '-' + r.targetId"
				@click="openRelation(r)">
				<image v-if="r.image" :src="full(r.image)" class="rel-thumb" mode="aspectFill" />
				<view v-else class="rel-thumb rel-fallback"><text>{{ typeChar(r.targetType) }}</text></view>
				<view class="rel-info">
					<text class="rel-kicker">{{ typeLabel(r.targetType) }}</text>
					<text class="rel-name">{{ r.name }}</text>
				</view>
				<text class="rel-arrow">›</text>
			</view>
		</view>

		<!-- 回到主线（FR-04：回到关联章节） -->
		<view class="back-main" v-if="chapterRelation" @click="backToMain">
			<text>回到主线 · {{ chapterRelation.name }}</text>
		</view>

		<view class="source" v-if="artifact.source">
			<text>资料来源：{{ artifact.source }}<template v-if="artifact.authorizationNote">｜{{ artifact.authorizationNote }}</template></text>
		</view>

		<!-- 术语释义卡：点击正文中的术语词弹出 -->
		<term-sheet :term="termPopup" @close="termPopup = null" />
	</view>

	<!-- 加载失败 / 不存在兜底（口径对齐商品详情页）：失败可重试 -->
	<empty-state v-else-if="loadFailed" text="藏品加载失败，请检查网络后重试" action-text="重新加载" @action="retry" />
	<empty-state v-else-if="loaded" text="藏品不存在或已下架" />
</template>

<script setup>
	import { ref } from 'vue';
	import { onLoad } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId, report } from '../../utils/visitor.js';
	import { collectTermIdsFromHtml } from '../../utils/term.js';

	const artifact = ref(null);
	/** 详情加载状态：loadFailed 提供重试，loaded 且无数据说明藏品不存在/已下架 */
	const loadFailed = ref(false);
	const loaded = ref(false);
	let currentId = null;
	const categoryName = ref('');
	const relations = ref([]);
	const favorited = ref(false);
	const chapterRelation = ref(null);
	const termMap = ref({});
	const termPopup = ref(null);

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

	function typeLabel(t) {
		return { chapter: '关联章节', craft: '相关工艺', inheritor: '相关人物' }[t] || '关联内容';
	}

	function typeChar(t) {
		return { chapter: '章', craft: '工', inheritor: '匠' }[t] || '·';
	}

	async function load(id) {
		loadFailed.value = false;
		try {
			const detail = await api.artifact(id);
			artifact.value = detail.artifact;
			categoryName.value = detail.categoryName || '';
			relations.value = detail.relations || [];
			chapterRelation.value = relations.value.find((r) => r.targetType === 'chapter') || null;
			// 浏览记录（FR-12 P1）：进入详情即记录，重复浏览只刷新时间
			api.recordHistory({ anonymousId: anonymousId(), targetType: 'artifact', targetId: id }).catch(() => {});
			// 收藏态独立拉取：失败只影响收藏按钮，不能连带详情与术语（原先 await 在 try 内会整块跳过）
			api.isFavorite(anonymousId(), 'artifact', id)
				.then((v) => { favorited.value = !!v; })
				.catch(() => {});
			// 术语释义按需加载，不阻塞正文展示
			loadTerms([detail.artifact.craftDesc, detail.artifact.story, detail.artifact.motifMeaning]);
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

	async function toggleFavorite() {
		const id = artifact.value.id;
		try {
			if (favorited.value) {
				await api.removeFavorite({ anonymousId: anonymousId(), targetType: 'artifact', targetId: id });
				favorited.value = false;
				uni.showToast({ title: '已取消收藏', icon: 'none' });
			} else {
				await api.addFavorite({ anonymousId: anonymousId(), targetType: 'artifact', targetId: id });
				favorited.value = true;
				uni.showToast({ title: '已加入收藏', icon: 'none' });
			}
		} catch (e) { /* request 已提示 */ }
	}

	/** 图片全屏查看（FR-08）：后端当前仅提供主图，后续支持多角度图时在此扩展 urls 即可 */
	function previewMain() {
		const url = artifact.value && artifact.value.mainImageUrl;
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	function openRelation(r) {
		// 从藏品发起的跳转不携带章节上下文，7.11 的 click_relation 统计以章节内跳转为准
		const map = {
			chapter: '/pages/chapter/chapter?id=',
			craft: '/pages/craft/craft?id=',
			inheritor: '/pages/inheritor/inheritor?id='
		};
		if (map[r.targetType]) uni.navigateTo({ url: map[r.targetType] + r.targetId });
	}

	/** 回到主线（FR-04）：直接进入关联章节（云展馆已改为藏品鉴赏，不再承载章节列表） */
	function backToMain() {
		if (!chapterRelation.value) return;
		const chapterId = chapterRelation.value.targetId;
		uni.navigateTo({
			url: '/pages/chapter/chapter?id=' + chapterId,
			// 跳转成功后再上报，避免微信页面栈满（10 层）跳转失败时产生虚假行为数据
			success: () => { report('back_main', { chapterId }); },
			// 往返多次会把页面栈压满导致静默失败：退回上一页兜底，至少让用户有响应
			fail: () => { uni.navigateBack({ fail: () => {} }); }
		});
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
	.main-img-wrap { width: 100%; height: $list-hero; background: #e8dfd2; }
	.main-img { width: 100%; height: 100%; }
	.main-img-fallback {
		width: 100%; height: 100%; display: flex; align-items: center; justify-content: center;
		background: $grad-red; color: #e8c99a; font-size: 80rpx;
	}
	.head { padding: $sp-5 $gutter $sp-1; position: relative; }
	.name { font-size: $fs-title; font-weight: 600; display: block; padding-right: 160rpx; color: $ink; }
	.meta-chips { display: flex; gap: $sp-2; margin-top: $sp-3; flex-wrap: wrap; }
	.chip {
		font-size: $fs-caption; background: rgba(118, 45, 37, .08); color: $red;
		border-radius: $r-pill; padding: 4rpx 18rpx;
	}
	.fav-btn {
		position: absolute; right: $gutter; top: $sp-5; border: 1rpx solid #ddd0be;
		border-radius: $r-pill; padding: $sp-1 $sp-5; font-size: $fs-meta; color: $muted;
	}
	.fav-btn.active { border-color: $red2; color: $red; background: rgba(156, 73, 57, .07); }
	.section { padding: $sp-6 $gutter 0; }
	.rich { display: block; }
	.relation-card {
		display: flex; align-items: center; gap: $sp-4; background: $card-bg;
		border: 1rpx solid $line-soft; border-radius: $r-card; padding: $sp-4; margin-top: $sp-3;
	}
	.rel-thumb { width: $thumb-w; height: $thumb-h; border-radius: $r-thumb; background: #eee0cb; flex-shrink: 0; }
	.rel-fallback { display: flex; align-items: center; justify-content: center; color: $gold-deep; font-size: $fs-title; }
	.rel-info { flex: 1; }
	.rel-kicker { font-size: $fs-caption; color: $gold-deep; display: block; }
	.rel-name { font-size: $fs-item; font-weight: 600; display: block; margin-top: 4rpx; color: $ink; }
	.rel-arrow { color: $gold-deep; font-size: 34rpx; }
	.back-main {
		margin: $sp-6 $gutter 0; text-align: center; border: 1rpx solid $red2; color: $red;
		border-radius: $r-pill; height: $btn-h; line-height: $btn-h; font-size: $fs-body;
	}
	.source { margin: $sp-6 $gutter 0; font-size: $fs-caption; color: #9b8c7c; line-height: 1.8; }
</style>
