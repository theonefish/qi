<template>
	<view class="page">
		<!-- 页面标题与清空入口（FR-12 P1） -->
		<page-head title="浏览记录"
			:sub="list.length ? '共 ' + list.length + ' 条足迹' : '最近看过的章节、藏品、工艺与人物'" compact>
			<text class="top-clear" v-if="list.length" @click="clearAll">清空</text>
		</page-head>

		<!-- 按日期分组，组内按最近浏览时间倒序 -->
		<view class="group" v-for="g in groups" :key="g.key">
			<text class="group-label">{{ g.label }}</text>
			<view class="h-item" v-for="h in g.items" :key="h.targetType + '-' + h.targetId"
				hover-class="press" :hover-stay-time="80" @click="open(h)">
				<image v-if="h.imageUrl" :src="full(h.imageUrl)" class="h-img" mode="aspectFill" lazy-load />
				<view v-else class="h-img h-fallback"><text>{{ typeChar(h.targetType) }}</text></view>
				<view class="h-info">
					<view class="h-top">
						<text class="h-type">{{ typeLabel(h.targetType) }}</text>
						<text class="h-time">{{ timeText(h.visitTime) }}</text>
					</view>
					<text class="h-title">{{ h.title }}</text>
					<text class="h-sub" v-if="h.subtitle">{{ h.subtitle }}</text>
				</view>
				<text class="h-arrow">›</text>
			</view>
		</view>

		<!-- 失败与「确实没有记录」区分：失败给重试入口，避免误判为空 -->
		<empty-state v-if="loaded && loadError && list.length === 0" text="浏览记录加载失败，请检查网络后重试"
			action-text="重新加载" @action="load" />
		<empty-state v-else-if="loaded && list.length === 0" text="还没有浏览记录"
			hint="看过的章节、藏品、工艺和传承人会出现在这里" />
	</view>
</template>

<script setup>
	import { ref, computed } from 'vue';
	import { onShow, onPullDownRefresh } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';
	import { goPage } from '../../utils/nav.js';

	const list = ref([]);
	const loaded = ref(false);
	/** 加载失败标记：区分「没有记录」与「请求失败」，失败时提供重试 */
	const loadError = ref(false);

	const groups = computed(() => {
		const result = [];
		const index = {};
		for (const item of list.value) {
			const key = dateKey(item.visitTime);
			if (!index[key]) {
				index[key] = { key, label: dayLabel(key), items: [] };
				result.push(index[key]);
			}
			index[key].items.push(item);
		}
		return result;
	});

	function typeLabel(t) {
		return { chapter: '章节', artifact: '藏品', craft: '工艺', inheritor: '传承人', product: '文创' }[t] || '内容';
	}

	function typeChar(t) {
		return { chapter: '章', artifact: '藏', craft: '工', inheritor: '匠', product: '文' }[t] || '·';
	}

	/** 后端时间为 ISO 字符串，统一取 YYYY-MM-DD 分组 */
	function dateKey(t) {
		return String(t || '').replace('T', ' ').slice(0, 10);
	}

	function dayKey(offset) {
		const d = new Date();
		d.setDate(d.getDate() - offset);
		const m = String(d.getMonth() + 1).padStart(2, '0');
		const day = String(d.getDate()).padStart(2, '0');
		return d.getFullYear() + '-' + m + '-' + day;
	}

	function dayLabel(key) {
		if (key === dayKey(0)) return '今天';
		if (key === dayKey(1)) return '昨天';
		const parts = key.split('-');
		return parts.length === 3 ? Number(parts[1]) + '月' + Number(parts[2]) + '日' : key;
	}

	function timeText(t) {
		const text = String(t || '').replace('T', ' ');
		return text.length >= 16 ? text.slice(11, 16) : text;
	}

	async function load() {
		loadError.value = false;
		try {
			list.value = (await api.history(anonymousId(), 50)) || [];
		} catch (e) {
			// 请求失败保留已有数据，标记错误以便展示重试入口
			loadError.value = true;
		}
		loaded.value = true;
	}

	function open(h) {
		const map = {
			chapter: '/pages/chapter/chapter?id=',
			artifact: '/pages/artifact/artifact?id=',
			craft: '/pages/craft/craft?id=',
			inheritor: '/pages/inheritor/inheritor?id=',
			product: '/pages/product/product?id='
		};
		if (map[h.targetType]) {
			goPage(map[h.targetType] + h.targetId);
		}
	}

	function clearAll() {
		uni.showModal({
			title: '清空浏览记录',
			content: '清空后不可恢复，是否继续？',
			confirmColor: '#762d25',
			success: async (res) => {
				if (!res.confirm) return;
				try {
					await api.clearHistory(anonymousId());
					list.value = [];
					uni.showToast({ title: '已清空', icon: 'none' });
				} catch (e) { /* request 已提示 */ }
			}
		});
	}

	onShow(() => { load(); });

	onPullDownRefresh(async () => {
		await load();
		uni.stopPullDownRefresh();
	});
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-8; }
	.top-clear { font-size: $fs-meta; color: $red; padding: $sp-1 $sp-2; }
	.group { margin-bottom: $sp-2; }
	.group-label {
		display: block; font-size: $fs-meta; color: $muted;
		margin: $sp-3 $sp-1; letter-spacing: 2rpx;
	}
	.h-item {
		display: flex; align-items: center; gap: $sp-5; background: $card-bg;
		border: $card-border; border-radius: $r-card; padding: $sp-4; margin-bottom: $sp-3;
	}
	.h-img {
		width: $thumb-w; height: $thumb-h; border-radius: $r-thumb;
		flex-shrink: 0; background: #e8dfd2;
	}
	.h-fallback {
		display: flex; align-items: center; justify-content: center;
		color: $gold-deep; font-size: $fs-title;
	}
	.h-info { flex: 1; overflow: hidden; }
	.h-top { display: flex; align-items: center; justify-content: space-between; }
	.h-type {
		font-size: $fs-kicker; color: $gold-deep; background: rgba(181, 138, 74, .14);
		border-radius: $r-pill; padding: 2rpx 14rpx;
	}
	.h-time { font-size: $fs-caption; color: #b3a795; }
	.h-title {
		display: block; font-size: $fs-item; font-weight: 600; color: $ink; margin-top: $sp-2;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.h-sub {
		display: block; font-size: $fs-caption; color: $muted; margin-top: $sp-1;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.h-arrow { color: $gold-deep; font-size: 34rpx; }
</style>
