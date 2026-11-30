<template>
	<view class="page">
		<!-- 顶部海报轮播：品牌主视觉 + 章节封面，下方圆点指示（参考首页版式） -->
		<swiper class="hero-swiper" :circular="slides.length > 1" :autoplay="slides.length > 1"
			:interval="5000" :duration="400" @change="onSlideChange">
			<swiper-item v-for="s in slides" :key="s.id">
				<view class="slide" @click="openSlide(s)">
					<image class="slide-img" :src="s.cover" mode="aspectFill" />
					<view class="slide-mask"></view>
					<view class="slide-copy">
						<text class="slide-eyebrow">{{ s.eyebrow }}</text>
						<text class="slide-title">{{ s.title }}</text>
						<text class="slide-sub" v-if="s.sub">{{ s.sub }}</text>
					</view>
				</view>
			</swiper-item>
		</swiper>
		<view class="dots" v-if="slides.length > 1">
			<view class="dot" v-for="(s, i) in slides" :key="s.id" :class="{ on: i === slideIndex }"></view>
		</view>

		<!-- 双列快捷入口：云展馆 / 文创（对应参考图的两列免预约） -->
		<view class="quick-row">
			<view class="quick" hover-class="press" :hover-stay-time="80" @click="go('/pages/exhibition/exhibition', true)">
				<view class="q-line">
					<view class="q-dot"></view>
					<text class="q-title">云展馆</text>
				</view>
				<text class="q-sub">鉴赏精选藏品</text>
			</view>
			<view class="quick" hover-class="press" :hover-stay-time="80" @click="go('/pages/artifacts/artifacts', true)">
				<view class="q-line">
					<view class="q-dot"></view>
					<text class="q-title">文创</text>
				</view>
				<text class="q-sub">文创好物与手作</text>
			</view>
		</view>

		<!-- 一大两小宫格：左侧主行动（继续/开始参观），右侧工艺与传承人 -->
		<view class="mosaic">
			<view class="ms-main" hover-class="press" :hover-stay-time="80" @click="startVisit">
				<text class="mm-kicker">DIGITAL EXHIBITION</text>
				<text class="mm-title">{{ lastRead ? '继续参观' : '开始参观' }}</text>
				<text class="mm-sub" v-if="lastRead">
					上次读到「{{ lastRead.chapterTitle }}」{{ lastRead.nodeTitle ? ' · ' + lastRead.nodeTitle : '' }}
				</text>
				<text class="mm-sub" v-else>按推荐顺序完成全部章节的参观</text>
				<view class="mm-bar" v-if="totalMain > 0">
					<view class="mm-fill" :style="{ width: progressPercent + '%' }"></view>
				</view>
				<text class="mm-num" v-if="totalMain > 0">{{ completedMain }} / {{ totalMain }} 章</text>
			</view>

			<view class="ms-side">
				<view class="ms-card" hover-class="press" :hover-stay-time="80" @click="go('/pages/crafts/crafts')">
					<image class="ms-icon" src="/static/icons/entry-gong.png" mode="aspectFit" />
					<view class="ms-body">
						<text class="ms-name">漆艺工艺</text>
						<text class="ms-sub">材料、工序与技法</text>
					</view>
				</view>
				<view class="ms-card" hover-class="press" :hover-stay-time="80" @click="go('/pages/inheritors/inheritors')">
					<image class="ms-icon" src="/static/icons/entry-jiang.png" mode="aspectFit" />
					<view class="ms-body">
						<text class="ms-name">传承人</text>
						<text class="ms-sub">技艺背后的人</text>
					</view>
				</view>
			</view>
		</view>

		<!-- 底部四个图标入口：纹饰 / 进度 / 收藏 / 反馈 -->
		<view class="icon-row">
			<view class="ir-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/motifs/motifs')">
				<view class="ir-icon"><image src="/static/icons/entry-cheng.png" mode="aspectFit" class="ir-img" /></view>
				<text class="ir-label">纹饰主题</text>
			</view>
			<view class="ir-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/progress/progress')">
				<view class="ir-icon"><image src="/static/icons/entry-guan.png" mode="aspectFit" class="ir-img" /></view>
				<text class="ir-label">参观进度</text>
			</view>
			<view class="ir-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/favorites/favorites')">
				<view class="ir-icon"><image src="/static/icons/entry-shou.png" mode="aspectFit" class="ir-img" /></view>
				<text class="ir-label">我的收藏</text>
			</view>
			<view class="ir-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/feedback/feedback')">
				<view class="ir-icon"><image src="/static/icons/entry-sheng.png" mode="aspectFit" class="ir-img" /></view>
				<text class="ir-label">意见反馈</text>
			</view>
		</view>

		<!-- 关于展馆（FR-12） -->
		<view class="about">
			<text class="about-title">关于展馆</text>
			<text class="about-text">蜀漆云馆是以叙事性信息架构为核心的成都漆艺数字展馆。所有展品、工艺与人物资料均登记来源并经审核，参观顺序以章节主线组织，序章不计入参观进度。</text>
		</view>
	</view>
