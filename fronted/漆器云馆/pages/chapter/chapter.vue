<template>
	<view class="page">
		<!-- 顶部大图（参考图文详情版式：满屏封面 + 查看大图） -->
		<view class="hero">
			<image v-if="chapter && chapter.coverUrl" :src="full(chapter.coverUrl)" mode="aspectFill"
				class="hero-img" @click="previewCover" />
			<view v-else class="hero-fallback">
				<text class="hero-no">{{ chapterNo }}</text>
			</view>
			<view class="hero-zoom" v-if="chapter && chapter.coverUrl" @click="previewCover">
				<text>查看大图</text>
			</view>
		</view>

		<!-- 内容卡：圆角上沿盖住大图，标题/元信息/分割线/正文依次排布（参考图文详情版式） -->
		<view class="sheet-head">
			<text class="sheet-title">{{ chapter ? chapter.title : (loadError ? '章节加载失败' : '加载中') }}</text>
			<text class="sheet-sub" v-if="chapter && chapter.subtitle">{{ chapter.subtitle }}</text>
			<view class="meta-line">
				<text class="meta-item">{{ chapterNo }}</text>
			</view>
			<view class="meta-line">
				<text class="meta-item">阅读进度</text>
				<view class="meta-track"><view class="meta-fill" :style="{ width: readPercent + '%' }"></view></view>
				<text class="meta-num">{{ readPercent }}%</text>
			</view>
		</view>

		<view class="sheet-divider"></view>

		<!-- 加载失败：整页兜底（非法 id / 已下架章节 / 弱网），提供重试入口 -->
		<view class="content" v-if="loadError && !chapter">
			<empty-state text="章节内容加载失败，可能已下架或网络异常" action-text="重新加载" @action="reload" />
		</view>

		<!-- 章节摘要（故事引入） -->
		<view class="intro" v-if="chapter && chapter.summary">
			<text class="intro-text">{{ chapter.summary }}</text>
		</view>

		<!-- 节点快捷导航（原型 node-nav：点击定位，滚动高亮；分支章节按活跃路径裁剪，§10.2） -->
		<scroll-view scroll-x class="node-nav" v-if="visibleNodes.length">
			<view class="node-nav-inner">
				<view class="chip" v-for="n in visibleNodes" :key="n.id" :class="{ active: currentNodeId === n.id }"
					@click="scrollToNode(n.id)">{{ n.title }}</view>
				<view class="chip chip-toggle" :class="{ active: showAll }" @click="toggleShowAll">浏览全部</view>
			</view>
		</scroll-view>

		<!-- 节点内容区（分支章节按活跃路径渲染：抉择处强制选择，§10.2；老章节仍为全量线性） -->
		<view class="content">
			<view class="node-section" v-for="(n, idx) in visibleNodes" :key="n.id" :id="'node-' + n.id"
				:class="{ ghost: showAll && !pathIdSet.has(n.id) }">
				<view class="ghost-badge" v-if="showAll && !pathIdSet.has(n.id)">
					<text class="gb-text">未选择的路线</text>
				</view>
				<view class="section-head">
					<text class="section-index">{{ pad(idx + 1) }}</text>
					<view class="sh-text">
						<text class="node-title">{{ n.title }}</text>
						<text class="node-sub" v-if="n.subtitle">{{ n.subtitle }}</text>
					</view>
				</view>

				<!-- 分支抉择节点：按钮交互，选择后沿所选路径继续（分支叙事 §10.2） -->
				<template v-if="n.nodeType === 'BRANCH'">
					<view class="branch-card">
						<text class="branch-kicker">MAKE A CHOICE</text>
						<text class="branch-q">{{ toPlainText(n.content) || '请选择你想走的路线' }}</text>
						<view class="branch-btns" v-if="chosen[n.id] === undefined">
							<view class="branch-btn" v-for="c in n.choices" :key="c.id" @click="chooseFrom(n, c)">{{ c.label }}</view>
						</view>
						<view class="branch-chosen" v-else>
							<text class="bc-label">已选 · {{ chosenLabel(n) }}</text>
							<text class="bc-repick" @click="reselect(n)">重选</text>
						</view>
					</view>
				</template>

				<!-- 图文节点：富文本与术语混排，术语与正文同行显示，点击弹释义 -->
								<template v-else-if="n.nodeType === 'TEXT'">
					<rich-terms :text="n.contentHtml" :term-map="termMap" @term="openTerm"
						@media-load="onMediaLoad" class="rich-block" />
				</template>

				<!-- 时间轴节点 -->
				<template v-else-if="n.nodeType === 'TIMELINE'">
					<view class="timeline">
						<view class="timeline-item" v-for="ev in n.events" :key="ev.id">
							<text class="tl-time">{{ ev.eventTime }}</text>
							<text class="tl-title">{{ ev.title }}</text>
							<rich-terms class="tl-desc" v-if="ev.description" :text="ev.description" :term-map="termMap"
								@term="openTerm" @media-load="onMediaLoad" />
						</view>
					</view>
				</template>

				<!-- 人物口述节点 -->
				<template v-else-if="n.nodeType === 'QUOTE'">
					<view class="quote-card">
						<text class="quote-mark">“</text>
						<text class="quote-text">{{ toPlainText(n.quoteText) }}</text>
						<view class="quote-person">
							<image v-if="n.inheritorPhotoUrl" :src="full(n.inheritorPhotoUrl)" class="avatar" mode="aspectFill" />
							<view v-else class="avatar avatar-fallback"><text class="avatar-char">匠</text></view>
							<view class="qp-text">
								<text class="qp-name">{{ n.inheritorName }}</text>
								<text class="qp-src" v-if="n.quoteSource">{{ n.quoteSource }}</text>
							</view>
						</view>
					</view>
				</template>

				<!-- 工序步骤节点 -->
				<template v-else-if="n.nodeType === 'PROCESS'">
					<view class="step-list">
						<view class="step-card" v-for="(s, si) in n.steps" :key="s.id">
							<view class="step-main" @click="toggleStep(n.id + '-' + s.id)">
								<view class="step-no"><text class="step-no-text">{{ stepLabel(si) }}</text></view>
								<view class="step-text"><text class="step-name">{{ s.name }}</text></view>
								<text class="step-toggle">{{ expanded[n.id + '-' + s.id] ? '－' : '＋' }}</text>
							</view>
							<view class="step-detail" v-if="expanded[n.id + '-' + s.id]">
								<image v-if="s.mediaUrl" :src="full(s.mediaUrl)" mode="widthFix" class="step-img"
									lazy-load @load="measureSoon" @click="previewStepImage(s.mediaUrl)" />
								<text class="step-intro">{{ s.intro }}</text>
							</view>
						</view>
					</view>
					<view class="note" v-if="n.content">
						<text class="note-strong">适用范围：</text>
						<text>{{ toPlainText(n.content) }}</text>
					</view>
				</template>
			</view>

			<!-- 关联内容卡（章节级关联，5.4 仅有效目标） -->
			<view class="node-section" v-if="relations.length">
				<view class="section-head">
					<text class="section-index">※</text>
					<view class="sh-text">
						<text class="node-title">相关内容</text>
						<text class="node-sub">点击进入详情，返回时保留本章阅读位置</text>
					</view>
				</view>
				<view class="relation-card" v-for="r in relations" :key="r.targetType + '-' + r.targetId"
					@click="openRelation(r)">
					<image v-if="r.image" :src="full(r.image)" class="relation-thumb" mode="aspectFill" lazy-load />
					<view v-else class="relation-thumb relation-thumb-fallback"><text class="rt-char">{{ typeChar(r.targetType) }}</text></view>
					<view class="relation-info">
						<text class="r-kicker">{{ typeLabel(r.targetType) }}</text>
						<text class="r-name">{{ r.name }}</text>
					</view>
					<text class="relation-arrow">›</text>
				</view>
			</view>

			<!-- 章节结尾（完成本章）：加载失败时整块不渲染，避免错误态下出现「完成本章」 -->
			<view class="finish" id="finish" v-if="chapter">
				<view class="finish-mark"><text class="fm-char">✓</text></view>
				<text class="finish-title">{{ completed ? '本章参观完成' : '阅读到这里，为本章画上句号' }}</text>
				<text class="finish-desc">{{ finishDesc }}</text>
				<button class="complete-btn" :disabled="completed" @click="onComplete">
					{{ completed ? '本章已完成' : '完成本章' }}
				</button>
				<view class="chapter-nav" v-if="prevChapter || nextChapter">
					<text class="nav-hint" v-if="prevChapter" @click="goPrev">‹ 上一章 · {{ prevChapter.title }}</text>
					<text class="nav-hint nav-next" v-if="nextChapter" @click="goNext">下一章 · {{ nextChapter.title }} ›</text>
				</view>
				<text class="next-hint" :class="{ 'next-hint-link': completed }" v-else @click="backToStart">你已完成本次参观 · 可从序章再看一遍</text>
			</view>
		</view>
		<view class="bottom-space"></view>

		<!-- 底部固定栏（原型 bottom-bar） -->
		<view class="bottom-bar">
			<view class="bottom-progress">
				<text class="b-title">{{ chapter ? chapter.title : '' }}</text>
				<text class="b-sub">{{ currentNodeTitle }}</text>
				<view class="bar"><view class="bar-fill" :style="{ width: readPercent + '%' }"></view></view>
			</view>
			<view class="bottom-next" @click="onBottomNext"><text class="bn-text">{{ pendingBranch ? '请先做出选择 ↑' : '章节结尾 ↓' }}</text></view>
		</view>

		<!-- 术语弹层（FR-06：关闭后停留在原阅读位置） -->
		<view class="overlay" v-if="termPopup" @click="termPopup = null">
			<view class="sheet" @click.stop>
				<view class="sheet-handle"></view>
				<text class="sheet-kicker">CULTURAL KNOWLEDGE</text>
				<text class="sheet-title">{{ termPopup.name }}</text>
				<rich-text class="sheet-body" :nodes="toRichHtml(termPopup.definition)"></rich-text>
				<text class="sheet-src" v-if="termPopup.source">来源：{{ termPopup.source }}</text>
				<button class="sheet-close" @click="termPopup = null">返回章节</button>
			</view>
		</view>
	</view>
