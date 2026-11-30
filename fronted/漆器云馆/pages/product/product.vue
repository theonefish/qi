<template>
	<view class="page" v-if="product">
		<!-- 主图（可全屏预览） -->
		<view class="main-img-wrap">
			<image v-if="product.mainImageUrl" :src="full(product.mainImageUrl)" mode="aspectFill" class="main-img"
				@click="previewMain" />
			<view v-else class="main-img-fallback"><text>文</text></view>
		</view>

		<!-- 图片组（有则横滑，无则整块隐藏） -->
		<scroll-view scroll-x class="thumb-bar" v-if="gallery.length">
			<view class="thumb-inner">
				<image v-for="(img, i) in gallery" :key="i" :src="full(img)" mode="aspectFill" lazy-load
					class="thumb" @click="preview(i)" />
			</view>
		</scroll-view>

		<view class="head">
			<text class="name">{{ product.name }}</text>
			<view class="meta-chips">
				<text class="chip" v-if="product.categoryName">{{ product.categoryName }}</text>
				<text class="chip chip-price" v-if="product.displayPrice">{{ product.displayPrice }}</text>
			</view>
		</view>

		<!-- 简介与详细介绍：无内容整块隐藏（FR-13） -->
		<view class="section" v-if="product.brief">
			<section-title title="商品简介" />
			<text class="s-text">{{ product.brief }}</text>
		</view>
		<view class="section" v-if="product.description">
			<section-title title="详细介绍" />
			<rich-terms :text="product.description" :term-map="termMap" @term="openTerm" />
		</view>

		<!-- 与成都漆艺的联系（关联为选填，仅有有效目标时展示） -->
		<view class="section" v-if="relations.length">
			<section-title title="与成都漆艺的联系" />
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

		<!-- 购买引导（FR-13：有外链走复制链接，无外链展示联系方式，两者都无则说明购买方式待补充） -->
		<view class="buy-section">
			<template v-if="product.purchaseUrl && product.purchaseUrl.trim()">
				<view class="buy-btn" @click="copyPurchaseLink">
					<text>前往购买</text>
				</view>
				<text class="buy-hint">将复制购买链接，请在浏览器中打开完成购买</text>
			</template>
			<template v-else-if="product.contact">
				<view class="buy-btn" @click="copyContact">
					<text>联系商家</text>
				</view>
				<text class="buy-hint">{{ product.contact }}</text>
			</template>
			<text class="buy-none" v-else>购买方式待商家补充</text>
			<text class="buy-note">实际下单、支付与售后由外部商家提供，本馆不处理交易</text>
		</view>

		<view class="source" v-if="product.imageAuthNote">
			<text>图片来源与授权：{{ product.imageAuthNote }}</text>
		</view>

		<!-- 术语释义卡：点击正文中的术语词弹出 -->
		<term-sheet :term="termPopup" @close="termPopup = null" />
	</view>

	<!-- 加载失败 / 不存在兜底（口径对齐工艺详情页）：失败可重试 -->
	<empty-state v-else-if="loadError" text="商品加载失败，请检查网络后重试" action-text="重新加载" @action="retry" />
	<empty-state v-else-if="loaded" text="商品不存在或已下架" />
</template>

