<template>
	<view class="page">
		<page-head title="参观进度" sub="按正章统计，序章不计入" compact />

		<view class="summary">
			<text class="sum-num">{{ completedMain }} / {{ totalMain }} 章</text>
			<text class="sum-label">已完成正章 / 已发布正章</text>
		</view>

		<view class="ch-item" v-for="(item, idx) in list" :key="item.chapterId" hover-class="press"
			:hover-stay-time="80" @click="goRead(item)">
			<view class="ch-badge" :class="item.completed ? 'done' : ''">
				<text>{{ item.completed ? '✓' : (item.chapterType === 0 ? '序' : chapterOrder(idx)) }}</text>
			</view>
			<view class="ch-info">
				<text class="ch-title">{{ item.title }}</text>
				<text class="ch-sub">
					{{ item.completed ? '已完成' : (item.lastNodeId ? '读到此章 · 点击继续' : '未开始') }}
				</text>
			</view>
			<text class="ch-arrow">›</text>
		</view>

		<!-- 失败与「暂无章节」区分：失败给重试入口（本页未开下拉刷新） -->
		<empty-state v-if="loaded && loadError && list.length === 0" text="参观进度加载失败，请检查网络后重试"
			action-text="重新加载" @action="load" />
		<empty-state v-else-if="loaded && list.length === 0" text="暂无已发布章节" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { chapterOrderAt } from '../../utils/chapter.js';

	const list = ref([]);
	const loaded = ref(false);
	/** 加载失败标记：区分「暂无章节」与「请求失败」，失败时提供重试 */
	const loadError = ref(false);
	const completedMain = ref(0);
	const totalMain = ref(0);

	async function load() {
		loadError.value = false;
		try {
			list.value = (await api.progressList(anonymousId())) || [];
			totalMain.value = list.value.filter((c) => c.chapterType === 1).length;
			completedMain.value = list.value.filter((c) => c.chapterType === 1 && c.completed).length;
		} catch (e) {
			// 请求失败保留已有数据，标记错误以便展示重试入口
			loadError.value = true;
		}
		loaded.value = true;
	}

	// 正章序号：与云展馆共用同一口径（utils/chapter.js），序章不占号
	function chapterOrder(idx) {
		return chapterOrderAt(list.value, idx);
	}

	/** 从上次位置继续（5.6）：带 lastNodeId 定位到节点 */
	function goRead(item) {
		const url = '/pages/chapter/chapter?id=' + item.chapterId +
			(item.lastNodeId ? '&nodeId=' + item.lastNodeId : '');
		uni.navigateTo({ url });
	}

	onShow(() => { load(); });
</script>

<style lang="scss" scoped>
	.page { padding: 24rpx 32rpx 50rpx; }
	.summary {
		background: linear-gradient(135deg, #3b2924, #754337); color: #fbf0dd;
		border-radius: 22rpx; padding: 36rpx; text-align: center;
	}
	.sum-num { display: block; font-size: 56rpx; font-weight: 600; }
	.sum-label { display: block; font-size: 22rpx; color: #d9c1a0; margin-top: 8rpx; }
	.ch-item {
		display: flex; align-items: center; gap: 22rpx; background: $paper2;
		border: 1rpx solid $line; border-radius: 18rpx; padding: 24rpx; margin-top: 20rpx;
	}
	.ch-badge {
		width: 70rpx; height: 70rpx; border-radius: 50%; display: grid; place-items: center;
		background: #f1e6d7; color: $red; font-size: 26rpx; flex-shrink: 0;
	}
	.ch-badge.done { background: rgba(95, 118, 94, .15); color: $green; }
	.ch-info { flex: 1; }
	.ch-title { display: block; font-size: 28rpx; font-weight: 600; }
	.ch-sub { display: block; font-size: 21rpx; color: $muted; margin-top: 6rpx; }
	.ch-arrow { color: #a58b6e; font-size: 34rpx; }
</style>
