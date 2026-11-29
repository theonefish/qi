<template>
	<view class="page">
		<!-- 进度与收藏概览（FR-12）：点击进入参观进度页 -->
		<view class="head-card" hover-class="press" :hover-stay-time="80" @click="go('/pages/progress/progress')">
			<text class="head-title">参观进度</text>
			<view class="pc-bar"><view class="pc-fill" :style="{ width: progressPercent + '%' }"></view></view>
			<view class="head-row">
				<text class="head-num">{{ summaryError ? '数据加载失败，下拉或稍后再试' : (totalMain === 0 ? '内容准备中' : completedMain + ' / ' + totalMain + ' 章') }}</text>
				<text class="head-fav">收藏 {{ favoriteCount }} 件 ›</text>
			</view>
		</view>

		<view class="menu">
			<view class="menu-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/favorites/favorites')">
				<text class="mi-name">我的收藏</text><text class="mi-arrow">›</text>
			</view>
			<view class="menu-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/progress/progress')">
				<text class="mi-name">参观进度</text><text class="mi-arrow">›</text>
			</view>
			<view class="menu-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/history/history')">
				<text class="mi-name">浏览记录</text><text class="mi-arrow">›</text>
			</view>
			<!-- 意见反馈（FR-12 补充：访客提交，管理员后台回复） -->
			<view class="menu-item" hover-class="press" :hover-stay-time="80" @click="go('/pages/feedback/feedback')">
				<view class="mi-left"><text class="mi-name">意见反馈</text><text class="mi-tag">新功能</text></view>
				<text class="mi-arrow">›</text>
			</view>
		</view>

		<!-- 关于展馆（FR-12：展馆介绍、资料来源和版权信息） -->
		<view class="about">
			<text class="about-title">关于展馆</text>
			<text class="about-text">“蜀漆云馆”是以叙事性信息架构为核心的成都漆艺数字展馆。展品、工艺与人物资料均登记来源并经审核后发布；参观顺序按章节主线组织，序章不计入进度。</text>

			<text class="about-title" style="margin-top: 26rpx;">资料来源与版权</text>
			<text class="about-text">本馆展示的藏品档案、工艺说明、历史事件与人物口述，均在后台登记资料来源与审核记录后发布；图片等媒体素材的使用依据与授权信息随内容一并管理，未经核实或授权的资料不对外展示。如对内容或素材使用有疑问，可通过「意见反馈」渠道与我们联系。</text>

			<text class="about-title" style="margin-top: 26rpx;">数据与隐私说明</text>
			<text class="about-text">为支持断点续读、收藏、浏览记录与参观行为统计，系统在本设备生成了一个匿名标识并在服务端保存您的阅读位置、浏览记录与收藏（不涉及手机号等个人信息）。如需清除本机数据，可使用下方「清除本机数据」；清除后本机的进度、收藏与浏览记录将无法找回（服务端仍保留，但匿名标识更换后不再关联）。</text>
			<text class="clear-data" hover-class="press" :hover-stay-time="80" @click="clearLocalData">清除本机数据</text>
		</view>

		<text class="version">蜀漆云馆 v1.0.0</text>
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';

	const completedMain = ref(0);
	const totalMain = ref(0);
	const progressPercent = ref(0);
	const favoriteCount = ref(0);
	/** 概要接口失败标记：不再静默归零显示成「内容准备中」 */
	const summaryError = ref(false);

	async function load() {
		try {
			const s = await api.summary(anonymousId());
			completedMain.value = s.completedMain;
			totalMain.value = s.totalMain;
			progressPercent.value = s.progressPercent;
			favoriteCount.value = s.favoriteCount;
			summaryError.value = false;
		} catch (e) {
			summaryError.value = true;
		}
	}

	/** 清除本机匿名标识与缓存（隐私出口）：下次启动生成新标识，数据从零开始 */
	function clearLocalData() {
		uni.showModal({
			title: '清除本机数据',
			content: '将清除本机的匿名标识与缓存，当前设备的进度、收藏与浏览记录将不再关联显示。确认清除？',
			confirmColor: '#762d25',
			success: (res) => {
				if (!res.confirm) return;
				try {
					uni.clearStorageSync();
					anonymousId(); // 立即生成新的匿名标识
					uni.showToast({ title: '已清除本机数据', icon: 'none' });
					load();
				} catch (e) {
					uni.showToast({ title: '清除失败，请重试', icon: 'none' });
				}
			}
		});
	}

	function go(url) {
		uni.navigateTo({ url });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-7; }
	.head-card {
		background: $grad-ink; color: $cream; border-radius: $r-hero;
		padding: $sp-6; margin-bottom: $sp-5;
	}
	.head-title { font-size: $fs-item; color: $cream-2; }
	.pc-bar { height: 10rpx; background: rgba(255, 245, 232, .18); border-radius: $r-pill; margin: $sp-4 0; overflow: hidden; }
	.pc-fill { height: 100%; background: #d0a36b; }
	.head-row { display: flex; justify-content: space-between; }
	.head-num { font-size: $fs-section; font-weight: 600; }
	.head-fav { font-size: $fs-meta; color: $cream-2; }
	.menu {
		background: $card-bg; border: $card-border; border-radius: $r-card; overflow: hidden;
	}
	.menu-item {
		display: flex; justify-content: space-between; align-items: center;
		padding: $sp-5; border-bottom: 1rpx solid $line;
	}
	.menu-item:last-child { border-bottom: none; }
	.mi-left { display: flex; align-items: center; gap: $sp-2; }
	.mi-name { font-size: $fs-item; color: $ink; }
	.mi-tag {
		font-size: $fs-kicker; color: $gold-deep; background: rgba(181, 138, 74, .14);
		border-radius: $r-pill; padding: 2rpx 14rpx;
	}
	.mi-arrow { color: $gold-deep; font-size: 32rpx; }
	.about { margin-top: $sp-5; padding: $sp-5; background: $paper3; border-radius: $r-card; }
	.about-title { display: block; font-size: $fs-item; font-weight: 600; margin-bottom: $sp-1; color: $ink; }
	.about-text { font-size: $fs-meta; color: $text-2; line-height: 1.9; }
	.clear-data {
		display: inline-block; margin-top: $sp-4; font-size: $fs-meta; color: $red;
		border: 1rpx solid rgba(156, 73, 57, .4); border-radius: $r-pill; padding: $sp-1 $sp-5;
	}
	.version { display: block; text-align: center; margin-top: $sp-6; font-size: $fs-caption; color: #b3a795; }
</style>
