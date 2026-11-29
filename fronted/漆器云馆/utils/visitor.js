// 匿名标识（D-05：本地生成、长期保存）与访问会话标识（7.11：每次冷启动重新生成）
import { api } from './api.js';

const ANON_KEY = 'shuqi_anonymous_id';
// 行为上报缓冲的落盘键：onHide 时未发出的事件先存 storage，下次启动补报
const PENDING_EVENTS_KEY = 'shuqi_pending_events';
const PENDING_LIMIT = 200;
let visitId = '';
let behaviorQueue = [];
let flushTimer = null;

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

/** 把缓冲事件落盘：发送失败或 App 退出前调用，下次启动补报 */
function persistPending(events) {
	if (!events.length) return;
	const stored = uni.getStorageSync(PENDING_EVENTS_KEY) || [];
	const merged = stored.concat(events).slice(-PENDING_LIMIT);
	uni.setStorageSync(PENDING_EVENTS_KEY, merged);
}

function send(events) {
	if (!events.length) return;
	api.reportBehaviors({ anonymousId: anonymousId(), visitId: currentVisitId(), events })
		.catch(() => persistPending(events)); // 发送失败落盘，不静默丢弃
}

function flush() {
	const events = behaviorQueue;
	behaviorQueue = [];
	if (events.length) send(events);
}

/** 启动时补报上次退出前未发出的事件 */
function flushPendingEvents() {
	const stored = uni.getStorageSync(PENDING_EVENTS_KEY) || [];
	if (!stored.length) return;
	uni.removeStorageSync(PENDING_EVENTS_KEY);
	send(stored);
}
