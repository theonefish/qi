# 蜀漆云馆后端接口手册（前端接入用）

> 对应后端代码：`qi/` 工程；生成时间 2026-11-07。
> 联调环境：`http://localhost:8080`（Spring Boot 4.1.2 / JDK 21 / MySQL 8.0）。
> 在线调试：`http://localhost:8080/swagger-ui/index.html`；原始规范 JSON：`/v3/api-docs`。

## 0. 全局约定

| 项 | 约定 |
| --- | --- |
| 统一响应体 | `{ "code": 0, "msg": "success", "data": ... }`；`code=0` 成功，非 0 失败，`msg` 为可直接展示的错误文案 |
| 常见错误码 | 400 参数/业务校验失败；401 未登录或登录过期；404 内容不存在或已下架；500 服务器错误 |
| 鉴权 | `/admin/**` 全部需要登录，请求头 `Authorization: <token>`（无 Bearer 前缀，Sa-Token）；唯一例外 `POST /admin/auth/login`；`/app/**` 全部匿名 |
| 分页 | 请求 `pageNum`（默认 1）、`pageSize`（默认 10）；响应 `data = { list, total, pageNum, pageSize }` |
| 内容状态 status | 0 草稿 / 1 已发布 / 2 已下架 |
| 发布状态 publishStatus | 0 发布中 / 1 发布成功 / 2 发布失败 / 3 回滚成功 / 4 回滚失败 |
| 文件访问 | 上传接口返回相对地址如 `/files/2026/11/xxx.jpg`，完整地址 = `http://localhost:8080` + 相对地址 |
| 跨域 | 已放行后台前端开发地址 `http://localhost:5173`；小程序端无同源限制，不受 CORS 约束 |
| 时间格式 | `yyyy-MM-dd HH:mm:ss`（LocalDateTime JSON 序列化） |
| 接口前缀规划 | `/admin/**` 管理后台用；`/app/**` 小程序用。后续新增接口遵循同一前缀 |

## 1. 管理员认证（auth）

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| POST | /admin/auth/login | 免登录 | body `{ "username": "admin", "password": "..." }`；返回 `data = { "token": "...", "displayName": "管理员" }`；登录后所有 /admin 请求携带 `Authorization: <token>` |
| POST | /admin/auth/logout | 需要 | 退出登录，data 为 null |
| GET | /admin/auth/me | 需要 | 返回当前管理员显示名称（字符串） |

## 2. 藏品模块（artifact）

### 2.1 类别字典（D-27 受控字典）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /admin/artifact-categories | 全部类别，`data = [{ id, name, sortOrder, ... }]` |
| POST | /admin/artifact-categories | body `{ "name": "漆器" }`，返回新类别 id |

### 2.2 藏品管理

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/artifacts | query：pageNum、pageSize、name（模糊）、categoryId、status | PageResult\<Artifact\> |
| GET | /admin/artifacts/{id} | - | `{ artifact, categoryName, relations: [{ id, targetType, targetId, sortOrder }] }` |
| POST | /admin/artifacts | ArtifactSaveRequest | 新藏品 id |
| PUT | /admin/artifacts/{id} | 同上（路径 id 优先） | id |
| PUT | /admin/artifacts/{id}/relations | `{ "targets": [{ "targetType": "chapter/craft/inheritor", "targetId": 1 }] }` | -（整体替换关联） |
| POST | /admin/artifacts/{id}/audit | `{ "pass": true }` | -（审核人自动取当前管理员） |
| POST | /admin/artifacts/{id}/publish | `{ "modifySummary": "首次发布" }`（必填） | PublishRecord |
| POST | /admin/artifacts/{id}/off-shelf | - | - |
| GET | /admin/artifacts/{id}/publish-records | - | List\<PublishRecord\> |
| GET | /admin/artifacts/publish-records | query：pageNum、pageSize、objectType（如 artifact）、keyword | PageResult\<PublishRecord\>（内容发布记录统一查询，仅查看） |

ArtifactSaveRequest 字段：`categoryId*`、`name*`、`era`、`material`、`craftDesc`、`story`、`motifMeaning`、`mainImageUrl*`、`source*`、`authorizationNote`（* 必填）。新增后状态为草稿。

