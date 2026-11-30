<script>
	import { initVisitor, flushBehaviors, persistPending, behaviorQueue } from './utils/visitor.js';

	export default {
		onLaunch: function() {
			// 初始化匿名标识（D-05）与访问会话标识（7.11 口径）；顺带补报上次未发出的行为事件
			initVisitor();
			this.checkUpdate();
		},
		onShow: function() {},
		onHide: function() {
			// 用户可能看完章节直接退出：先把待发事件落盘，再尝试发送；成功后会自动从落盘副本移除
			persistPending(behaviorQueue);
			flushBehaviors();
		},
		// 全局异常捕获：uniStatistics 关闭且自建上报不含前端异常，先落日志便于排查
		onError: function(err) {
			console.error('[global error]', err);
		},
		onUnhandledRejection: function(res) {
			console.error('[unhandled rejection]', res && res.reason);
		},
		methods: {
			/** 小程序热更新检查：版本发布后引导用户重启新包，避免长期停留旧版本 */
			checkUpdate() {
				if (!uni.getUpdateManager) return;
				const manager = uni.getUpdateManager();
				manager.onUpdateReady(() => {
					uni.showModal({
						title: '更新提示',
						content: '新版本已准备好，是否重启应用？',
						success: (res) => {
							if (res.confirm) manager.applyUpdate();
						}
					});
				});
				manager.onUpdateFailed(() => {
					console.warn('[update] 新版本下载失败，将在下次启动重试');
				});
			}
		}
	}
</script>

<style>
	/* 全局基础样式：App.vue 作为入口不使用 scss 变量，避免 uni.scss 注入异常导致整站无法编译。
	   下列取值与 uni.scss 中的 token 完全一致。 */
	page {
		background: #f6f1e8;
		color: #28231f;
		font-family: -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Microsoft YaHei', sans-serif;
		line-height: 1.65;
	}
	button { background: transparent; }
	button::after { border: none; }

	/* ---------- 布局重构基类（阶段 0） ----------
	   sq- 前缀避免与各页 scoped 中已有的 .page / .card 同名而互相渗入。 */
	.sq-page { padding: 0 32rpx 48rpx; }
	.sq-card {
		background: #fffdf8;
		border: 1rpx solid #e6dccd;
		border-radius: 20rpx;
		padding: 24rpx;
	}
	.sq-btn {
		height: 88rpx;
		border-radius: 999rpx;
		background: #762d25;
		color: #fff5e9;
		font-size: 26rpx;
		letter-spacing: 4rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	/* 全局按压反馈：模板上加 hover-class="press" 生效 */
	.press { opacity: .72; }
</style>
