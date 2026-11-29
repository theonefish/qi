<script>
	import { initVisitor } from './utils/visitor.js';

	export default {
		onLaunch: function() {
			// 初始化匿名标识（D-05）与访问会话标识（7.11 口径）
			initVisitor();
		},
		onShow: function() {},
		onHide: function() {}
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