Artifact 实体关键字段：`id, categoryId, name, era, material, craftDesc, story, motifMeaning, mainImageUrl, source, authorizationNote, auditStatus(0/1), auditBy, auditTime, status, createTime`。

### 2.3 发布校验规则（发布接口返回的 400 文案即对应原因）

名称、类别、主图、资料来源必填；审核状态须为已审核；至少一条关联；全部通过后 status 变为 1 并生成发布记录。

## 3. 媒体资源（media）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| POST | /admin/media/upload | multipart/form-data：`file`（必填）、name、source、authorizationNote（可选） | MediaAsset，含 `url`（/files/... 相对地址） |
| GET | /admin/media | query：pageNum、pageSize、mediaType（image/audio/video/file）、keyword | PageResult\<MediaAsset\> |

上传白名单：jpg/jpeg/png/gif/webp/bmp/mp3/mp4/wav/m4a/pdf；单文件 ≤ 20MB。文件直接通过 `http://localhost:8080/files/...` 访问。

## 4. 工艺与工序（craft）

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | /admin/crafts | - | List\<Craft\> |
| POST | /admin/crafts | `{ name*, overview, feature, scope, source }` | 新建为草稿 |
| PUT | /admin/crafts/{id} | 同上 | 编辑 |
| DELETE | /admin/crafts/{id} | - | 逻辑删除（工序一并删除） |
| GET | /admin/crafts/{id}/steps | - | List\<CraftStep\>（按 sortOrder 排序） |
| POST | /admin/crafts/{id}/steps | `{ name*, intro, mediaId }` | 新工序，自动排到末尾 |
| PUT | /admin/crafts/{id}/steps/{stepId} | 同上 | 编辑 |
| DELETE | /admin/crafts/{id}/steps/{stepId} | - | 删除 |
| POST | /admin/crafts/{id}/steps/{stepId}/move | query：direction=up/down | 上下移动排序 |
| POST | /admin/crafts/{id}/publish | `{ "modifySummary": "..." }`（必填） | PublishRecord（校验：名称/概述/适用范围/至少一个有效工序，5.2） |
| POST | /admin/crafts/{id}/off-shelf | - | - |

Craft 字段：`id, name, overview, feature, scope, source, status, createTime`。CraftStep 字段：`id, craftId, name, intro, mediaId, sortOrder`。

## 5. 传承人（inheritor）

| 方法 | 路径 | 请求 |
| --- | --- | --- |
| GET | /admin/inheritors | -（List\<Inheritor\>） |
| POST | /admin/inheritors | `{ name*, photoUrl, intro, career, story, source }` |
| PUT | /admin/inheritors/{id} | 同上 |
| DELETE | /admin/inheritors/{id} | - |
| POST | /admin/inheritors/{id}/audit | `{ "pass": true }` | 简单自审（D-20） |
| POST | /admin/inheritors/{id}/publish | `{ "modifySummary": "..." }` | PublishRecord（校验：姓名/简介/照片/来源/审核通过，5.2） |
| POST | /admin/inheritors/{id}/off-shelf | - | - |

Inheritor 字段：`id, name, photoUrl, intro, career, story, source, auditStatus, auditBy, auditTime, status, createTime`。

## 6. 历史事件（timeline-event）

| 方法 | 路径 | 请求 |
| --- | --- | --- |
| GET | /admin/timeline-events | query：pageNum、pageSize、keyword（分页） |
| GET | /admin/timeline-events/{id} | -（编辑回显，任意状态） |
| POST | /admin/timeline-events | `{ eventTime*, title*, description, mediaId, source* }` |
| PUT | /admin/timeline-events/{id} | 同上 |
| DELETE | /admin/timeline-events/{id} | -（级联清理 content_relation、node_event_relation） |
| POST | /admin/timeline-events/{id}/publish | `{ "modifySummary": "..." }` | PublishRecord（校验：时间/名称/事件介绍/来源，5.2） |
| POST | /admin/timeline-events/{id}/off-shelf | - | - |