<script setup>
	import { ref, computed } from 'vue';
	import { onLoad } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { collectTermIdsFromHtml } from '../../utils/term.js';
	import { anonymousId, report } from '../../utils/visitor.js';

	const product = ref(null);
	const relations = ref([]);
	/** 详情加载状态：loadError 提供重试，loaded 且无数据说明商品不存在/已下架 */
	const loaded = ref(false);
	const loadError = ref(false);
	const termMap = ref({});
	const termPopup = ref(null);
	/** 最近一次请求的商品 id：失败重试时复用，避免重新解析页面参数 */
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

	/** 图片组：过滤空值，避免渲染裂图 */
	const gallery = computed(() => (product.value && product.value.images ? product.value.images.filter(Boolean) : []));

	function typeLabel(t) {
		return { chapter: '关联章节', craft: '相关工艺', inheritor: '相关人物', artifact: '相关藏品' }[t] || '关联内容';
	}

	function typeChar(t) {
		return { chapter: '章', craft: '工', inheritor: '匠', artifact: '藏' }[t] || '·';
	}

	async function load(id) {
		loadError.value = false;
		try {
			const detail = await api.product(id);
			product.value = detail.product;
			relations.value = detail.relations || [];
			// 浏览记录与行为统计口径补齐（A4）：商品同样进足迹
			if (detail.product) {
				api.recordHistory({ anonymousId: anonymousId(), targetType: 'product', targetId: id }).catch(() => {});
				report('view_product', { targetType: 'product', targetId: id });
				loadTerms([detail.product.description]);
			}
		} catch (e) {
			// 区分「加载失败」与「商品不存在」：失败给重试入口，不再误导成已下架
			product.value = null;
			loadError.value = true;
		} finally {
			loaded.value = true;
		}
	}

	/** 失败重试：按上次请求的 id 重新拉取 */
	function retry() {
		if (currentId) load(currentId);
	}

	function preview(index) {
		// current 需要传图片地址而不是下标，否则预览会回落到第一张
		const urls = gallery.value.map((u) => full(u));
		uni.previewImage({ urls, current: urls[index] });
	}

	/** 主图全屏预览：主图 + 图片组合并成一组，从主图开始 */
	function previewMain() {
		const url = product.value && product.value.mainImageUrl;
		if (!url) return;
		const urls = [full(url)].concat(gallery.value.map((u) => full(u)));
		uni.previewImage({ urls, current: urls[0] });
	}

	function openRelation(r) {
		const map = {
			chapter: '/pages/chapter/chapter?id=',
			craft: '/pages/craft/craft?id=',
			inheritor: '/pages/inheritor/inheritor?id=',
			artifact: '/pages/artifact/artifact?id='
		};
		if (map[r.targetType]) uni.navigateTo({ url: map[r.targetType] + r.targetId });
	}

	/**
	 * 复制购买链接。小程序内不能直接打开任意外部网址，
	 * 因此按 PRD 要求给出「复制链接 + 在浏览器打开」的可理解替代方案。
	 */
	function copyPurchaseLink() {
		// 后端未做 trim，纯空格也会被当成有链接，这里统一去掉首尾空白再复制
		const url = product.value && product.value.purchaseUrl && product.value.purchaseUrl.trim();
		if (!url) return;
		uni.setClipboardData({
			data: url,
			success: () => {
				uni.showModal({
					title: '链接已复制',
					content: '请在手机浏览器中打开该链接完成购买。',
					showCancel: false,
					confirmText: '知道了'
				});
			}
		});
	}

	/** 复制商家联系方式 */
	function copyContact() {
		const contact = product.value && product.value.contact;
		if (!contact) return;
		uni.setClipboardData({
			data: contact,
			success: () => {
				uni.showToast({ title: '联系方式已复制', icon: 'none' });
			}
		});
	}

	onLoad((options) => {
		const id = Number(options.id);
		if (Number.isFinite(id) && id > 0) {
			currentId = id;
			load(currentId);
		} else {
			loaded.value = true;
		}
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
	.thumb-bar { white-space: nowrap; padding: $sp-3 $gutter 0; }
	.thumb-inner { display: flex; gap: $sp-2; }
	.thumb { width: 150rpx; height: 150rpx; border-radius: $r-thumb; background: #e8dfd2; flex-shrink: 0; }
	.head { padding: $sp-5 $gutter $sp-1; }
	.name { font-size: $fs-title; font-weight: 600; display: block; color: $ink; }
	.meta-chips { display: flex; gap: $sp-2; margin-top: $sp-3; flex-wrap: wrap; }
	.chip {
		font-size: $fs-caption; background: rgba(118, 45, 37, .08); color: $red;
		border-radius: $r-pill; padding: 4rpx 18rpx;
	}
	.chip-price { background: rgba(181, 138, 74, .16); color: $gold-deep; font-size: $fs-meta; font-weight: 600; }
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
	.buy-section { margin: $sp-6 $gutter 0; text-align: center; }
	.buy-btn {
		background: $red; color: #fff5e9; border-radius: $r-pill;
		font-size: $fs-body; letter-spacing: 4rpx; height: $btn-h; line-height: $btn-h;
	}
	.buy-hint { display: block; font-size: $fs-meta; color: $muted; margin-top: $sp-3; }
	.buy-none { display: block; font-size: $fs-meta; color: $muted; padding: $sp-4 0; }
	.buy-note { display: block; font-size: $fs-caption; color: #a4978a; margin-top: $sp-3; }
	.source { margin: $sp-6 $gutter 0; font-size: $fs-caption; color: #9b8c7c; line-height: 1.8; }
</style>