</template>

<script setup>
	import { ref, computed } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { goPage } from '../../utils/nav.js';
	import { chapterOrderAt } from '../../utils/chapter.js';

	const lastRead = ref(null);
	const completedMain = ref(0);
	const totalMain = ref(0);
	const progressPercent = ref(0);
	const chapters = ref([]);
	const slideIndex = ref(0);
	// 页面配置（ADM-12/13/14）：后台「页面配置」发布后覆盖品牌语与轮播；未发布时走下方静态默认
	const pageConf = ref(null);

	/**
	 * 轮播内容：配置优先（后台发布的 slides，跳过无封面的项），否则回落静态规则——
	 * 首发品牌主视觉，其后最多 3 个有封面的章节。
	 */
	const slides = computed(() => {
		const conf = pageConf.value;
		if (conf) {
			// 品牌位：配置覆盖标题文案，封面仍用内置主视觉
			const b = conf.brand || {};
			const brandSlide = {
				id: 'brand',
				brand: true,
				cover: '/static/hero/home.jpg',
				eyebrow: b.eyebrow || 'SHU QI YUN GUAN · DIGITAL EXHIBITION',
				title: b.title || '蜀 漆 云 馆',
				sub: b.sub || '从历史、工艺、器物与传承人四个角度，认识成都漆艺'
			};
			const configured = (conf.slides || [])
				.filter((s) => s && s.cover)
				.map((s, i) => ({
					id: 'config-' + i,
					chapterId: s.chapterId || null,
					cover: full(s.cover),
					eyebrow: s.eyebrow || '',
					title: s.title || '',
					sub: s.sub || ''
				}));
			if (configured.length) {
				return [brandSlide].concat(configured);
			}
		}
		// ---------- 静态默认兜底（无配置时） ----------
		const list = [{
			id: 'brand',
			brand: true,
			cover: '/static/hero/home.jpg',
			eyebrow: 'SHU QI YUN GUAN · DIGITAL EXHIBITION',
			title: '蜀 漆 云 馆',
			sub: '从历史、工艺、器物与传承人四个角度，认识成都漆艺'
		}];
		chapters.value.filter((c) => c.coverUrl).slice(0, 3).forEach((c) => {
			// 章号用统一口径（chapter.js）：sortOrder 含序章编号时直接用会与进度页对不上
			const idx = chapters.value.indexOf(c);
			const order = chapterOrderAt(chapters.value, idx);
			list.push({
				id: 'chapter-' + c.id,
				chapterId: c.id,
				cover: full(c.coverUrl),
				eyebrow: (c.chapterType === 0 ? '序章' : '第 ' + order + ' 章') + ' · CHAPTER',
				title: c.title,
				sub: c.subtitle || c.summary || ''
			});
		});
		return list;
	});

	async function load() {
		// 三个请求互不依赖：并行发起，弱网下只等最长的一个超时，而不是串行累加三个
		// 各自 catch 兜底，任一失败都不影响其它区块；summary/chapters 传 silent，
		// 页面本身有默认展示（0 进度 / 品牌主视觉），失败不必弹 toast 打扰用户
		const [summaryData, confData, chapterList] = await Promise.all([
			api.summary(anonymousId(), { silent: true }).catch(() => null),
			api.pageConfig('index').catch(() => undefined),
			api.chapters({ silent: true }).catch(() => null)
		]);
		// 进度数据：失败时保持当前值（首次即默认 0），不阻塞展示
		if (summaryData) {
			lastRead.value = summaryData.lastRead;
			completedMain.value = summaryData.completedMain;
			totalMain.value = summaryData.totalMain;
			progressPercent.value = summaryData.progressPercent;
		}
		// 页面配置：后台已发布则覆盖品牌语与轮播；未发布/失败静默走静态默认
		// undefined 代表请求失败（保留原有配置），null 代表后台从未发布（回落静态默认）
		if (confData !== undefined) pageConf.value = confData;
		// 轮播用章节封面：失败时只保留品牌主视觉，不影响首页其他入口
		chapters.value = chapterList || [];
	}

	function onSlideChange(e) {
		slideIndex.value = e.detail.current;
	}

	/** 轮播点击：品牌位与未绑定章节的配置位去云展馆，章节位直接进入对应章节 */
	function openSlide(s) {
		if (s.brand || !s.chapterId) {
			uni.switchTab({ url: '/pages/exhibition/exhibition' });
		} else {
			goPage('/pages/chapter/chapter?id=' + s.chapterId);
		}
	}

	function goChapter(id, nodeId) {
		goPage('/pages/chapter/chapter?id=' + id + (nodeId ? '&nodeId=' + nodeId : ''));
	}

	/** 主行动：有续读记录回到上次位置（校验章节仍已发布），否则直接进入第一章（云展馆已改为藏品鉴赏） */
	async function startVisit() {
		try {
			// 章节列表只请求一次：续读校验与「进入第一章」复用同一份结果，避免同一接口连发两次
			const list = (await api.chapters()) || [];
			if (lastRead.value) {
				if (list.some((c) => c.id === lastRead.value.chapterId)) {
					goChapter(lastRead.value.chapterId, lastRead.value.nodeId);
					return;
				}
				// 续读章节已下架或失效：清掉记录，落到「进入第一章」
				lastRead.value = null;
			}
			const first = list[0];
			if (first) {
				goChapter(first.id, null);
			} else {
				uni.showToast({ title: '暂无已发布章节', icon: 'none' });
			}
		} catch (e) {
			// 章节列表拉取失败（弱网）：有续读记录则不校验直接跳，由章节页失败态兜底；
			// 无续读记录时 request 已弹过错误提示，此处不再重复打扰
			if (lastRead.value) {
				goChapter(lastRead.value.chapterId, lastRead.value.nodeId);
			}
		}
	}

	function go(url, isTab) {
		isTab ? uni.switchTab({ url }) : goPage(url);
	}

	onShow(() => {
		load();
	});