TimelineEvent 字段：`id, eventTime, title, description, mediaId, source, status, createTime`。

## 7. 章节与叙事节点（chapter）

### 7.1 章节管理

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/chapters | query：pageNum、pageSize、status、keyword | PageResult\<Chapter\>（按 sortOrder 升序） |
| GET | /admin/chapters/{id} | - | `{ chapter, nodes: [ChapterNode], relations: [...] }` |
| POST | /admin/chapters | `{ title*, subtitle, coverUrl, summary, chapterType*(0 序章/1 正章), sortOrder }` | id |
| PUT | /admin/chapters/{id} | 同上 | id |
| DELETE | /admin/chapters/{id} | - | -（章节与节点一并逻辑删除） |
| PUT | /admin/chapters/{id}/relations | 同藏品关联结构 | - |
| POST | /admin/chapters/{id}/publish | `{ "modifySummary": "..." }`（必填） | PublishRecord |
| POST | /admin/chapters/{id}/off-shelf | - | - |
| GET | /admin/chapters/{id}/publish-records | - | List\<PublishRecord\> |

Chapter 字段：`id, title, subtitle, coverUrl, summary, chapterType, sortOrder, status, createTime`。
章节发布校验：标题/封面/摘要/类型/排序必填 + 至少一个通过类型校验的叙事节点 + 分支流向图规则（无环 / 无孤岛 / 收尾节点唯一 / BRANCH 选项 ≥2，见 7.4）。

### 7.2 叙事节点管理（前缀 `/admin/chapters/{chapterId}/nodes`）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | /admin/chapters/{chapterId}/nodes | 节点基础列表（按配置顺序，不含扩展数据） |
| GET | /admin/chapters/{chapterId}/nodes/{nodeId} | 节点详情：`{ node, quote, eventRefs[], craftRefs[], mediaRefs[] }`（编辑表单回显用） |
| POST | /admin/chapters/{chapterId}/nodes | NodeSaveRequest，返回节点 id |
| PUT | /admin/chapters/{chapterId}/nodes/{nodeId} | 同上 |
| DELETE | /admin/chapters/{chapterId}/nodes/{nodeId} | 删除节点（扩展数据物理删除；分支关系级联清理：自身选项、指向自身的选项、指向自身的覆盖边） |
| POST | /admin/chapters/{chapterId}/nodes/{nodeId}/move | query：direction=up/down |
| PUT | /admin/chapters/{chapterId}/nodes/{nodeId}/next | 流向覆盖连线（7.4）：body `{ "targetNodeId": 5 }` 或 `{ "targetNodeId": null }` 清除；BRANCH 节点不可设置（走向由选项决定） |

**NodeSaveRequest（多态请求体，按 nodeType 校验）：**

```json
{
  "nodeType": "TEXT | TIMELINE | QUOTE | PROCESS | BRANCH",
  "title": "节点标题（必填）",
  "subtitle": "副标题（可选）",
  "content": "TEXT：正文，术语写 [[term:ID]] 标记；PROCESS：适用范围说明；BRANCH：分支引导文案",
  "source": "资料来源",

  "media":  [ { "mediaId": 1, "caption": "图片说明" } ],
  "eventIds": [1, 2],
  "inheritorId": 1,
  "quoteText": "口述原文",
  "quoteSource": "口述来源",
  "authorizationNote": "授权说明",
  "craftId": 1,
  "craftStepIds": [3, 4],

  "nextNodeId": null,
  "flowPos": "320,180",
  "choices": [ { "label": "去制胎坊", "targetNodeId": 5 } ]
}
```

- `nextNodeId`：显式流向覆盖（分支叙事）；null=按 sortOrder 的下一节点。BRANCH 恒为 null
- `flowPos`：图编排画布坐标，随节点保存（不传会被清空——结构变更必须全量回传，见 7.4）
- `choices`：仅 BRANCH 有效；保存语义 **null=保留现有选项、[] =清空、非空=整体替换**（ChapterEdit 表单保存不带此字段，避免覆盖分支编排页配置）

按类型的必填项：

