<template>
	<view class="page">
		<page-head title="意见反馈" sub="对展馆内容、功能或体验的建议与问题" compact />

		<!-- 提交表单 -->
		<view class="form-card">
			<text class="form-title">提交反馈</text>
			<view class="ta-wrap">
				<textarea class="ta" v-model="content" maxlength="1000" placeholder="请描述你的建议或遇到的问题…"
					placeholder-class="ta-ph"></textarea>
				<text class="ta-count">{{ content.length }}/1000</text>
			</view>
			<!-- 联系方式选填：便于管理员回复（后端 contact 字段 ≤100 字） -->
			<input class="contact-input" v-model="contact" maxlength="100" placeholder="选填，便于回复你"
				placeholder-class="ta-ph" />
			<button class="submit-btn" :disabled="submitting || content.trim().length < 10" @click="submit">
				{{ submitting ? '提交中…' : '提交反馈' }}
			</button>
			<text class="form-hint">反馈将由管理员在后台查看并回复</text>
		</view>

		<!-- 我的反馈 -->
		<view class="list-head" v-if="list.length">
			<text class="list-title">我的反馈（{{ list.length }}）</text>
		</view>
		<view class="fb-card" v-for="f in list" :key="f.id">
			<view class="fb-top">
				<text class="fb-tag" :class="f.status === 1 ? 'replied' : 'pending'">
					{{ f.status === 1 ? '已回复' : '待处理' }}
				</text>
				<text class="fb-time">{{ shortTime(f.createTime) }}</text>
			</view>
			<text class="fb-content">{{ f.content }}</text>
			<view class="fb-reply" v-if="f.reply">
				<text class="fb-reply-label">管理员回复：</text>
				<text class="fb-reply-text">{{ f.reply }}</text>
			</view>
		</view>

		<empty-state v-if="!loading && loadError" text="反馈记录加载失败" action-text="重新加载" @action="load" />
		<empty-state v-else-if="!loading && !list.length" text="还没有反馈记录，上面的表单提交后这里会显示" />
	</view>
</template>

<script setup>
	import { ref } from 'vue';
	import { onShow } from '@dcloudio/uni-app';
	import { api } from '../../utils/api.js';
	import { anonymousId } from '../../utils/visitor.js';

	const content = ref('');
	/** 选填联系方式：可为空，后端透传后随反馈记录展示 */
	const contact = ref('');
	const submitting = ref(false);
	const list = ref([]);
	const loading = ref(false);
	/** 接口失败标记：与「成功但为空」区分，失败时给重新加载入口 */
	const loadError = ref(false);

	function shortTime(t) {
		return t ? String(t).replace('T', ' ').slice(5, 16) : '';
	}

	async function load() {
		loading.value = true;
		loadError.value = false;
		try {
			list.value = (await api.myFeedbacks(anonymousId())) || [];
		} catch (e) {
			// 失败时列表保持为空，由 loadError 决定展示错误态而非空态
			list.value = [];
			loadError.value = true;
		} finally {
			loading.value = false;
		}
	}

	async function submit() {
		const text = content.value.trim();
		if (text.length < 10) {
			uni.showToast({ title: '反馈内容至少 10 个字', icon: 'none' });
			return;
		}
		submitting.value = true;
		try {
			await api.submitFeedback({ anonymousId: anonymousId(), content: text, contact: contact.value.trim() });
			uni.showToast({ title: '已提交，感谢反馈', icon: 'none' });
			content.value = '';
			contact.value = '';
			load();
		} catch (e) { /* request 已提示 */ } finally {
			submitting.value = false;
		}
	}

	onShow(() => {
		load();
	});
</script>

<style lang="scss" scoped>
	.page { padding: $sp-5 $gutter $sp-7; }
	.form-card {
		background: $card-bg; border: $card-border; border-radius: $r-card; padding: $sp-6;
	}
	.form-title { display: block; font-size: $fs-item; font-weight: 600; color: $ink; }
	.ta-wrap { position: relative; margin-top: $sp-5; }
	.ta {
		width: 100%; height: 240rpx; box-sizing: border-box; padding: $sp-4 $sp-4 $sp-6;
		background: $paper2; border: 1rpx solid #e4d8c8; border-radius: $r-input;
		font-size: $fs-body; color: #4a3a2c;
	}
	.ta-ph { color: #b8a893; }
	.ta-count { position: absolute; right: $sp-4; bottom: $sp-3; font-size: $fs-caption; color: #b8a893; }
	/* 联系方式输入框：沿用文本框的底色与描边，仅高度收窄为单行 */
	.contact-input {
		margin-top: $sp-4; height: 84rpx; box-sizing: border-box; padding: 0 $sp-4;
		background: $paper2; border: 1rpx solid #e4d8c8; border-radius: $r-input;
		font-size: $fs-body; color: #4a3a2c;
	}
	.submit-btn {
		margin-top: $sp-5; background: $red; color: #fff5e9;
		border-radius: $r-pill; font-size: $fs-body; letter-spacing: 4rpx;
	}
	.submit-btn[disabled] { opacity: .5; color: #fff5e9; background: $red; }
	.form-hint { display: block; text-align: center; font-size: $fs-caption; color: #a08a70; margin-top: $sp-3; }

	.list-head { padding: $sp-6 0 $sp-1; }
	.list-title { font-size: $fs-item; font-weight: 600; color: $ink; }
	.fb-card {
		background: $card-bg; border: $card-border; border-radius: $r-card;
		padding: $sp-5; margin-top: $sp-4;
	}
	.fb-top { display: flex; justify-content: space-between; align-items: center; }
	.fb-tag { font-size: $fs-caption; border-radius: $r-pill; padding: 4rpx 16rpx; }
	.fb-tag.pending { color: #b06a1e; background: #fde9d2; }
	.fb-tag.replied { color: #3d7a3d; background: #e2f0e2; }
	.fb-time { font-size: $fs-caption; color: #b8a893; }
	.fb-content { display: block; font-size: $fs-body; color: #4a3a2c; line-height: 1.8; margin-top: $sp-3; }
	.fb-reply {
		margin-top: $sp-3; background: $paper3; border-radius: $r-thumb;
		padding: $sp-3 $sp-4;
	}
	.fb-reply-label { color: #5a4030; font-weight: 600; font-size: $fs-meta; }
	.fb-reply-text { font-size: $fs-body; color: #685e52; line-height: 1.8; }
</style>