</script>

<style lang="scss" scoped>
	.page { padding-bottom: $sp-8; background: $paper; }

	/* ---------- 顶部海报轮播 ---------- */
	.hero-swiper {
		height: 520rpx; margin: $sp-4 $gutter 0;
		border-radius: $r-hero; overflow: hidden;
		/* hero 渐变属方案豁免项：保留原有三档红棕，不并入 $grad-red */
		background: radial-gradient(ellipse at 75% 28%, #a75c42 0%, #7e352d 39%, #351b1b 100%);
	}
	.slide { position: relative; width: 100%; height: 100%; }
	.slide-img { position: absolute; left: 0; top: 0; width: 100%; height: 100%; display: block; }
	.slide-mask {
		position: absolute; left: 0; top: 0; right: 0; bottom: 0;
		background: linear-gradient(90deg, rgba(24, 14, 12, .90) 0%, rgba(24, 14, 12, .72) 42%, rgba(24, 14, 12, .34) 72%, rgba(24, 14, 12, .10) 100%);
	}
	.slide-copy { position: absolute; left: 44rpx; right: 44rpx; bottom: 44rpx; max-width: 82%; }
	.slide-eyebrow { display: block; font-size: $fs-kicker; letter-spacing: 5rpx; color: #e8c99a; }
	.slide-title {
		display: block; font-size: $fs-hero; letter-spacing: 12rpx; margin: 14rpx 0 10rpx;
		font-weight: 500; color: #fff8ea; text-shadow: 0 2rpx 12rpx rgba(0, 0, 0, .35);
	}
	.slide-sub { display: block; font-size: $fs-meta; color: #f1e0ce; line-height: 1.6; text-shadow: 0 2rpx 10rpx rgba(0, 0, 0, .3); }

	/* 圆点指示器：当前项拉长（参考图版式） */
	.dots { display: flex; justify-content: center; align-items: center; gap: 10rpx; margin-top: $sp-3; }
	.dot { width: 10rpx; height: 10rpx; border-radius: 50%; background: rgba(118, 45, 37, .22); transition: all .2s; }
	.dot.on { width: 26rpx; border-radius: 6rpx; background: $red; }

	/* ---------- 双列快捷入口 ---------- */
	.quick-row { display: flex; margin: $sp-4 $gutter 0; }
	.quick { flex: 1; padding: 0 $sp-3; text-align: center; }
	.q-line { display: flex; align-items: center; justify-content: center; gap: 10rpx; }
	.q-dot { width: 10rpx; height: 10rpx; border-radius: 50%; background: $red2; }
	.q-title { font-size: $fs-section; font-weight: 600; color: $ink; letter-spacing: 1rpx; }
	.q-sub { display: block; font-size: $fs-caption; color: $muted; margin-top: 8rpx; }

	/* ---------- 一大两小宫格 ---------- */
	.mosaic { display: flex; gap: $sp-3; margin: $sp-4 $gutter 0; }
	.ms-main {
		flex: 1; min-width: 0; height: 360rpx; box-sizing: border-box;
		border-radius: $r-card; padding: $sp-5;
		display: flex; flex-direction: column; justify-content: flex-end;
		background: $grad-ink; color: $cream;
	}
	.mm-kicker { font-size: 16rpx; letter-spacing: 3rpx; color: #e8c99a; display: block; }
	.mm-title { font-size: 44rpx; font-weight: 600; letter-spacing: 4rpx; margin-top: 10rpx; }
	.mm-sub {
		display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2;
		overflow: hidden; font-size: $fs-caption; color: $cream-2; line-height: 1.6; margin-top: 10rpx;
	}
	.mm-bar { height: 8rpx; background: rgba(255, 245, 232, .22); border-radius: $r-pill; margin-top: $sp-4; overflow: hidden; }
	.mm-fill { height: 100%; background: #e8c99a; }
	.mm-num { display: block; font-size: $fs-caption; color: $cream-2; margin-top: 10rpx; }

	.ms-side { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: $sp-3; }
	.ms-card {
		flex: 1; box-sizing: border-box; padding: $sp-4;
		background: $paper2; border: 1rpx solid $line; border-radius: $r-card;
		display: flex; align-items: center; gap: $sp-3;
	}
	.ms-icon { width: 64rpx; height: 64rpx; border-radius: $r-thumb; background: $paper; flex-shrink: 0; }
	.ms-body { flex: 1; min-width: 0; }
	.ms-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.ms-sub { display: block; font-size: $fs-caption; color: $muted; margin-top: 4rpx; }

	/* ---------- 底部四图标入口 ---------- */
	.icon-row { display: flex; margin: $sp-6 $gutter 0; }
	.ir-item { flex: 1; display: flex; flex-direction: column; align-items: center; gap: $sp-2; }
	.ir-icon {
		width: 104rpx; height: 104rpx; border-radius: 30rpx;
		background: $paper2; border: 1rpx solid $line;
		display: flex; align-items: center; justify-content: center;
	}
	.ir-img { width: 56rpx; height: 56rpx; }
	.ir-label { font-size: $fs-caption; color: $text-2; }

	/* ---------- 关于展馆 ---------- */
	.about { margin: $sp-6 $gutter 0; padding: $sp-5; background: $paper3; border-radius: $r-card; }
	.about-title { display: block; font-size: $fs-item; font-weight: 600; color: $ink; margin-bottom: $sp-1; }
	.about-text { font-size: $fs-caption; color: $text-2; line-height: 1.9; }
</style>