| 类型 | 必填 | 选填 |
| --- | --- | --- |
| TEXT 图文 | title、content | subtitle、source、media[] |
| TIMELINE 时间轴 | title、eventIds（≥1，事件必须存在） | source |
| QUOTE 人物口述 | title、inheritorId（必须存在）、quoteText | quoteSource、authorizationNote、source |
| PROCESS 工序步骤 | title、craftId（必须存在）、content（适用范围说明） | craftStepIds（空=整工艺概览，须属于该工艺）、media[]、source |
| BRANCH 分支抉择 | title、choices（target 须为同章存在节点且不重复；非空时每项须有文案。「≥2」由发布校验强制，保存允许 [] 与单选项中间态） | content（引导文案，建议填写）、subtitle、source |

### 7.3 小程序章节详情返回结构（GET /app/chapters/{id}）

```json
{
  "chapter": { "id": 1, "title": "第二章：百工成器", "chapterType": 1, "sortOrder": 2, "...": "..." },
  "nodes": [
    {
      "id": 10, "nodeType": "TEXT", "title": "...", "subtitle": "...", "content": "...（含 [[term:1]] 标记）", "source": "...",
      "media": [ { "id": 1, "url": "/files/2026/11/x.jpg", "caption": "..." } ],
      "events": [], "quoteText": null, "quoteSource": null, "inheritorName": null, "inheritorPhotoUrl": null,
      "craft": null, "steps": [],
      "nextNodeId": null, "choices": []
    },
    {
      "id": 11, "nodeType": "TIMELINE", "...": "...",
      "events": [ { "id": 1, "eventTime": "商周时期", "title": "...", "description": "..." } ]
    },
    {
      "id": 12, "nodeType": "QUOTE", "...": "...",
      "quoteText": "...", "quoteSource": "...", "inheritorName": "张三", "inheritorPhotoUrl": "/files/..."
    },
    {
      "id": 13, "nodeType": "PROCESS", "...": "...",
      "craft": { "id": 1, "name": "...", "scope": "..." },
      "steps": [ { "id": 3, "name": "制胎", "intro": "..." } ]
    },
    {
      "id": 14, "nodeType": "BRANCH", "content": "你想先看哪条路线？", "nextNodeId": null,
      "choices": [ { "id": 1, "label": "去制胎坊", "targetNodeId": 15 }, { "id": 2, "label": "去饰纹坊", "targetNodeId": 16 } ]
    }
  ],
  "relations": [ { "targetType": "artifact", "targetId": 5, "name": "汉代漆案" } ]
}
```

每个节点均带 `nextNodeId`（显式流向覆盖，null=按 sortOrder 的下一节点）与 `choices`（仅 BRANCH 非空）。接口**全量下发**节点——「重选」「浏览全部」需要未选分支的内容，前端本地按活跃路径裁剪渲染。

前端渲染规则：默认按活跃路径渲染（入口 → 沿所选分支 / 覆盖边 / sortOrder 默认链 → 收尾节点）；BRANCH 节点渲染为抉择卡片（引导文案 + 按钮组），未选择不渲染后续内容（强制选择）；提供「重选」与「浏览全部」（未走分支灰显）；TEXT 正文中的 `[[term:ID]]` 由前端解析为术语点击样式。实现见 `pages/chapter/chapter.vue`（分支叙事设计稿 §10）。

### 7.4 分支编排接口（已移除）

> 2026-11-29 更正：本节曾文档化的 3 个接口（`/admin/chapters/{id}/flow`、`/flow-layout`、`/nodes/{nodeId}/next`）**已随图可视化编排一起移除**，后端无对应端点，调用会 404。分支结构改由后台「编辑与节点」页的节点表单维护：流向（nextNodeId）与分支选项（choices）随节点全量保存（7.2）下发，payload 回传 `flowPos`/`nextNodeId` 防显式 set 清空。

发布校验规则（POST /publish 时硬阻断，400 文案）：BRANCH 选项 ≥2 且文案非空；选项/覆盖目标须为同章节点且 ≠ 自身；全图无环；入口可达全部节点（无孤岛）；收尾节点唯一。软提示仅日志：分支点 >2、嵌套深度 >2、引导文案为空。

