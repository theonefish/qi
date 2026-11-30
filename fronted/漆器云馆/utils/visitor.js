// 匿名标识（D-05：本地生成、长期保存）与访问会话标识（7.11：每次冷启动重新生成）
import { api } from './api.js';

const ANON_KEY = 'shuqi_anonymous_id';
// 行为上报缓冲的落盘键：onHide 时未发出的事件先存 storage，下次启动补报
const PENDING_EVENTS_KEY = 'shuqi_pending_events';
const PENDING_LIMIT = 200;
let visitId = '';
export let behaviorQueue = [];
let flushTimer = null;
// 已落盘的事件对象：同一条事件不重复写盘（onHide 预落盘后发送失败会再走一次 persistPending）
const persistedEvents = new WeakSet();

function uuid() {
	return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
		const r = (Math.random() * 16) | 0;
		return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
	});
}

export function initVisitor() {
	if (!uni.getStorageSync(ANON_KEY)) {
		uni.setStorageSync(ANON_KEY, uuid());
	}
	visitId = uuid();
	flushPendingEvents();
}

export function anonymousId() {
	let id = uni.getStorageSync(ANON_KEY);
	if (!id) {
		id = uuid();
		uni.setStorageSync(ANON_KEY, id);
	}
	return id;
}

export function currentVisitId() {
	return visitId || (visitId = uuid());
}

/**
 * 行为上报（7.11 口径）：攒批 2 秒合并发送，失败静默落盘，不阻塞阅读。
 * complete_chapter 由后端“完成本章”接口记录，前端不上报。
 */
export function report(eventType, payload = {}) {
	if (eventType === 'complete_chapter') return;
	behaviorQueue.push(Object.assign({ eventType }, payload));
	if (flushTimer) return;
	flushTimer = setTimeout(() => {
		flushTimer = null;
		flush();
	}, 2000);
}

/** 立即发送当前缓冲（onHide 时调用，避免用户直接退出丢失最后一批事件） */
export function flushBehaviors() {
	if (flushTimer) {
		clearTimeout(flushTimer);
		flushTimer = null;
	}
	flush();
}

/**
 * 清空内存中的上报状态：待发队列、合并定时器与当前会话标识。
 * 用户清除本机数据后调用，避免旧会话的事件继续上报、下次访问仍沿用旧 visitId。
 */
export function resetLocalState() {
	behaviorQueue = [];
	if (flushTimer) {
		clearTimeout(flushTimer);
		flushTimer = null;
	}
	visitId = '';
}

/** 取出落盘条目里的事件本体（旧版落盘直接存事件对象，这里做兼容） */
function pendingEventOf(item) {
	return item && item.event ? item.event : item;
}

/**
 * 把缓冲事件写入本地存储：App 退出或发送失败时调用，下次启动补报。
 * 每条事件固化当前 visitId，补报时按原会话上报，避免旧事件挂到新会话被后端去重误判。
 */
export function persistPending(events) {
	if (!events || !events.length) return;
	const batchVisitId = currentVisitId();
	const stored = uni.getStorageSync(PENDING_EVENTS_KEY) || [];
	const pending = [];
	events.forEach((event) => {
		if (persistedEvents.has(event)) return; // 已在 onHide 落过盘，不再重复写入
		persistedEvents.add(event);
		pending.push({ visitId: batchVisitId, event: event });
	});
	if (!pending.length) return;
	uni.setStorageSync(PENDING_EVENTS_KEY, stored.concat(pending).slice(-PENDING_LIMIT));
}

/** 从落盘缓冲中移除已发送成功的事件（按内容匹配），避免下次启动重复补报 */
function removePending(events) {
	const stored = uni.getStorageSync(PENDING_EVENTS_KEY) || [];
	if (!stored.length) return;
	const keys = events.map((event) => JSON.stringify(event));
	const remaining = stored.slice();
	keys.forEach((key) => {
		const index = remaining.findIndex((item) => JSON.stringify(pendingEventOf(item)) === key);
		if (index >= 0) remaining.splice(index, 1);
	});
	if (remaining.length) uni.setStorageSync(PENDING_EVENTS_KEY, remaining);
	else uni.removeStorageSync(PENDING_EVENTS_KEY);
}

function send(events, sessionId, fromPending) {
	if (!events.length) return;
	api.reportBehaviors({ anonymousId: anonymousId(), visitId: sessionId || currentVisitId(), events })
		.then(() => removePending(events)) // 发送成功后才删盘，失败保留等待下次补报
		.catch(() => {
			// 补报失败时事件仍留在盘上，不重复写入；正常发送失败才落盘
			if (!fromPending) persistPending(events);
		});
}

function flush() {
	const events = behaviorQueue;
	behaviorQueue = [];
	if (events.length) send(events);
}

/** 启动时补报上次退出前未发出的事件（发送成功后才删盘，失败保留） */
function flushPendingEvents() {
	const stored = uni.getStorageSync(PENDING_EVENTS_KEY) || [];
	if (!stored.length) return;
	// 按落盘时的会话分组：旧会话事件不能挂到新会话，否则会被后端会话内去重
	const groups = {};
	stored.forEach((item) => {
		const sessionId = (item && item.visitId) || '';
		const key = sessionId || 'legacy';
		(groups[key] = groups[key] || []).push(pendingEventOf(item));
	});
	Object.keys(groups).forEach((key) => {
		send(groups[key], key === 'legacy' ? '' : key, true);
	});
}
