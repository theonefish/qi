<template>
	<view class="page">
		<!-- 品牌主视觉（内置 hero 图 + 深色遮罩，保证标题可读） -->
		<view class="hero">
			<image class="hero-bg" src="/static/hero/home.jpg" mode="aspectFill" />
			<view class="hero-mask"></view>
			<view class="hero-content">
				<text class="hero-eyebrow">SHU QI YUN GUAN · DIGITAL EXHIBITION</text>
				<text class="hero-title">蜀 漆 云 馆</text>
				<text class="hero-sub">从历史、工艺、器物与传承人四个角度，认识成都漆艺</text>
			</view>
		</view>

		<!-- 参观卡：首页唯一主行动（合并原「开始/继续参观」与「进度卡」，FR-01 / FR-05） -->
		<view class="visit-card" hover-class="press" :hover-stay-time="80" @click="startVisit">
			<view class="vc-head">
				<text class="vc-title">{{ lastRead ? '继续参观' : '开始参观' }}</text>
				<text class="vc-num" v-if="totalMain > 0">{{ completedMain }} / {{ totalMain }} 章 ›</text>
				<text class="vc-num" v-else>›</text>
			</view>
			<text class="vc-hint" v-if="lastRead">
				上次读到「{{ lastRead.chapterTitle }}」{{ lastRead.nodeTitle ? ' · ' + lastRead.nodeTitle : '' }}
			</text>
			<text class="vc-hint" v-else>按推荐顺序完成全部章节的参观</text>
			<view class="vc-bar" v-if="totalMain > 0">
				<view class="vc-fill" :style="{ width: progressPercent + '%' }"></view>
			</view>
		</view>

		<!-- 内容主干：2×2 大宫格（工艺/传承人为非底部导航页面，首页是主要到达路径） -->
		<view class="entry-primary">
			<view class="ep-item" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/exhibition/exhibition', true)">
				<image class="ep-icon" src="/static/icons/entry-guan.png" mode="aspectFit" />
				<text class="ep-name">云展馆</text>
				<text class="ep-sub">按章节顺序参观</text>
			</view>
			<view class="ep-item" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/artifacts/artifacts', true)">
				<image class="ep-icon" src="/static/icons/entry-cang.png" mode="aspectFit" />
				<text class="ep-name">藏品</text>
				<text class="ep-sub">按类别浏览器物</text>
			</view>
			<view class="ep-item" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/crafts/crafts')">
				<image class="ep-icon" src="/static/icons/entry-gong.png" mode="aspectFit" />
				<text class="ep-name">漆艺工艺</text>
				<text class="ep-sub">材料、工序与技法</text>
			</view>
			<view class="ep-item" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/inheritors/inheritors')">
				<image class="ep-icon" src="/static/icons/entry-jiang.png" mode="aspectFit" />
				<text class="ep-name">传承人</text>
				<text class="ep-sub">技艺背后的人</text>
			</view>
		</view>

		<!-- 次级内容：两张半宽横卡 -->
		<view class="entry-secondary">
			<view class="es-card" hover-class="press" :hover-stay-time="80" @click="go('/pages/motifs/motifs')">
				<image class="es-icon" src="/static/icons/entry-shi.png" mode="aspectFit" />
				<view class="es-body">
					<text class="es-name">纹饰主题</text>
					<text class="es-sub">纹样与文化寓意</text>
				</view>
			</view>
			<view class="es-card" hover-class="press" :hover-stay-time="80" @click="go('/pages/products/products')">
				<image class="es-icon" src="/static/icons/entry-sheng.png" mode="aspectFit" />
				<view class="es-body">
					<text class="es-name">文创商品</text>
					<text class="es-sub">把漆艺带回家</text>
				</view>
			</view>
		</view>

		<!-- 工具入口：三枚文字胶囊 -->
		<view class="entry-minor">
			<view class="em-pill" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/favorites/favorites')"><text>我的收藏</text></view>
			<view class="em-pill" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/progress/progress')"><text>参观进度</text></view>
			<view class="em-pill" hover-class="press" :hover-stay-time="80"
				@click="go('/pages/feedback/feedback')"><text>意见反馈</text></view>
		</view>

		<!-- 关于展馆（FR-12） -->
		<view class="about">
			<text class="about-title">关于展馆</text>
			<text class="about-text">蜀漆云馆是以叙事性信息架构为核心的成都漆艺数字展馆。所有展品、工艺与人物资料均登记来源并经审核，参观顺序以章节主线组织，序章不计入参观进度。</text>
		</view>
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';

	const lastRead = ref(null);
	const completedMain = ref(0);
	const totalMain = ref(0);
	const progressPercent = ref(0);

	async function load() {
		try {
			const s = await api.summary(anonymousId());
			lastRead.value = s.lastRead;
			completedMain.value = s.completedMain;
			totalMain.value = s.totalMain;
			progressPercent.value = s.progressPercent;
		} catch (e) { /* 首页数据加载失败不阻塞展示 */ }
	}

	function startVisit() {
		if (lastRead.value) {
			const url = '/pages/chapter/chapter?id=' + lastRead.value.chapterId +
				(lastRead.value.nodeId ? '&nodeId=' + lastRead.value.nodeId : '');
			uni.navigateTo({ url });
		} else {
			uni.switchTab({ url: '/pages/exhibition/exhibition' });
		}
	}

	function go(url, isTab) {
		isTab ? uni.switchTab({ url }) : uni.navigateTo({ url });
	}

	onShow(() => {
		load();
	});