## 8. 小程序端接口（/app，全部匿名，仅返回已发布内容）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /app/chapters | - | List\<Chapter\>（云展馆章节列表，按配置顺序；进度 N/M 按正章数计算，序章 chapterType=0 不计入分母） |
| GET | /app/chapters/{id} | - | AppChapterDetail（见 7.3） |
| GET | /app/artifacts | query：pageNum、pageSize、categoryId | PageResult\<Artifact\>（"最新添加"排序） |
| GET | /app/artifacts/{id} | - | Artifact（草稿/下架返回 404） |
| GET | /app/artifacts/categories | - | List\<ArtifactCategory\>（仅含实际有已发布藏品的类别） |
| GET | /app/crafts | - | List\<Craft\>（工艺总览，仅已发布） |
| GET | /app/crafts/{id} | - | `{ craft, steps: [{ id, name, intro, mediaUrl, sortOrder }], relatedArtifacts: [{ id, name, mainImageUrl }] }`（工序因器而异说明在 craft.scope） |
| GET | /app/inheritors | - | List\<Inheritor\>（姓名/照片/简介，仅已发布） |
| GET | /app/inheritors/{id} | - | `{ inheritor, works: [{ id, name, mainImageUrl }], crafts: [{ id, name }] }`（代表作品与擅长技艺，仅有效目标） |
| GET | /app/terms | query：ids=1,2,3 | List：`{ id, name, definition, source }`（仅已发布；正文 [[term:ID]] 标记解析后批量调用） |
| GET | /app/motifs | - | List：`{ id, name, imageUrl, culturalExplain, source }`（仅已发布；纹饰主题页，FR 补充） |
| POST | /app/feedback | body `{ anonymousId, content*, contact? }` | id（content 去空白后 10-1000 字，contact 选填 ≤100；FR-12 补充） |
| GET | /app/feedback | query：anonymousId | List：`{ id, content, contact, reply, status(0 待处理/1 已回复), createTime }`（该访客的反馈与回复，时间倒序） |

### 8.1 访客接口（/app/visitor，匿名；anonymousId = 前端本地生成并长期保存的 UUID）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /app/visitor/summary | query：anonymousId | `{ completedMain, totalMain, progressPercent, favoriteCount, lastRead }`；lastRead = `{ chapterId, chapterTitle, nodeId, nodeTitle, readTime }` 或 null（章节失效时，前端回云展馆） |
| GET | /app/visitor/progress | query：anonymousId | List：`{ chapterId, title, chapterType, completed, completeTime, lastNodeId, lastReadTime, choicePath }`（全部已发布章节，含序章已读标记；choicePath = 分支选择路径 JSON `[{"n":分支节点id,"c":选项id}]`，续读时还原，分支叙事 §10.3） |
| POST | /app/visitor/progress/read | body `{ anonymousId, chapterId, nodeId, choicePath? }` | -（浏览到节点时更新阅读位置，5.6；choicePath 可选，≤500 字符原样存储，前端写前端读） |
| POST | /app/visitor/progress/complete | body `{ anonymousId, chapterId }` | `{ firstTime, completedMain, totalMain, progressPercent }`（幂等；序章完成不计入进度分母；首次完成自动记录 complete_chapter 事件） |
| POST | /app/visitor/favorites | body `{ anonymousId, targetType: "artifact", targetId }` | -（幂等；P0 仅藏品） |
| DELETE | /app/visitor/favorites | query：anonymousId、targetType、targetId | - |
| GET | /app/visitor/favorites | query：anonymousId | List：`{ targetId, name, mainImageUrl, favoriteTime }`（已下架/删除藏品自动隐藏） |
| GET | /app/visitor/favorites/exists | query：anonymousId、targetType、targetId | Boolean（详情页收藏按钮状态） |
| POST | /app/visitor/history | body `{ anonymousId, targetType, targetId }` | -（P1 浏览记录；targetType=chapter/artifact/craft/inheritor；同一对象重复浏览只刷新时间） |
| GET | /app/visitor/history | query：anonymousId、limit（可选，默认 50，最大 100） | List：`{ targetType, targetId, title, subtitle, imageUrl, visitTime }`（按最近浏览倒序；失效/下架内容自动隐藏） |
| DELETE | /app/visitor/history | query：anonymousId | -（清空个人浏览记录，不影响行为统计） |
| POST | /app/visitor/behaviors | BehaviorReportRequest | Integer（实际记录条数） |

