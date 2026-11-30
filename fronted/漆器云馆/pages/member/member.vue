<template>
	<view class="page">
		<!-- 头区：居中徽记 + 昵称 -->
		<view class="hero">
			<!-- 居中圆形徽记 + 访客名（本馆无登录，匿名标识口径） -->
			<view class="avatar"><text class="avatar-char">漆</text></view>
			<text class="user-name">匿名访客</text>

			<!-- 参观概览：进度条 + 关键数字（保留 FR-12 概览口径） -->
			<view class="stats">
				<view class="stats-bar">
					<view class="stats-fill" :style="{ width: progressPercent + '%' }"></view>
				</view>
				<text class="stats-text">{{ statsText }}</text>
				<!-- 概要接口失败时提供重试入口，复用下方链接胶囊样式 -->
				<text v-if="summaryError" class="stats-retry" hover-class="press" :hover-stay-time="80" @click="load">重新加载</text>
			</view>
		</view>

		<!-- 功能菜单卡（白卡 + 朱漆徽记 + 右箭头） -->
		<view class="menu-card">
			<view class="menu-item" v-for="m in menus" :key="m.label"
				hover-class="press" :hover-stay-time="80" @click="go(m.url)">
				<view class="mi-icon"><text>{{ m.char }}</text></view>
				<text class="mi-name">{{ m.label }}</text>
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
	import { ref, computed } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { anonymousId, resetLocalState } from '../../utils/visitor.js';

	const completedMain = ref(0);
	const totalMain = ref(0);
	const progressPercent = ref(0);
	const favoriteCount = ref(0);
	/** 概要接口失败标记：不再静默归零显示成「内容准备中」 */
	const summaryError = ref(false);

	/** 功能菜单（徽记 + 名称 + 箭头） */
	const menus = [
		{ char: '藏', label: '我的收藏', url: '/pages/favorites/favorites' },
		{ char: '进', label: '参观进度', url: '/pages/progress/progress' },
		{ char: '迹', label: '浏览记录', url: '/pages/history/history' },
		{ char: '馈', label: '意见反馈', url: '/pages/feedback/feedback' }
	];

	const statsText = computed(() => {
		if (summaryError.value) return '数据加载失败，稍后再试';
		if (totalMain.value === 0) return '内容准备中';
		return `已完成 ${completedMain.value} / ${totalMain.value} 章 · 收藏 ${favoriteCount.value} 件`;
	});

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
					resetLocalState(); // 一并清空内存队列与旧 visitId，避免旧会话事件继续上报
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
	/* 浅色米纸风我的页：白色符号墙 + 朱漆印章字 */
	.page { min-height: 100vh; background: $paper; padding-bottom: $sp-7; }

	/* ---------- 头区：徽记 + 昵称 ---------- */
	.hero {
		position: relative; padding: 80rpx $gutter 0;
		display: flex; flex-direction: column; align-items: center;
	}
	.avatar {
		width: 150rpx; height: 150rpx; border-radius: 50%;
		background: #fffdf8; border: 3rpx solid #9c4939;
		box-shadow: 0 8rpx 24rpx rgba(156, 73, 57, .18);
		display: flex; align-items: center; justify-content: center;
	}
	.avatar-char { color: #9c4939; font-size: 64rpx; font-weight: 600; }
	.user-name {
		position: relative; z-index: 1; margin-top: $sp-4;
		font-size: $fs-section; color: $ink; letter-spacing: 4rpx; font-weight: 600;
	}

	/* ---------- 参观概览 ---------- */
	.stats { position: relative; z-index: 1; width: 460rpx; margin-top: $sp-4; text-align: center; }
	.stats-bar {
		height: 8rpx; background: rgba(156, 73, 57, .12);
		border-radius: $r-pill; overflow: hidden;
	}
	.stats-fill { height: 100%; background: #9c4939; border-radius: $r-pill; }
	.stats-text {
		display: block; text-align: center; margin-top: $sp-2;
		font-size: $fs-caption; color: $muted;
	}

	/* ---------- 功能菜单卡 ---------- */
	.menu-card {
		margin: $sp-6 $gutter 0; background: #fffdf8;
		border: 1rpx solid #eee0cb; border-radius: $r-hero;
		overflow: hidden; box-shadow: 0 8rpx 24rpx rgba(50, 35, 25, .06);
	}
	.menu-item {
		display: flex; align-items: center; gap: $sp-4;
		padding: $sp-5 $sp-5; border-bottom: 1rpx solid $line;
	}
	.menu-item:last-child { border-bottom: none; }
	.mi-icon {
		width: 64rpx; height: 64rpx; border-radius: 16rpx; flex-shrink: 0;
		background: rgba(156, 73, 57, .08); border: 1rpx solid rgba(156, 73, 57, .22);
		display: flex; align-items: center; justify-content: center;
	}
	.mi-icon text { color: #9c4939; font-size: $fs-item; font-weight: 600; }
	.mi-name { flex: 1; font-size: $fs-item; color: $ink; }
	.mi-arrow { color: #b58a4a; font-size: 34rpx; }

	/* ---------- 关于与版本 ---------- */
	.about {
		margin: $sp-6 $gutter 0; padding: $sp-5;
		background: $paper3; border-radius: $r-card;
	}
	.about-title { display: block; font-size: $fs-item; font-weight: 600; margin-bottom: $sp-1; color: $ink; }
	.about-text { font-size: $fs-meta; color: $text-2; line-height: 1.9; }
	.clear-data, .stats-retry {
		display: inline-block; margin-top: $sp-4; font-size: $fs-meta; color: $red;
		border: 1rpx solid rgba(156, 73, 57, .4); border-radius: $r-pill; padding: $sp-1 $sp-5;
	}
	.version {
		display: block; text-align: center; margin-top: $sp-6;
		font-size: $fs-caption; color: #b3a795;
	}
</style>