</template>

<script setup>
	import { ref, computed, nextTick, reactive } from 'vue';
	import { onLoad, onShow, onHide, onPageScroll } from '@dcloudio/uni-app';
	import { api, full } from '../../utils/api.js';
	import { anonymousId, report } from '../../utils/visitor.js';
	import { collectTermIds, toPlainText, toRichHtml } from '../../utils/term.js';
	import { chapterOrderAt } from '../../utils/chapter.js';

	// back_main（7.11）：从关联详情页返回章节主线时上报（§3 补实现）
	let backFromRelation = false;

	const chapterId = ref(null);
	const chapter = ref(null);
	/** 章节加载失败标记：区分「加载中」与「加载失败」，失败时提供重试入口 */
	const loadError = ref(false);
	/** 已发布章节顺序列表：章号统一按 chapterOrderAt 计算，与进度页/云展馆口径一致 */
	const chapterList = ref([]);
	const nodes = ref([]);
	const relations = ref([]);
	const termMap = reactive({});
	const termPopup = ref(null);

	const currentNodeId = ref(null);
	const nodeTops = {};
	let contentHeight = 0;
	let windowHeight = 600;
	let resumeNodeId = null;
	let lastScrollAt = 0;
	/** 断点位置上次上报时间：快速滚动时节流，分支选择路径的主动上报不受限 */
	let lastPositionAt = 0;
	/** 节流窗口内最后一次待上报的节点：窗口结束时补发，避免丢掉尾部变更 */
	let pendingPosition = null;
	let positionTimer = null;

	const readPercent = ref(0);
	const expanded = ref({});
	const completed = ref(false);
	const nextChapter = ref(null);
	const prevChapter = ref(null);
	let loaded = false;
	/** 完成本章请求进行中标记：await 期间重复点击不再发第二次请求 */
	let completing = false;

	// ---- 分支叙事（设计稿 §10.1）：抉择选择 + 活跃路径渲染 ----
	const chosen = ref({});        // { 分支节点id: 选项id }
	const showAll = ref(false);    // 「浏览全部」：未走分支灰显展开
	const sortedNodes = computed(() => nodes.value);
	const nodeById = computed(() => Object.fromEntries(nodes.value.map((n) => [n.id, n])));

	/** 有效后继：显式覆盖 ?? sortOrder 的下一节点 */
	function nextOf(n) {
		if (n.nextNodeId != null) return n.nextNodeId;
		const i = sortedNodes.value.findIndex((x) => x.id === n.id);
		return i >= 0 && i < sortedNodes.value.length - 1 ? sortedNodes.value[i + 1].id : null;
	}

	/** 活跃路径：入口 → 沿选择/默认链 → 收尾；分支点未选择即停（强制选择） */
	const activePath = computed(() => {
		const list = [];
		const guard = new Set();
		let cur = sortedNodes.value[0];
		while (cur && !guard.has(cur.id)) {
			guard.add(cur.id);
			list.push(cur);
			if (cur.nodeType === 'BRANCH') {
				const cid = chosen.value[cur.id];
				if (cid == null) break;
				const c = (cur.choices || []).find((x) => x.id === cid);
				cur = c ? nodeById.value[c.targetNodeId] : null;
			} else {
				cur = nodeById.value[nextOf(cur)];
			}
		}
		return list;
	});

	const pathIdSet = computed(() => new Set(activePath.value.map((n) => n.id)));

	/** 渲染集合：默认只渲染活跃路径；「浏览全部」时全量渲染并灰显未走内容 */
	const visibleNodes = computed(() => (showAll.value ? sortedNodes.value : activePath.value));

	/** 路径停在未选择的分支点（渲染到此处等待抉择） */
	const pendingBranch = computed(() => {
		const last = activePath.value[activePath.value.length - 1];
		return last && last.nodeType === 'BRANCH' && chosen.value[last.id] === undefined ? last : null;
	});

	function pad(n) {
		return String(n || 0).padStart(2, '0');
	}

	/** 章号：与进度页/云展馆统一按 chapterOrderAt 计算（序章不占号），避免同章三处编号不一致 */
	const chapterNo = computed(() => {
		if (!chapter.value) return '';
		const idx = chapterList.value.findIndex(
			(c) => Number(c.chapterId != null ? c.chapterId : c.id) === Number(chapterId.value)
		);
		const order = idx >= 0 ? chapterOrderAt(chapterList.value, idx) : chapter.value.sortOrder;
		if (chapter.value.chapterType === 0) return '序章 · CHAPTER';
		return 'CHAPTER ' + pad(order);
	});

	/** 查看大图：点击封面或「查看大图」按钮，全屏浏览本章主视觉 */
	function previewCover() {
		const url = chapter.value && chapter.value.coverUrl;
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	const currentNodeTitle = computed(() => {
		const n = nodes.value.find((x) => x.id === currentNodeId.value);
		return n ? n.title : '正在阅读';
	});

	const finishDesc = computed(() => {
		if (completed.value) {
			return nextChapter.value
				? '下一步可以进入「' + nextChapter.value.title + '」，继续参观。'
				: '全部章节已参观完成，欢迎从序章再看一遍。';
		}
		return '完成后进度将计入全馆参观进度（序章不计入）。';
	});

	function stepLabel(i) {
		return String.fromCharCode(65 + (i % 26));
	}

	function typeLabel(t) {
		return { artifact: '关联藏品', craft: '关联工艺', inheritor: '关联人物' }[t] || '关联内容';
	}

	function typeChar(t) {
		return { artifact: '藏', craft: '工', inheritor: '匠' }[t] || '·';
	}

	async function load() {
		loadError.value = false;
		try {
			// 以章节页为启动页直接调试时无 id 参数：默认取第一个已发布章节（演示/调试入口）
			if (!chapterId.value) {
				const list = await api.chapters();
				if (!list || !list.length) {
					// 没有可读章节也属于加载失败：走页面错误态与重试入口，而不是停在「加载中」
					loadError.value = true;
					uni.showToast({ title: '暂无已发布章节', icon: 'none' });
					return;
				}
				chapterId.value = list[0].id;
				chapterList.value = list;
			}
			const detail = await api.chapter(chapterId.value);
			chapter.value = detail.chapter;
			// 浏览记录（FR-12 P1）：进入章节即记录，重复浏览只刷新时间
			api.recordHistory({
				anonymousId: anonymousId(), targetType: 'chapter', targetId: chapterId.value
			}).catch(() => {});

			// 先取术语释义，再构建节点（术语标记显示名优先用术语名称）
			const rawNodes = detail.nodes || [];
			const ids = collectTermIds(rawNodes);
			if (ids.length) {
				try {
					(await api.terms(ids) || []).forEach((t) => { termMap[t.id] = t; });
				} catch (e) { /* 释义缺失时标记仍显示，点击提示暂无释义 */ }
			}
			nodes.value = rawNodes.map((n) => {
				const node = Object.assign({}, n);
				if (n.nodeType === 'TEXT') {
					node.mediaList = n.media || [];
				}
				return node;
			});
			relations.value = detail.relations || [];

			// 完成状态与章节顺序（供完成反馈与下一章入口）
			// 进度接口单独兜底：它失败不代表章节读不了，按「空进度」继续初始化，避免整页功能静默失效
			let progress = [];
			try {
				progress = (await api.progressList(anonymousId())) || [];
				chapterList.value = progress;
			} catch (e) {
				uni.showToast({ title: '进度信息加载失败，可继续阅读', icon: 'none' });
				// 进度不可用但章号仍要对齐：补一次章节列表；再失败才退回 sortOrder 兜底
				try { chapterList.value = (await api.chapters()) || []; } catch (e2) { /* 保持空列表 */ }
			}
			const self = progress.find((p) => p.chapterId === Number(chapterId.value));
			completed.value = !!(self && self.completed);
			const idx = progress.findIndex((p) => p.chapterId === Number(chapterId.value));
			nextChapter.value = idx >= 0 && idx < progress.length - 1 ? progress[idx + 1] : null;
			prevChapter.value = idx > 0 ? progress[idx - 1] : null;
			// 断点续读还原分支选择（§10.3：choicePath = [{"n":分支id,"c":选项id}]）
			if (self && self.choicePath) {
				try {
					const map = {};
					(JSON.parse(self.choicePath) || []).forEach((p) => { map[p.n] = p.c; });
					chosen.value = map;
				} catch (e) { /* 解析失败按默认路径走 */ }
			}

			report('enter_chapter', { chapterId: Number(chapterId.value) });
			loaded = true;
			// 首屏布局稳定后再测坐标；续读定位依赖测量结果，必须放到测量回调里执行
			setTimeout(() => { measure(tryResume); }, 500);
		} catch (e) {
			// 非法/已下架章节、弱网失败：不再停留「加载中」，给失败态与重试入口
			loadError.value = true;
			uni.showToast({ title: '章节加载失败', icon: 'none' });
		}
	}

	/** 失败重试：清错误标记后重新拉取章节详情 */
	function reload() {
		loadError.value = false;
		load();
	}

	/** 工序步骤配图全屏预览 */
	function previewStepImage(url) {
		if (url) uni.previewImage({ urls: [full(url)] });
	}

	function tryResume() {
		if (resumeNodeId && nodeTops[resumeNodeId] !== undefined) {
			scrollToNode(resumeNodeId);
			resumeNodeId = null;
			return;
		}
		// 分支章节：续读位置不在活跃路径（藏在未选分支后）→ 定位到待抉择的分支点
		if (pendingBranch.value) {
			scrollToNode(pendingBranch.value.id);
		}
	}

	/**
	 * 测量各节点顶部位置与内容总高（阅读百分比 = 滚动 / (内容高 - 视口高)，14.5 阅读进度）。
	 * onMeasured 在坐标写入后执行：首屏续读定位必须等测量结果出来再滚动，否则拿不到坐标。
	 */
	function measure(onMeasured) {
		// 重测前清掉旧坐标：分支切换/节点隐藏后，残留坐标会让定位与高亮落在错误位置
		Object.keys(nodeTops).forEach((key) => { delete nodeTops[key]; });
		const query = uni.createSelectorQuery();
		query.selectAll('.node-section').boundingClientRect();
		query.select('.page').boundingClientRect();
		query.selectViewport().scrollOffset();
		query.exec((res) => {
			const rects = res[0] || [];
			const scrollTop = res[2] ? res[2].scrollTop : 0;
			rects.forEach((r) => {
				if (r && r.id) nodeTops[r.id.replace('node-', '')] = r.top + scrollTop;
			});
			if (res[1]) contentHeight = res[1].height;
			if (typeof onMeasured === 'function') onMeasured();
		});
	}

	let measureTimer = null;
	function measureSoon() {
		clearTimeout(measureTimer);
		measureTimer = setTimeout(measure, 200);
	}

	let mediaLoadTimer = null;
	/** 正文图片加载完成会撑高节点：300ms 防抖后重测坐标，连续多图只测一次 */
	function onMediaLoad() {
		clearTimeout(mediaLoadTimer);
		mediaLoadTimer = setTimeout(() => measure(), 300);
	}

	/** 真正发送断点位置（接口幂等）；发出后清空待补发标记 */
	function sendReadPosition(nodeId) {
		if (!nodeId) return;
		pendingPosition = null;
		const hasBranch = Object.keys(chosen.value).length > 0;
		api.readPosition({
			anonymousId: anonymousId(),
			chapterId: Number(chapterId.value),
			nodeId,
			choicePath: hasBranch ? JSON.stringify(toChoicePath()) : undefined
		}).catch(() => {});
	}

	/** 断点位置节流上报：首次立即发；窗口内只记最后一次，窗口结束时补发，保证尾部不丢 */
	function reportPositionThrottled(nodeId) {
		pendingPosition = nodeId;
		const now = Date.now();
		if (now - lastPositionAt >= 1500) {
			lastPositionAt = now;
			sendReadPosition(pendingPosition);
			return;
		}
		if (positionTimer) return;
		positionTimer = setTimeout(() => {
			positionTimer = null;
			lastPositionAt = Date.now();
			sendReadPosition(pendingPosition);
		}, 1500 - (now - lastPositionAt));
	}

	onPageScroll((e) => {
		if (!loaded) return;
		const max = Math.max(1, contentHeight - windowHeight);
		readPercent.value = Math.max(0, Math.min(100, Math.round((e.scrollTop / max) * 100)));
		const now = Date.now();
		if (now - lastScrollAt < 180) return;
		lastScrollAt = now;
		let current = null;
		// 只在实际渲染的节点里匹配当前位置：nodeTops 查不到坐标的节点直接跳过
		for (const n of visibleNodes.value) {
			const top = nodeTops[n.id];
			if (top !== undefined && e.scrollTop >= top - 150) current = n.id;
		}
		if (current && current !== currentNodeId.value) {
			currentNodeId.value = current;
			report('view_node', { chapterId: Number(chapterId.value), nodeId: current });
			// 快速滚动会连续切换节点：断点位置 1.5s 节流上报，窗口结束补发最后一次
			reportPositionThrottled(current);
		}
	});

	function scrollToNode(id) {
		const doScroll = () => {
			const top = nodeTops[id];
			if (top === undefined) return;
			uni.pageScrollTo({ scrollTop: Math.max(0, top - 130), duration: 300 });
		};
		if (nodeTops[id] === undefined) {
			measure();
			setTimeout(doScroll, 120);
		} else {
			doScroll();
		}
	}

	function scrollToEnd() {
		uni.pageScrollTo({ scrollTop: 999999, duration: 400 });
	}

	/** 「可从序章再看一遍」：仅已完成本章时可点，回到本章顶部（第一个节点） */
	function backToStart() {
		if (!completed.value) return;
		uni.pageScrollTo({ scrollTop: 0, duration: 300 });
	}

	function toggleStep(key) {
		expanded.value = Object.assign({}, expanded.value, { [key]: !expanded.value[key] });
	}

	function openTerm(id) {
		termPopup.value = termMap[id] || { name: '术语', definition: '暂无释义数据' };
	}

	function openRelation(r) {
		report('click_relation', { chapterId: Number(chapterId.value), targetType: r.targetType, targetId: r.targetId });
		backFromRelation = true; // 返回章节时触发 back_main 上报（7.11）
		const map = {
			artifact: '/pages/artifact/artifact?id=',
			craft: '/pages/craft/craft?id=',
			inheritor: '/pages/inheritor/inheritor?id='
		};
		if (map[r.targetType]) {
			uni.navigateTo({ url: map[r.targetType] + r.targetId });
		}
	}

	// 从关联详情返回章节主线 → back_main（chapterId = 来源章节）
	onShow(() => {
		if (backFromRelation) {
			backFromRelation = false;
			report('back_main', { chapterId: Number(chapterId.value) });
		}
	});

	// 离开页面（切后台/跳转）立即补发最后一次断点，不等 1.5s 节流窗口结束
	onHide(() => {
		if (pendingPosition) {
			clearTimeout(positionTimer);
			positionTimer = null;
			sendReadPosition(pendingPosition);
		}
	});

	// ---------------- 分支叙事交互（§10.3） ----------------

	function chosenLabel(n) {
		const c = (n.choices || []).find((x) => x.id === chosen.value[n.id]);
		return c ? c.label : '';
	}

	function toChoicePath() {
		return Object.entries(chosen.value).map(([bid, cid]) => ({ n: Number(bid), c: cid }));
	}

	/**
	 * 选项点击入口：非「浏览全部」模式下，灰显（不在活跃路径）的分支不允许改选，
	 * 避免把无效路径写进断点，把用户带离当前主线。
	 */
	function chooseFrom(n, c) {
		if (!showAll.value && !pathIdSet.value.has(n.id)) return;
		choose(n, c);
	}

	/** 抉择：记录选择 → 上报 → 续读位置带分支路径 → 展开并跳转到所选路线的图文内容（§10.3） */
	async function choose(n, c) {
		chosen.value = { ...chosen.value, [n.id]: c.id };
		const cid = Number(chapterId.value);
		report('choose_branch', { chapterId: cid, nodeId: n.id, targetType: 'choice', targetId: c.id });
		api.readPosition({
			anonymousId: anonymousId(), chapterId: cid, nodeId: n.id,
			choicePath: JSON.stringify(toChoicePath())
		}).catch(() => {});
		await nextTick();
		measure();
		// 定位到所选路线的首个图文节点：点击选项即到达对应图文内容
		scrollToNode(c.targetNodeId);
	}

	/** 重选：清除该分支及其后所有分支的选择，回到抉择点 */
	function reselect(n) {
		const idx = activePath.value.findIndex((x) => x.id === n.id);
		const keep = {};
		if (idx >= 0) {
			for (const item of activePath.value.slice(0, idx)) {
				if (item.nodeType === 'BRANCH' && chosen.value[item.id] !== undefined) {
					keep[item.id] = chosen.value[item.id];
				}
			}
		} else {
			// 分支不在活跃路径上（如在「浏览全部」里回看旧分支）：idx 为 -1，
			// 不能走 slice(0, -1)（会误删最后一项），改为按节点顺序保留它之前的选择
			const boundary = sortedNodes.value.findIndex((x) => x.id === n.id);
			for (let i = 0; i < boundary; i++) {
				const item = sortedNodes.value[i];
				if (item.nodeType === 'BRANCH' && chosen.value[item.id] !== undefined) {
					keep[item.id] = chosen.value[item.id];
				}
			}
		}
		chosen.value = keep;
		// 重选单独上报（改主意也是运营信号；新选项落地时 choose_branch 会照常上报）
		report('reselect_branch', { chapterId: Number(chapterId.value), nodeId: n.id });
		api.readPosition({
			anonymousId: anonymousId(), chapterId: Number(chapterId.value), nodeId: n.id,
			choicePath: JSON.stringify(toChoicePath())
		}).catch(() => {});
		nextTick(() => {
			measureSoon();
			scrollToNode(n.id);
		});
	}

	function toggleShowAll() {
		showAll.value = !showAll.value;
		nextTick(() => measureSoon());
	}

	/** 底部栏：路径停在分支点时定位到抉择点，否则跳章节结尾 */
	function onBottomNext() {
		if (pendingBranch.value) {
			scrollToNode(pendingBranch.value.id);
		} else {
			scrollToEnd();
		}
	}

	async function onComplete() {
		// in-flight 锁：await 期间重复点击不再发第二次请求
		if (completed.value || completing) return;
		completing = true;
		try {
			const res = await api.completeChapter({ anonymousId: anonymousId(), chapterId: Number(chapterId.value) });
			completed.value = true;
			uni.showToast({ title: res.firstTime ? `已完成 ${res.completedMain}/${res.totalMain} 章` : '本章已标记完成', icon: 'none' });
		} catch (e) { /* toast 已在 request 中提示 */ }
		finally { completing = false; }
	}

	function goNext() {
		if (!nextChapter.value) return;
		uni.redirectTo({ url: '/pages/chapter/chapter?id=' + nextChapter.value.chapterId });
	}

	function goPrev() {
		if (!prevChapter.value) return;
		uni.redirectTo({ url: '/pages/chapter/chapter?id=' + prevChapter.value.chapterId });
	}

	onLoad((options) => {
		windowHeight = (uni.getSystemInfoSync().windowHeight) || 600;
		// 参数缺失/非法（如旧链接 ?id=undefined）时按无参处理，回退到第一个已发布章节
		const id = Number(options.id);
		chapterId.value = Number.isFinite(id) && id > 0 ? id : null;
		resumeNodeId = options.nodeId ? Number(options.nodeId) : null;
		load();
	});
</script>

<style lang="scss" scoped>
	.page { padding-bottom: 40rpx; background: $paper2; }

	/* 顶部大图：满屏封面，无留白（参考图文详情版式） */
	.hero {
		position: relative; width: 100%; height: 720rpx; overflow: hidden;
		background: radial-gradient(ellipse at 75% 28%, #a75c42 0%, #7e352d 39%, #351b1b 100%);
	}
	.hero-img { display: block; width: 100%; height: 100%; }
	.hero-fallback { position: absolute; left: 0; top: 0; width: 100%; height: 100%; display: grid; place-items: center; }
	.hero-no { color: rgba(232, 201, 154, .5); font-size: 120rpx; font-family: Georgia, serif; }
	/* 「查看大图」胶囊按钮：贴在大图底部、内容卡上沿上方 */
	.hero-zoom {
		position: absolute; left: 50%; bottom: 92rpx; transform: translateX(-50%);
		padding: 12rpx 36rpx; border-radius: $r-pill;
		background: rgba(24, 18, 15, .45); border: 1rpx solid rgba(255, 245, 232, .35);
		color: #fff5e9; font-size: 22rpx; letter-spacing: 2rpx;
	}

	/* 内容卡：圆角上沿压住大图底部，与页面同色形成无缝白底 */
	.sheet-head {
		position: relative; z-index: 2; margin-top: -44rpx;
		background: $paper2; border-radius: 36rpx 36rpx 0 0;
		padding: 44rpx 40rpx 0;
	}
	.sheet-title {
		display: block; font-size: 56rpx; font-weight: 600;
		letter-spacing: 2rpx; line-height: 1.35; color: $ink;
	}
	.sheet-sub { display: block; font-size: 26rpx; color: $muted; margin-top: 14rpx; line-height: 1.7; }
	/* 元信息：章节编号 + 阅读进度（对应参考图的展期/地点两行） */
	.meta-line { display: flex; align-items: center; gap: 14rpx; margin-top: 14rpx; }
	.meta-item { font-size: 22rpx; color: #9a8f84; letter-spacing: 1rpx; }
	.meta-track { flex: 1; height: 6rpx; background: #ece3d5; border-radius: 6rpx; overflow: hidden; }
	.meta-fill { height: 100%; background: $red2; transition: width .2s; }
	.meta-num { font-size: 22rpx; color: $red; }
	.sheet-divider { height: 1rpx; background: $line; margin: 32rpx 40rpx 0; }

	.intro { padding: 32rpx 40rpx 8rpx; }
	.intro-text {
		display: block; font-size: 28rpx; color: #5f564c; line-height: 2;
		text-align: justify; letter-spacing: .5rpx;
	}

	.node-nav {
		position: sticky; top: 0; z-index: 15; background: rgba(255, 253, 248, .97);
		padding: 12rpx 30rpx; border-top: 1rpx solid #f0e8db; border-bottom: 1rpx solid #e7ddcf;
		white-space: nowrap;
	}
	.node-nav-inner { display: flex; gap: 14rpx; }
	.chip {
		display: inline-block; border: 1rpx solid #ddd0be; color: #786b5f; border-radius: $r-pill;
		padding: 10rpx 24rpx; font-size: 22rpx; background: transparent;
	}
	.chip.active { background: $red; border-color: $red; color: #fff5e8; }
	.chip-toggle { border-style: dashed; }

	/* 分支抉择卡片（分支叙事 §10.4，风格呼应口述卡片）——渐变属特例，保留暖一档 */
	.branch-card {
		border-radius: $r-card; background: linear-gradient(135deg, #4a2c23, #8a5030);
		padding: 36rpx; color: $cream; margin: 24rpx 0;
	}
	.branch-kicker { font-size: 16rpx; letter-spacing: 3rpx; color: #e8c99a; display: block; }
	.branch-q { display: block; font-size: 30rpx; line-height: 1.8; margin: 14rpx 0 6rpx; }
	.branch-btn { border: 1rpx solid #e8c99a; border-radius: $r-pill; padding: 20rpx;
		text-align: center; font-size: 28rpx; margin-top: 18rpx; }
	.branch-btn:active { background: rgba(232, 201, 154, .18); }
	.branch-chosen { display: flex; align-items: center; gap: 20rpx; margin-top: 10rpx;
		padding-top: 18rpx; border-top: 1rpx solid rgba(237, 213, 175, .25); }
	.bc-label { font-size: 26rpx; color: #f1e0ce; flex: 1; }
	.bc-repick { font-size: 24rpx; color: #e8c99a; border-bottom: 1rpx dashed #e8c99a; padding-bottom: 2rpx; }

	/* 「浏览全部」时未走分支的灰显内容 */
	.node-section.ghost { opacity: .45; }
	.ghost-badge { margin-bottom: -8rpx; }
	.gb-text { font-size: 20rpx; color: $gold-deep; border: 1rpx solid #d8c4a8;
		border-radius: $r-pill; padding: 4rpx 16rpx; }

	.content { padding: 0 40rpx 30rpx; }
	.node-section { padding: 26rpx 4rpx 36rpx; border-bottom: 1rpx solid $line; }
	.section-head { display: flex; gap: 20rpx; margin-bottom: 22rpx; }
	.section-index { font-family: Georgia, serif; font-size: 40rpx; color: #b18c5c; min-width: 56rpx; }
	.sh-text { flex: 1; }
	.node-title { display: block; font-size: 36rpx; font-weight: 600; }
	.node-sub { display: block; font-size: 22rpx; color: $muted; margin-top: 6rpx; }

	.photo-card { border-radius: $r-input; overflow: hidden; background: #e8dfd2; margin: 24rpx 0; }
	.photo-img { display: block; width: 100%; }
	.photo-caption { padding: 14rpx 20rpx; font-size: 20rpx; color: #85796b; background: $paper3; display: block; }

	.para { margin: 16rpx 0; }
	.para text { font-size: 26rpx; line-height: 2; color: #645b52; }
	.rich-block { display: block; }
	.term { border-bottom: 2rpx dashed $red2; color: $red; }

	.timeline { margin: 20rpx 0 0 18rpx; border-left: 2rpx solid #c9ad83; padding-left: 36rpx; }
	.timeline-item { position: relative; padding-bottom: 32rpx; }
	.timeline-item::before {
		content: ''; position: absolute; left: -46rpx; top: 10rpx; width: 14rpx; height: 14rpx;
		border-radius: 50%; background: $paper; border: 3rpx solid #a77c48;
	}
	.tl-time { display: block; font-size: 22rpx; color: $red; font-weight: 600; }
	.tl-title { display: block; font-size: 28rpx; margin-top: 4rpx; }
	.tl-desc { display: block; font-size: 24rpx; color: #6c6258; margin-top: 8rpx; line-height: 1.9; }

	.quote-card {
		border-radius: $r-card; background: $grad-ink;
		padding: 36rpx; color: $cream; margin: 24rpx 0;
	}
	.quote-mark { font-family: Georgia, serif; font-size: 64rpx; color: #d0ad77; line-height: 1; }
	.quote-text { display: block; font-size: 30rpx; line-height: 1.9; letter-spacing: 1rpx; margin-top: 6rpx; }
	.quote-person { display: flex; align-items: center; gap: 18rpx; margin-top: 26rpx; padding-top: 22rpx; border-top: 1rpx solid rgba(237, 213, 175, .25); }
	.avatar { width: 66rpx; height: 66rpx; border-radius: 50%; }
	.avatar-fallback { background: #bd9360; display: grid; place-items: center; }
	.avatar-char { color: #3a2924; font-size: 28rpx; }
	.qp-text { flex: 1; }
	.qp-name { display: block; font-size: 24rpx; font-weight: 600; }
	.qp-src { display: block; font-size: 20rpx; color: #d9c1a0; margin-top: 4rpx; }

	.step-list { display: grid; gap: 18rpx; margin: 24rpx 0; }
	.step-card { border: 1rpx solid #e4d8c8; border-radius: 18rpx; background: $paper2; overflow: hidden; }
	.step-main { display: flex; align-items: center; gap: 22rpx; padding: 24rpx; }
	.step-no {
		width: 64rpx; height: 64rpx; border-radius: 50%; display: grid; place-items: center;
		background: #f1e6d7; flex-shrink: 0;
	}
	.step-no-text { color: $red; font-family: Georgia, serif; font-size: 26rpx; }
	.step-text { flex: 1; }
	.step-name { font-size: 28rpx; font-weight: 600; }
	.step-toggle { color: #9b866c; font-size: 34rpx; }
	.step-detail { padding: 0 30rpx 28rpx 110rpx; }
	.step-img { width: 100%; border-radius: 12rpx; margin-bottom: 14rpx; }
	.step-intro { font-size: 24rpx; color: #6b6258; line-height: 1.9; }

	.note {
		background: #eee6da; border-radius: 16rpx; padding: 22rpx 26rpx;
		font-size: 24rpx; color: #685e52; line-height: 1.9; margin: 20rpx 0 0;
	}
	.note-strong { color: #5a4030; font-weight: 600; }

	.relation-card {
		display: flex; align-items: center; gap: 22rpx; padding: 22rpx;
		background: $paper2; border: 1rpx solid #e5d8c7; border-radius: 18rpx; margin: 22rpx 0;
	}
	.relation-thumb { width: 150rpx; height: 130rpx; border-radius: 12rpx; background: #492622; flex-shrink: 0; }
	.relation-thumb-fallback { display: grid; place-items: center; background: #eee0cb; }
	.rt-char { color: #a07b4d; font-size: 40rpx; }
	.relation-info { flex: 1; }
	.r-kicker { font-size: 20rpx; color: #a07b4d; display: block; }
	.r-name { font-size: 28rpx; font-weight: 600; display: block; margin-top: 6rpx; }
	.relation-arrow { color: #a58b6e; font-size: 36rpx; }

	.finish { margin: 30rpx 0 0; padding: 40rpx 30rpx; text-align: center; background: $paper3; border-radius: $r-card; }
	.finish-mark {
		width: 80rpx; height: 80rpx; border-radius: 50%; border: 1rpx solid $gold; color: #94703e;
		display: grid; place-items: center; margin: 0 auto 16rpx;
	}
	.fm-char { font-size: 36rpx; }
	.finish-title { display: block; font-size: 36rpx; font-weight: 500; }
	.finish-desc { display: block; font-size: 22rpx; color: #776b5f; margin: 12rpx 0 26rpx; }
	.complete-btn {
		background: $red; color: #fff5e9; border-radius: 56rpx; font-size: 28rpx;
		letter-spacing: 4rpx; padding: 6rpx 48rpx;
	}
	.complete-btn[disabled] { opacity: .6; color: #fff5e9; background: $red; }
	.next-hint { display: block; font-size: 22rpx; color: #8d7860; margin-top: 22rpx; }
	/* 已完成时这句提示可点（回到本章顶部），用下划线给出可点击暗示 */
	.next-hint-link { color: $red; text-decoration: underline; }
	.chapter-nav { display: flex; justify-content: space-between; align-items: center; margin-top: 22rpx; }
	.nav-hint {
		display: block; font-size: 22rpx; color: #8d7860; max-width: 48%;
		overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
	}
	.nav-next { text-align: right; }

	.bottom-space { height: 140rpx; }
	.bottom-bar {
		position: fixed; bottom: 0; left: 0; right: 0; z-index: 30;
		background: rgba(255, 253, 248, .97); border-top: 1rpx solid #e7ddcf;
		padding: 18rpx 30rpx calc(18rpx + env(safe-area-inset-bottom));
		display: flex; align-items: center; gap: 22rpx;
	}
	.bottom-progress { flex: 1; }
	.b-title { display: block; font-size: 24rpx; font-weight: 600; }
	.b-sub { display: block; font-size: 20rpx; color: $muted; margin-top: 2rpx; }
	.bar { height: 6rpx; background: #e9dfd1; border-radius: 6rpx; margin-top: 10rpx; overflow: hidden; }
	.bar-fill { height: 100%; background: $red2; display: block; }
	.bottom-next { border: 1rpx solid $red; border-radius: 44rpx; padding: 12rpx 26rpx; }
	.bn-text { color: $red; font-size: 22rpx; }

	.overlay {
		position: fixed; top: 0; left: 0; right: 0; bottom: 0; z-index: 60;
		background: rgba(28, 20, 17, .5); display: flex; align-items: flex-end;
	}
	.sheet {
		width: 100%; background: $paper2; border-radius: 32rpx 32rpx 0 0;
		padding: 20rpx 40rpx calc(40rpx + env(safe-area-inset-bottom));
	}
	.sheet-handle { width: 70rpx; height: 8rpx; border-radius: 6rpx; background: #ded2c1; margin: 0 auto 26rpx; }
	.sheet-kicker { font-size: 18rpx; color: $gold; letter-spacing: 3rpx; display: block; }
	.sheet-title { display: block; font-size: 40rpx; font-weight: 500; margin: 8rpx 0 16rpx; }
	.sheet-body { display: block; font-size: 26rpx; line-height: 1.9; color: #6b6157; }
	.sheet-src { display: block; font-size: 20rpx; color: #9b8c7c; margin-top: 16rpx; }
	.sheet-close { margin-top: 30rpx; background: #eee6da; color: #695b4d; border-radius: 44rpx; font-size: 24rpx; }
</style>