行为上报请求体：

```json
{
  "anonymousId": "uuid-本地生成-长期保存",
  "visitId": "uuid-每次冷启动重新生成",
  "events": [
    { "eventType": "enter_chapter", "chapterId": 1 },
    { "eventType": "view_node", "chapterId": 1, "nodeId": 10 },
    { "eventType": "click_relation", "chapterId": 1, "targetType": "artifact", "targetId": 5 },
    { "eventType": "back_main", "chapterId": 1 },
    { "eventType": "choose_branch", "chapterId": 1, "nodeId": 14, "targetType": "choice", "targetId": 2 }
  ]
}
```

前端调用时机（7.11 口径）：进入章节详情页报 `enter_chapter`；节点首次进入视口报 `view_node`（同会话同节点服务端自动去重）；点击关联卡报 `click_relation`（带 targetType/targetId）；点击回到主线报 `back_main`（chapterId = 来源章节）；**分支抉择点选按钮报 `choose_branch`**（nodeId=BRANCH 节点，targetType='choice'，targetId=选项 id——分支受欢迎统计的数据源，分支叙事 §10.4）。**完成章节不要上报**，由 complete 接口内部记录。事件可攒批合并上报以减少请求数；上报失败不要阻塞阅读，静默重试或丢弃即可。

## 9. 数据统计（/admin/stats，需登录）

| 方法 | 路径 | 响应 data |
| --- | --- | --- |
| GET | /admin/stats/overview | `{ publishedChapters, publishedArtifacts, draftArtifacts, publishedCrafts, publishedInheritors, visitorCount, todayEventCount }`（数据总览卡片） |
| GET | /admin/stats/chapters | List：`{ chapterId, title, enterCount, viewNodeCount, completeCount, backMainCount }` |
| GET | /admin/stats/relations | List：`{ chapterId, targetType, targetId, count }`（关联跳转 Top 50，按来源章节与目标内容统计） |
| GET | /admin/stats/branches | List：`{ chapterId, chapterTitle, nodeId, nodeTitle, choiceId, label, count }`（分支决策统计，choose_branch 聚合） |

## 10. 页面配置（page_config，ADM-12/13/14）

> 2026-11-29 落地（原「规划中」清单仅剩此一项，现已实现）。后台「页面配置」页维护首页品牌语/轮播与云展馆舞台标题；
> 发布后小程序按「接口配置优先、静态默认兜底」渲染。页面级发布与内容发布共用 publish_record
> （recordType=page、page_code=页面编码），版本按页面独立递增（7.15.7）；回滚 = 目标版本快照写回草稿并作为新版本发布。
> 字段白名单（7.13）：index = `brand{eyebrow,title,sub}` + `slides[{eyebrow,title,sub,cover,chapterId}]`（≤6，cover 需 /files/ 或 http(s)）；
> exhibition = `banner{eyebrow,title,sub}`；未知字段直接拒绝。

### 10.1 管理端（/admin/page-configs，需登录）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/page-configs | - | List：`{ pageCode, pageName, draftConfig, onlineConfig, onlineVersion, hasDraft }`（已知页面全部返回，未初始化给空草稿占位） |
| GET | /admin/page-configs/{pageCode} | - | 同上单条 |
| PUT | /admin/page-configs/{pageCode}/draft | body 页面配置 JSON（按白名单校验） | -（整体替换草稿） |
| POST | /admin/page-configs/{pageCode}/publish | body `{ "modifySummary": "..." }` | PublishRecord（recordType=page；草稿为空/校验失败拒绝） |
| GET | /admin/page-configs/{pageCode}/publish-records | - | List\<PublishRecord\>（该页面版本历史，snapshot 为发布时的线上配置） |
| POST | /admin/page-configs/{pageCode}/rollback | body `{ "targetVersion": 2, "modifySummary": "..." }` | PublishRecord（新版本号；目标版本须存在且发布成功） |