</script>

<style lang="scss" scoped>
	.page { padding-bottom: $sp-8; }

	/* ---------- 主视觉 ---------- */
	/* hero 渐变属方案豁免项：保留原有三档红棕，不并入 $grad-red */
	.hero {
		margin: $sp-4 $gutter 0;
		border-radius: $r-hero; overflow: hidden; position: relative;
		min-height: 320rpx; padding: 80rpx 50rpx; color: #fff8ea;
		background: radial-gradient(ellipse at 75% 28%, #a75c42 0%, #7e352d 39%, #351b1b 100%);
	}
	.hero-bg {
		position: absolute; left: 0; top: 0; width: 100%; height: 100%;
		display: block; z-index: 0;
	}
	.hero-mask {
		position: absolute; left: 0; top: 0; right: 0; bottom: 0; z-index: 1;
		background: linear-gradient(90deg, rgba(24, 14, 12, .90) 0%, rgba(24, 14, 12, .74) 42%, rgba(24, 14, 12, .38) 72%, rgba(24, 14, 12, .12) 100%);
	}
	.hero-content { position: relative; z-index: 2; max-width: 72%; }
	.hero-eyebrow { font-size: $fs-kicker; letter-spacing: 5rpx; color: #e8c99a; display: block; }
	.hero-title {
		display: block; font-size: $fs-hero; letter-spacing: 14rpx; margin: 14rpx 0 10rpx;
		font-weight: 500; text-shadow: 0 2rpx 12rpx rgba(0, 0, 0, .35);
	}
	.hero-sub { display: block; font-size: $fs-meta; color: #f1e0ce; text-shadow: 0 2rpx 10rpx rgba(0, 0, 0, .3); }

	/* ---------- 参观卡（唯一主行动） ---------- */
	.visit-card {
		margin: $sp-5 $gutter 0;
		background: $paper2; border: 1rpx solid $line; border-radius: $r-card;
		padding: $sp-5;
	}
	.vc-head { display: flex; justify-content: space-between; align-items: baseline; gap: $sp-2; }
	.vc-title { font-size: $fs-section; font-weight: 600; color: $ink; }
	.vc-num { font-size: $fs-meta; color: $red; font-weight: 600; flex-shrink: 0; }
	.vc-hint {
		display: block; margin-top: $sp-1; font-size: $fs-meta; color: $muted; line-height: 1.6;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.vc-bar { height: 10rpx; background: #e5d9c8; border-radius: $r-pill; margin-top: $sp-3; overflow: hidden; }
	.vc-fill { height: 100%; background: $red2; }

	/* ---------- 内容主干：2×2 大宫格 ---------- */
	.entry-primary {
		margin: $sp-5 $gutter 0;
		display: flex; flex-wrap: wrap; justify-content: space-between;
	}
	.ep-item {
		width: 333rpx; height: 200rpx; margin-bottom: $sp-3; padding: $sp-4;
		box-sizing: border-box;
		background: $paper2; border: 1rpx solid $line; border-radius: $r-card;
		display: flex; flex-direction: column; justify-content: center;
	}
	.ep-icon {
		width: 72rpx; height: 72rpx; border-radius: $r-input;
		background: $paper; margin-bottom: $sp-2;
	}
	.ep-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.ep-sub { display: block; font-size: $fs-caption; color: $muted; margin-top: 4rpx; }

	/* ---------- 次级内容：半宽横卡 ---------- */
	.entry-secondary {
		margin: $sp-2 $gutter 0;
		display: flex; justify-content: space-between;
	}
	.es-card {
		width: 333rpx; height: 140rpx; box-sizing: border-box;
		padding: $sp-4; gap: $sp-3;
		background: $paper2; border: 1rpx solid $line; border-radius: $r-card;
		display: flex; align-items: center;
	}
	.es-icon { width: 64rpx; height: 64rpx; border-radius: $r-thumb; background: $paper; flex-shrink: 0; }
	.es-body { flex: 1; min-width: 0; }
	.es-name { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.es-sub { display: block; font-size: $fs-caption; color: $muted; margin-top: 4rpx; }

	/* ---------- 工具入口：文字胶囊 ---------- */
	.entry-minor {
		margin: $sp-4 $gutter 0;
		display: flex; gap: $sp-2;
	}
	.em-pill {
		flex: 1; text-align: center; padding: $sp-3 0;
		background: $paper2; border: 1rpx solid $line; border-radius: $r-pill;
		font-size: $fs-meta; color: $muted;
	}

	/* ---------- 关于展馆 ---------- */
	.about { margin: $sp-6 $gutter 0; padding: $sp-5; background: $paper3; border-radius: $r-card; }
	.about-title { display: block; font-size: $fs-item; font-weight: 600; color: $ink; margin-bottom: $sp-1; }
	.about-text { font-size: $fs-caption; color: $text-2; line-height: 1.9; }
</style>