### 10.2 小程序端（/app/page-configs，匿名）

| 方法 | 路径 | 响应 data |
| --- | --- | --- |
| GET | /app/page-configs/{pageCode} | 已发布的配置 JSON；从未发布返回 `data=null`（前端走静态默认兜底） |

## 11. 术语与纹饰管理（term / motif）

### 11.1 术语（/admin/terms）

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | /admin/terms | query：pageNum、pageSize、keyword | 分页 |
| GET | /admin/terms/{id} | - | 编辑回显（任意状态） |
| POST | /admin/terms | `{ name*, definition, source }` | 新建为草稿 |
| PUT | /admin/terms/{id} | 同上 | 编辑 |
| DELETE | /admin/terms/{id} | - | 删除（级联清理 content_relation） |
| POST | /admin/terms/{id}/audit | `{ "pass": true }` | 简单自审（D-20） |
| POST | /admin/terms/{id}/publish | `{ "modifySummary": "..." }` | 发布（名称/释义/审核通过，5.2） |
| POST | /admin/terms/{id}/off-shelf | - | 下架 |

### 11.2 纹饰（/admin/motifs）

| 方法 | 路径 | 请求 | 说明 |
| --- | --- | --- | --- |
| GET | /admin/motifs | query：pageNum、pageSize、keyword | 分页 |
| GET | /admin/motifs/{id} | - | 编辑回显（任意状态） |
| POST | /admin/motifs | `{ name*, imageUrl, culturalExplain, source }` | 新建为草稿 |
| PUT | /admin/motifs/{id} | 同上 | 编辑 |
| DELETE | /admin/motifs/{id} | - | 删除（级联清理 content_relation） |
| POST | /admin/motifs/{id}/publish | `{ "modifySummary": "..." }` | 发布（名称/文化解释/来源，5.2） |
| POST | /admin/motifs/{id}/off-shelf | - | 下架（P0 在章节/藏品中引用展示，独立主题页 P1） |

### 11.3 内容关联查询（跨模块，/admin/relations）

| 方法 | 路径 | query | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/relations | sourceType、sourceId | List\<ContentRelation\>（某内容建立的关联，正向） |
| GET | /admin/relations/targets | targetType、targetId | List\<ContentRelation\>（某内容被哪些内容引用，反向） |

> 关联的建立走各内容模块的 PUT relations 接口（如 `PUT /admin/chapters/{id}/relations`）；本组接口供后台回显与反向引用查看（ADM-09）。

## 12. 联调注意事项

1. 默认管理员 `admin / admin123`（首次启动自动创建，见启动日志）。
2. 修改 `application.yml` 的数据库密码后需重启。
3. 本地演示环境不上线：小程序开发工具需开启"不校验合法域名"；正式上线前的域名/HTTPS/隐私指引清单见主文档 10.5。
4. 所有错误 `msg` 已按可直接展示的中文文案返回，前端 Toast 直接用即可。
5. 接口有增改时同步更新本文件；可用 `/v3/api-docs` 导出 JSON 生成最新版核对。

## 13. 意见反馈（FR-12 补充）

管理端（/admin/feedbacks，需登录）与小程序端（/app/feedback，匿名）见下；数据表 feedback（升级脚本 upgrade-20261121-feedback.sql，全新环境直接执行最新 init.sql）。

### 13.1 管理端（/admin/feedbacks）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/feedbacks | query：pageNum、pageSize、status（0 待处理/1 已回复）、keyword（内容模糊） | PageResult\<Feedback\>（待处理排前，其余按时间倒序） |
| POST | /admin/feedbacks/{id}/reply | body `{ "reply": "1-500 字回复" }` | -（回复后状态置为已回复，回复内容展示在小程序该访客的反馈记录中） |
| DELETE | /admin/feedbacks/{id} | - | -（物理删除） |

Feedback 字段：`id, anonymousId, contact, content, reply, status, createTime, updateTime`。

### 13.2 小程序端（/app/feedback）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| POST | /app/feedback | body `{ anonymousId*, content*（10-1000 字）, contact?（≤100 选填） }` | id |
| GET | /app/feedback | query：anonymousId | List：`{ id, content, contact, reply, status, createTime }`（该访客的反馈与回复，时间倒序；不返回 anonymousId） |

页面：小程序「我的 → 意见反馈」（表单 + 我的反馈列表），后台「意见反馈」菜单分页处理。

## 14. 文创商品（FR-13 / ADM-15）

数据表 `product_category`（类别字典）与 `cultural_product`（商品）；升级脚本 `upgrade-20261126-cultural-product.sql`，全新环境直接执行最新 `init.sql`。商品只承载图文展示与购买引导，不含库存、订单、支付、物流与售后。

### 14.1 小程序端（/app/products，匿名，仅已发布）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /app/products | query：pageNum（默认 1）、pageSize（默认 10）、categoryId（选填） | PageResult\<CulturalProduct\>，只返回列表字段（id/categoryId/name/brief/mainImageUrl/displayPrice/sortOrder），按 sortOrder 升序、创建时间倒序 |
| GET | /app/products/{id} | - | `{ product: AppProductView, relations: RelationCard[] }`；商品不存在或已下架返回 code=404 |
| GET | /app/products/categories | - | List\<ProductCategory\>，只含实际存在已发布商品的类别 |

AppProductView：`id, categoryId, categoryName, name, brief, description, mainImageUrl, images（string[]）, displayPrice, purchaseUrl, contact, imageAuthNote, sortOrder`。
RelationCard：`targetType（chapter / craft / artifact）, targetId, name, image`，仅返回目标已发布的关联。

### 14.2 管理端（/admin/products，需登录）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/products | query：pageNum、pageSize、categoryId、name、status（0 草稿/1 已发布/2 已下架） | PageResult\<CulturalProduct\> |
| GET | /admin/products/{id} | - | `{ product, categoryName, images（string[]）, relations }` |
| POST | /admin/products | body ProductSaveRequest | id（新建为草稿） |
| PUT | /admin/products/{id} | body ProductSaveRequest | id |
| PUT | /admin/products/{id}/relations | body `{ "targets": [{ "targetType": "artifact", "targetId": 1 }] }` | -（可关联藏品/工艺/章节，选填） |
| POST | /admin/products/{id}/publish | body `{ "modifySummary": "本次修改说明" }` | PublishRecord（记录类型 content、对象类型 product） |
| POST | /admin/products/{id}/off-shelf | - | - |
| DELETE | /admin/products/{id} | - | -（逻辑删除，级联清理商品关联） |
| GET | /admin/products/{id}/publish-records | - | List\<PublishRecord\> |
| GET | /admin/products/publish-records | query：pageNum、pageSize、objectType、keyword | PageResult\<PublishRecord\> |

ProductSaveRequest：`categoryId*, name*, brief, description, mainImageUrl*, images（string[]）, displayPrice, purchaseUrl, contact, imageAuthNote*, sortOrder`。
`images` 在库中以逗号分隔保存，接口出入参均为数组。

### 14.3 发布校验

名称、类别、主图、图片来源与授权说明必填；`brief` 与 `description` 至少一个非空；`purchaseUrl` 与 `contact` 至少一个非空；配置了 `purchaseUrl` 时必须以 `http://` 或 `https://` 开头。

草稿阶段主图与来源授权可以为空，便于先存草稿、后补资料；发布时仍会校验这两项必填（5.2）。

### 14.4 类别字典（/admin/product-categories，需登录）

| 方法 | 路径 | 请求 | 响应 data |
| --- | --- | --- | --- |
| GET | /admin/product-categories | - | List\<ProductCategory\> |
| POST | /admin/product-categories | body `{ "name": "类别名", "sortOrder": 10（选填） }` | id |
| PUT | /admin/product-categories/{id} | body `{ "name": "新名称", "sortOrder": 10（选填） }` | -（名称不可重复） |
| DELETE | /admin/product-categories/{id} | - | -（仍有商品使用时拒绝，提示先调整商品类别） |

初始类别：漆器摆件、文房用具、首饰配饰、日用器皿。
