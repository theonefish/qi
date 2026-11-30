<template>
  <div class="edit-page" v-if="chapter">
    <el-row :gutter="20">
      <!-- ============ 左栏：编辑区 ============ -->
      <el-col :span="15">
        <!-- 章节信息（nodeMode = chapter） -->
        <el-card shadow="never" class="block" v-if="nodeMode === 'chapter'">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>章节信息</span>
              <div style="display: flex; gap: 10px">
                <el-button size="small" @click="$router.push('/chapters')">返回列表</el-button>
                <el-button size="small" @click="recordsVisible = true">发布记录</el-button>
                <el-button size="small" type="info" plain @click="openRelations">关联管理</el-button>
                <el-button size="small" type="warning" @click="publishDialog = true">发布章节</el-button>
              </div>
            </div>
          </template>
          <el-form :model="chapterForm" :rules="chapterRules" ref="chapterFormRef" label-width="90px">
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="标题" prop="title">
                  <el-input v-model="chapterForm.title" maxlength="60" show-word-limit />
                </el-form-item>
                <el-form-item label="章节类型">
                  <el-radio-group v-model="chapterForm.chapterType">
                    <el-radio :value="0">序章</el-radio>
                    <el-radio :value="1">正章</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="排序值">
                  <el-input-number v-model="chapterForm.sortOrder" :min="1" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="封面图" prop="coverUrl">
                  <el-upload :action="uploadConfig.action" :headers="uploadConfig.headers()" :show-file-list="false"
                    accept="image/*" :before-upload="(f) => beforeImageUpload(f)" :on-success="onCoverSuccess">
                    <el-button size="small" type="primary" plain>上传封面</el-button>
                  </el-upload>
                  <el-image v-if="chapterForm.coverUrl" :src="fullUrl(chapterForm.coverUrl)" fit="cover"
                    style="width: 140px; height: 84px; margin-left: 12px; border-radius: 8px" />
                  <el-button v-if="chapterForm.coverUrl" link type="danger" style="margin-left: 8px"
                    @click="chapterForm.coverUrl = ''">移除封面</el-button>
                </el-form-item>
              </el-col>
            </el-row>
            <el-form-item label="副标题">
              <el-input v-model="chapterForm.subtitle" maxlength="60" />
            </el-form-item>
            <el-form-item label="摘要" prop="summary">
              <el-input v-model="chapterForm.summary" type="textarea" :rows="3" maxlength="300" show-word-limit />
            </el-form-item>
            <el-button type="primary" :loading="saving" @click="saveChapter">保存章节</el-button>
          </el-form>
        </el-card>

        <!-- 节点编辑器（nodeMode = node，内联而非弹窗，右侧预览实时联动） -->
        <el-card shadow="never" class="block" v-if="nodeMode === 'node'">
          <template #header>
            <div style="display: flex; justify-content: space-between; align-items: center">
              <span>{{ nodeForm.id ? '编辑节点' : '新增节点' }}（右侧预览实时更新）</span>
              <el-button size="small" @click="backToChapterMode">返回章节信息</el-button>
            </div>
          </template>
          <el-form :model="nodeForm" :rules="nodeRules" ref="nodeFormRef" label-width="100px">
            <el-form-item label="节点类型" prop="nodeType">
              <el-radio-group v-model="nodeForm.nodeType">
                <el-radio-button value="TEXT">图文</el-radio-button>
                <el-radio-button value="TIMELINE">时间轴</el-radio-button>
                <el-radio-button value="QUOTE">人物口述</el-radio-button>
                <el-radio-button value="PROCESS">工序步骤</el-radio-button>
                <el-radio-button value="BRANCH">分支抉择</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="节点标题" prop="title">
              <el-input v-model="nodeForm.title" maxlength="50" />
            </el-form-item>
            <el-form-item label="副标题">
              <el-input v-model="nodeForm.subtitle" placeholder="可选" />
            </el-form-item>

            <template v-if="nodeForm.nodeType === 'BRANCH'">
              <el-form-item label="引导文案">
                <el-input v-model="nodeForm.content" type="textarea" :rows="2"
                  placeholder="如：你想先看哪条路线？（小程序按钮卡片上方提示语）" />
              </el-form-item>
              <el-form-item label="选项">
                <div style="width: 100%">
                  <el-table :data="nodeForm.choices" size="small" class="choice-table">
                    <el-table-column label="按钮文案" min-width="150">
                      <template #default="{ row }">
                        <el-input v-model="row.label" maxlength="50" placeholder="如：去制胎坊" />
                      </template>
                    </el-table-column>
                    <el-table-column label="目标节点" min-width="200">
                      <template #default="{ row }">
                        <el-select v-model="row.targetNodeId" filterable placeholder="选择本章节节点"
                          style="width: 100%">
                          <el-option v-for="n in targetOptions" :key="n.id" :value="n.id"
                            :label="`#${n.sortOrder} ${n.title}（${typeLabel(n.nodeType)}）`" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="110">
                      <template #default="{ $index }">
                        <el-button link type="info" :disabled="$index === 0"
                          @click="moveChoice($index, -1)">上移</el-button>
                        <el-button link type="danger"
                          @click="nodeForm.choices.splice($index, 1)">删除</el-button>
                      </template>
                    </el-table-column>
                  </el-table>
                  <el-button size="small" class="choice-add" @click="addChoice">添加选项</el-button>
                  <div class="hint">每个选项即小程序上的一个按钮；至少两个选项才能发布</div>
                </div>
              </el-form-item>
            </template>

            <template v-if="nodeForm.nodeType === 'TEXT'">
              <el-form-item label="正文">
                <div class="editor-wrap">
                  <div class="editor-extra">
                    <el-button size="small" type="primary" plain @click="openTermPicker">标记术语</el-button>
                    <el-button size="small" plain @click="openMediaPicker">从媒体库插入图片</el-button>
                    <span class="hint">选中正文里的词再点「标记术语」可直接替换；图片可拖入或 Ctrl+V 粘贴</span>
                  </div>
                  <div class="editor-shell" @click="onEditorAreaClick">
                    <Toolbar class="editor-toolbar" :editor="editorRef" :default-config="toolbarConfig" />
                    <Editor class="editor-content" style="height: 460px; overflow-y: hidden;"
                      v-model="valueHtml" :default-config="editorConfig" @on-created="onEditorCreated" />
                  </div>
                </div>
              </el-form-item>
            </template>

            <template v-if="nodeForm.nodeType === 'TIMELINE'">
              <el-form-item label="历史事件" prop="eventIds">
                <el-select v-model="nodeForm.eventIds" multiple filterable
                  placeholder="选择已发布的历史事件（按选择顺序展示）" style="width: 100%">
                  <el-option v-for="e in events" :key="e.id" :label="e.eventTime + ' · ' + e.title" :value="e.id" />
                </el-select>
              </el-form-item>
            </template>

            <template v-if="nodeForm.nodeType === 'QUOTE'">
              <el-form-item label="传承人" prop="inheritorId">
                <el-select v-model="nodeForm.inheritorId" filterable placeholder="选择传承人" style="width: 100%">
                  <el-option v-for="p in inheritors" :key="p.id" :label="p.name" :value="p.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="口述文本" prop="quoteText">
                <el-input v-model="nodeForm.quoteText" type="textarea" :rows="4"
                  placeholder="必须是经核实并取得使用依据的真实口述，不得编造（C.6）" />
              </el-form-item>
              <el-form-item label="口述来源">
                <el-input v-model="nodeForm.quoteSource" />
              </el-form-item>
              <el-form-item label="授权说明">
                <el-input v-model="nodeForm.authorizationNote" />
              </el-form-item>
            </template>

            <template v-if="nodeForm.nodeType === 'PROCESS'">
              <el-form-item label="关联工艺" prop="craftId">
                <el-select v-model="nodeForm.craftId" filterable placeholder="选择已发布工艺" style="width: 100%"
                  @change="loadSteps">
                  <el-option v-for="c in crafts" :key="c.id" :label="c.name" :value="c.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="引用工序">
                <el-select v-model="nodeForm.craftStepIds" multiple placeholder="不选 = 展示整工艺概览"
                  style="width: 100%">
                  <el-option v-for="s in craftSteps" :key="s.id" :label="s.name" :value="s.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="适用范围" prop="content">
                <el-input v-model="nodeForm.content" type="textarea" :rows="3"
                  placeholder="发布必填：说明该工序对应的工艺与器物（6.13）" />
              </el-form-item>
              <el-form-item label="配图">
                <el-upload :action="uploadConfig.action" :headers="uploadConfig.headers()" :show-file-list="false"
                  accept="image/*" :on-success="onNodeImageSuccess">
                  <el-button size="small" type="primary" plain>上传配图</el-button>
                </el-upload>
                <div v-if="nodeForm.media.length" class="node-media-list">
                  <div v-for="(m, i) in nodeForm.media" :key="`${m.mediaId}-${i}`" class="node-media-item">
                    <el-image v-if="m.url" :src="fullUrl(m.url)" fit="cover" class="node-media-thumb" />
                    <span v-else class="node-media-missing">媒体 #{{ m.mediaId }}</span>
                    <el-input v-model="m.caption" size="small" placeholder="图片说明（C.7）" class="node-media-caption" />
                    <el-button link type="danger" size="small" @click="removeNodeMedia(i)">移除</el-button>
                  </div>
                </div>
              </el-form-item>
            </template>

            <el-form-item label="流向目标" v-if="nodeForm.nodeType !== 'BRANCH'">
              <el-select v-model="nodeForm.nextNodeId" clearable filterable
                placeholder="默认：按节点顺序自动连到下一个" style="width: 100%">
                <el-option v-for="n in targetOptions" :key="n.id" :value="n.id"
                  :label="`#${n.sortOrder} ${n.title}（${typeLabel(n.nodeType)}）`" />
              </el-select>
              <div class="hint">留空即按列表顺序串成主线；指定后该节点会跳过顺序链直接指向目标</div>
            </el-form-item>

            <el-form-item label="资料来源">
              <el-input v-model="nodeForm.source" />
            </el-form-item>
          </el-form>
          <el-button type="primary" :loading="saving" @click="saveNode">保存节点</el-button>
          <el-button @click="backToChapterMode">取消</el-button>
        </el-card>

        <!-- 剧情结构（主线 + 分支缩进） -->
        <el-card shadow="never" class="block" v-if="nodeMode === 'chapter'">
          <template #header>
            <div class="st-head">
              <span>剧情结构（{{ nodes.length }} 个节点）</span>
              <div>
                <el-button size="small" type="warning" plain @click="openBranchWizard">添加分支</el-button>
                <el-button size="small" type="danger" plain @click="openNodeDialog(null)">新增节点</el-button>
              </div>
            </div>
          </template>

          <el-alert v-if="storyIssues.length" type="warning" :closable="false" show-icon class="st-alert">
            <div v-for="(msg, i) in storyIssues" :key="i">{{ msg }}</div>
          </el-alert>

          <div class="story-tree">
            <div v-for="row in storyRows" :key="row.key" class="st-row" :class="'st-d' + row.depth">
              <template v-if="row.type === 'node'">
                <span class="st-seq">{{ row.node.sortOrder }}</span>
                <el-tag size="small" :type="row.node.nodeType === 'BRANCH' ? 'warning' : 'info'">
                  {{ typeLabel(row.node.nodeType) }}
                </el-tag>
                <span class="st-title">{{ row.node.title }}</span>
                <span class="st-ops">
                  <el-button link type="primary" @click="openNodeDialog(row.node)">编辑</el-button>
                  <template v-if="row.depth === 0">
                    <el-button link type="info" @click="moveNode(row.node, 'up')">上移</el-button>
                    <el-button link type="info" @click="moveNode(row.node, 'down')">下移</el-button>
                  </template>
                  <el-button link type="danger" @click="removeNode(row.node)">删除</el-button>
                </span>
              </template>
              <template v-else-if="row.type === 'choice'">
                <span class="st-choice">▸ 选项「{{ row.label }}」</span>
                <span class="st-arrow" v-if="row.target">→ #{{ row.target.sortOrder }} {{ row.target.title }}</span>
                <span class="st-arrow missing" v-else>→ 目标节点已不存在</span>
              </template>
              <template v-else>
                <span class="st-empty">这个分支还没有选项，点分支卡片的「编辑」添加</span>
              </template>
            </div>
            <div v-if="!storyRows.length" class="st-empty-all">还没有叙事节点，先点「新增节点」</div>
          </div>
        </el-card>
      </el-col>

      <!-- ============ 右栏：小程序实时预览 ============ -->
      <el-col :span="9">
        <PhonePreview>
                <!-- 主视觉 -->
                <div class="pv-hero">
                  <img v-if="chapterForm.coverUrl" :src="fullUrl(chapterForm.coverUrl)" class="pv-hero-img" />
                  <div class="pv-hero-fallback" v-else><span class="pv-hero-no">{{ pad(chapterForm.sortOrder) }}</span></div>
                  <div class="pv-hero-copy">
                    <span class="pv-chapter-no">CHAPTER {{ pad(chapterForm.sortOrder) }}</span>
                    <span class="pv-hero-title">{{ chapterForm.title || '章节标题' }}</span>
                    <span class="pv-hero-sub">{{ chapterForm.subtitle || '' }}</span>
                  </div>
                </div>
                <!-- 摘要 -->
                <div class="pv-intro" v-if="chapterForm.summary">
                  <span class="pv-kicker">THE STORY BEGINS</span>
                  <p class="pv-intro-text">{{ chapterForm.summary }}</p>
                </div>
                <!-- 节点 -->
                <div class="pv-section" v-for="(n, idx) in previewNodes" :key="n.id"
                  :class="{ 'pv-editing': editingKey === String(n.id) }">
                  <div class="pv-sec-head">
                    <span class="pv-sec-index">{{ pad(idx + 1) }}</span>
                    <span class="pv-sec-title">{{ n.title || '未命名节点' }}</span>
                    <span class="pv-sec-type">{{ typeLabel(n.nodeType) }}</span>
                  </div>

                  <template v-if="n.nodeType === 'TEXT'">
                    <div class="pv-rich" v-html="n.previewHtml || previewHtmlOf(n)"></div>
                  </template>

                  <template v-else-if="n.nodeType === 'TIMELINE'">
                    <div class="pv-timeline">
                      <div class="pv-tl-item" v-for="ev in nodeEvents(n)" :key="ev.id">
                        <span class="pv-tl-time">{{ ev.eventTime }}</span>
                        <span class="pv-tl-title">{{ ev.title }}</span>
                        <p class="pv-tl-desc" v-if="ev.description" v-html="ev.description"></p>
                      </div>
                    </div>
                  </template>

                  <template v-else-if="n.nodeType === 'QUOTE'">
                    <div class="pv-quote">
                      <span class="pv-quote-mark">“</span>
                      <p class="pv-quote-text">{{ nodeQuote(n).quoteText || '口述文本…' }}</p>
                      <div class="pv-quote-person">
                        <span class="pv-avatar">{{ (nodeQuote(n).inheritorName || '匠').slice(0, 1) }}</span>
                        <span class="pv-q-name">{{ nodeQuote(n).inheritorName || '传承人' }}</span>
                      </div>
                    </div>
                  </template>

                  <template v-else-if="n.nodeType === 'BRANCH'">
                    <div class="pv-branch">
                      <p class="pv-branch-q">{{ n.content || '分支引导文案…' }}</p>
                      <div class="pv-branch-btn">选项按钮 · 以小程序实际体验为准</div>
                    </div>
                  </template>

                  <template v-else-if="n.nodeType === 'PROCESS'">
                    <div class="pv-step" v-for="(s, si) in nodeSteps(n)" :key="s.id || si">
                      <span class="pv-step-no">{{ stepLabel(si) }}</span>
                      <span class="pv-step-name">{{ s.name }}</span>
                    </div>
                    <div class="pv-note" v-if="n.content">
                      <b>适用范围：</b>{{ n.content }}
                    </div>
                  </template>
                </div>

                <!-- 关联卡 -->
                <div class="pv-section" v-if="relationDraft.length">
                  <div class="pv-sec-head"><span class="pv-sec-title">相关内容</span></div>
                  <div class="pv-relation" v-for="r in relationDraft" :key="r.targetType + r.targetId">
                    <span class="pv-rel-thumb">{{ relationLabel(r.targetType).slice(0, 1) }}</span>
                    <span class="pv-rel-name">{{ relationLabel(r.targetType) }} #{{ r.targetId }}</span>
                  </div>
                </div>

                <!-- 章节结尾 -->
                <div class="pv-finish">
                  <div class="pv-finish-mark">✓</div>
                  <p class="pv-finish-title">阅读到这里，为本章画上句号</p>
                  <div class="pv-complete-btn">完成本章</div>
                </div>
        </PhonePreview>
      </el-col>
    </el-row>

    <!-- 关联管理 -->
    <el-dialog v-model="relationsVisible" title="关联管理（章节 → 藏品/工艺/传承人）" width="560px">
      <el-table :data="relationDraft" size="small" max-height="240">
        <el-table-column label="目标类型" width="120">
          <template #default="{ row }">{{ relationLabel(row.targetType) }}</template>
        </el-table-column>
        <el-table-column label="目标" min-width="180">
          <template #default="{ row }">{{ relationTargetName(row.targetType, row.targetId) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ $index }">
            <el-button link type="danger" @click="relationDraft.splice($index, 1)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="display: flex; gap: 10px; margin-top: 14px">
        <el-select v-model="newRelation.targetType" style="width: 130px" placeholder="目标类型"
          @change="newRelation.targetId = null">
          <el-option label="藏品" value="artifact" />
          <el-option label="工艺" value="craft" />
          <el-option label="传承人" value="inheritor" />
        </el-select>
        <el-select v-model="newRelation.targetId" filterable placeholder="选择目标" style="width: 240px">
          <el-option v-for="opt in relationTargetOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <el-button @click="addChapterRelation">添加</el-button>
      </div>
      <template #footer>
        <el-button @click="relationsVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveRelations">保存关联</el-button>
      </template>
    </el-dialog>

    <!-- 添加分支向导 -->
    <el-dialog v-model="branchVisible" title="添加分支剧情" width="640px">
      <el-form label-width="92px">
        <el-form-item label="分叉位置">
          <el-select v-model="branchForm.anchorId" clearable filterable placeholder="章节开头（不选即从头分叉）"
            style="width: 100%">
            <el-option v-for="n in nodes" :key="n.id" :value="n.id"
              :label="`#${n.sortOrder} ${n.title}（${typeLabel(n.nodeType)}）`" />
          </el-select>
          <div class="hint">选一个节点，表示这段之后开始分叉；系统会自动把该节点接到分支点上</div>
        </el-form-item>
        <el-form-item label="分支标题">
          <el-input v-model="branchForm.title" maxlength="50" placeholder="如：你的参观路线" />
        </el-form-item>
        <el-form-item label="引导文案">
          <el-input v-model="branchForm.content" type="textarea" :rows="2"
            placeholder="如：你想先看哪条路线？（小程序按钮上方的提示语）" />
        </el-form-item>
        <el-form-item label="汇合点">
          <el-select v-model="branchForm.mergeNodeId" clearable filterable
            placeholder="不自动汇合（各路线自行结束）" style="width: 100%">
            <el-option v-for="n in branchMergeOptions" :key="n.id" :value="n.id"
              :label="`#${n.sortOrder} ${n.title}（${typeLabel(n.nodeType)}）`" />
          </el-select>
          <div class="hint">选一个节点，系统会把每条路线的末尾节点自动接到它上面，形成「殊途同归」</div>
        </el-form-item>
        <el-form-item label="分支选项">
          <div style="width: 100%">
            <div v-for="(c, i) in branchForm.choices" :key="i" class="wz-choice">
              <el-input v-model="c.label" maxlength="50" placeholder="按钮文案，如：去制胎坊" style="width: 210px" />
              <el-select v-model="c.targetNodeId" filterable placeholder="点击后进入的节点" style="width: 240px">
                <el-option v-for="n in branchTargetOptions" :key="n.id" :value="n.id"
                  :label="`#${n.sortOrder} ${n.title}（${typeLabel(n.nodeType)}）`" />
              </el-select>
              <el-button link type="danger" :disabled="branchForm.choices.length <= 2"
                @click="branchForm.choices.splice(i, 1)">删除</el-button>
            </div>
            <el-button size="small" @click="addBranchChoice">添加选项</el-button>
            <div class="hint">每个选项就是小程序上的一个按钮，至少两个</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="branchVisible = false">取消</el-button>
        <el-button type="primary" :loading="branchSaving" @click="submitBranch">创建分支</el-button>
      </template>
    </el-dialog>

    <!-- 术语插入：搜索 + 释义预览，选中正文词语可直接替换 -->
    <TermPickerDialog v-model="termPickerVisible" :selection-text="selectedText" @pick="applyTerm" />

    <!-- 点击正文中的图片：调整宽度、对齐与说明 -->
    <el-dialog v-model="imgEditorVisible" title="调整图片" width="480px">
      <el-form label-width="76px">
        <el-form-item label="宽度">
          <el-slider v-model="imgForm.width" :min="20" :max="100" :step="5" show-input
            :show-input-controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="对齐">
          <el-radio-group v-model="imgForm.align">
            <el-radio-button value="left">左</el-radio-button>
            <el-radio-button value="center">中</el-radio-button>
            <el-radio-button value="right">右</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="说明文字">
          <el-input v-model="imgForm.alt" maxlength="80" placeholder="图片替代文字，可留空" />
        </el-form-item>
      </el-form>
      <div class="img-preview-box">
        <span class="img-preview-tip">效果预览</span>
        <img :src="currentImgSrc" alt="" :style="{ width: imgForm.width + '%' }" />
      </div>
      <template #footer>
        <el-button type="danger" plain @click="removeCurrentImg">删除图片</el-button>
        <el-button @click="imgEditorVisible = false">取消</el-button>
        <el-button type="primary" @click="applyImgEdit">应用</el-button>
      </template>
    </el-dialog>

    <!-- 从媒体库选择图片插入正文 -->
    <el-dialog v-model="mediaPickVisible" title="从媒体库选择图片" width="760px">
      <div v-if="mediaList.length" class="mp-grid">
        <div v-for="m in mediaList" :key="m.id" class="mp-item" @click="insertMedia(m)">
          <img :src="fullUrl(m.url)" alt="" />
          <span class="mp-name">{{ m.name }}</span>
        </div>
      </div>
      <el-empty v-else description="媒体库暂无图片，请先在「媒体资源」上传" />
      <template #footer>
        <el-button @click="mediaPickVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 发布 -->
    <el-dialog v-model="publishDialog" title="发布章节" width="480px">
      <el-input v-model="publishSummary" type="textarea" :rows="3" placeholder="修改内容说明（必填）" />
      <template #footer>
        <el-button @click="publishDialog = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="doPublish">确认发布</el-button>
      </template>
    </el-dialog>

    <!-- 发布记录 -->
    <el-dialog v-model="recordsVisible" title="发布记录（仅查看）" width="720px">
      <el-table :data="records" size="small" max-height="360">
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="modifySummary" label="修改内容" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">{{ recordStatus(row.publishStatus) }}</template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作管理员" width="110" />
        <el-table-column label="发布时间" width="160">
          <template #default="{ row }">{{ (row.publishTime || '').replace('T', ' ').slice(0, 19) }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
  import { computed, onMounted, onBeforeUnmount, reactive, ref, shallowRef } from 'vue'
  import { useRoute, useRouter } from 'vue-router'
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { Editor, Toolbar } from '@wangeditor/editor-for-vue'
  import '@wangeditor/editor/dist/css/style.css'
  import { artifactApi, chapterApi, nodeApi, craftApi, inheritorApi, eventApi, termApi, mediaApi, uploadConfig } from '../api'
  import { fullUrl } from '../api/http'
  import { splitRichByTerms } from '../utils/preview-shared.js'
  import { beforeImageUpload, safeValidate } from '../utils/form-shared'
  import { useUnsavedGuard } from '../composables/use-unsaved-guard'
  import PhonePreview from '../components/PhonePreview.vue'
  import TermPickerDialog from '../components/TermPickerDialog.vue'

  const route = useRoute()
  const router = useRouter()
  const chapterId = Number(route.params.id)

  const chapter = ref(null)
  const chapterForm = reactive({ id: null, title: '', subtitle: '', coverUrl: '', summary: '', chapterType: 1, sortOrder: null })
  const chapterFormRef = ref()
  // 与列表新建弹窗口径一致（7.2）：标题/摘要必填，发布条件里也含这两项
  const chapterRules = {
    title: [{ required: true, message: '标题必填', trigger: 'blur' }],
    summary: [{ required: true, message: '摘要必填（发布条件）', trigger: 'blur' }]
  }
  const nodes = ref([])
  // 必须是响应式对象：剧情树与预览都从这里读节点详情（含分支选项），
  // 普通对象在异步回填后不会触发视图更新
  const nodeDetails = reactive({})
  const saving = ref(false)
  const publishing = ref(false)

  // 未保存守卫：只看章节信息表单（节点是「保存节点」即时落库的）；
  // 节点编辑中断在 backToChapterMode 里用快照比对另行提示
  const { markClean: markChapterClean } = useUnsavedGuard(chapterForm)

  const nodeMode = ref('chapter')
  const nodeForm = reactive({
    id: null, nodeType: 'TEXT', title: '', subtitle: '', content: '', source: '',
    media: [], eventIds: [], inheritorId: null, quoteText: '', quoteSource: '',
    authorizationNote: '', craftId: null, craftStepIds: [],
    // 结构字段：后端 update 为显式 set，不回传会被清空，编辑前必须先记下原值
    nextNodeId: null, flowPos: null,
    // 分支选项（BRANCH 专用），由节点表单直接维护
    choices: []
  })

  /** 节点表单实例：saveNode 里要用它触发校验，模板 ref="nodeFormRef" 必须对应声明 */
  const nodeFormRef = ref(null)

  /** 选项是否已成功回显：未回显时不提交 choices，避免把已有选项误清空 */
  let choicesLoaded = false

  /** 节点表单回填后的快照：backToChapterMode 据此判断是否有未保存修改 */
  let nodeFormSnapshot = ''

  /** 流向/选项可选的目标节点：本章节节点，排除自身 */
  const targetOptions = computed(() => nodes.value.filter((n) => n.id !== nodeForm.id))

  // ---------------- 剧情结构（主线 + 分支缩进展示） ----------------

  /** 取某节点的选项（来自节点详情缓存） */
  function choicesOf(nodeId) {
    const d = nodeDetails[nodeId]
    return (d && d.choices) || []
  }

  /** 有效后继：显式流向优先，否则按排序链的下一个（与发布校验口径一致） */
  function effectiveNextOf(sorted) {
    const map = {}
    sorted.forEach((n, i) => {
      map[n.id] = n.nextNodeId != null ? n.nextNodeId : (sorted[i + 1] ? sorted[i + 1].id : null)
    })
    return map
  }

  /**
   * 剧情树行数据：主线顺序展示，分支点展开为「选项 → 该路节点」。
   * 沿选项路径收集节点时，遇到汇合点（入度≥2）或已展示节点就停止，避免重复展开。
   */
  const storyRows = computed(() => {
    const sorted = [...nodes.value].sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
    if (!sorted.length) return []
    const byId = Object.fromEntries(sorted.map((n) => [n.id, n]))
    const next = effectiveNextOf(sorted)

    // 入度：用于识别汇合点
    const inDeg = {}
    sorted.forEach((n) => {
      if (n.nodeType !== 'BRANCH' && next[n.id] != null) inDeg[next[n.id]] = (inDeg[next[n.id]] || 0) + 1
    })
    sorted.forEach((n) => {
      choicesOf(n.id).forEach((c) => {
        inDeg[c.targetNodeId] = (inDeg[c.targetNodeId] || 0) + 1
      })
    })

    const rows = []
    const consumed = new Set()

    /** 从某条选项的目标出发，沿链收集节点，遇到汇合点/已展示/成环即停 */
    function collectPath(startId) {
      const path = []
      const seen = new Set()
      let cur = startId
      while (cur != null && byId[cur] && !seen.has(cur)) {
        seen.add(cur)
        // 起点自身无论入度多少都要显示；后续遇到汇合点交给主循环
        if (path.length > 0 && (inDeg[cur] || 0) >= 2) break
        if (consumed.has(cur)) break
        const node = byId[cur]
        consumed.add(cur)
        path.push(node)
        if (node.nodeType === 'BRANCH') break // 嵌套分支暂不展开
        cur = next[cur]
      }
      return path
    }

    sorted.forEach((n) => {
      if (consumed.has(n.id)) return
      if (n.nodeType === 'BRANCH') {
        consumed.add(n.id)
        rows.push({ key: 'n' + n.id, type: 'node', node: n, depth: 0 })
        const choices = choicesOf(n.id)
        if (!choices.length) {
          rows.push({ key: 'e' + n.id, type: 'empty', depth: 1 })
        }
        choices.forEach((c, idx) => {
          const target = byId[c.targetNodeId]
          rows.push({ key: `c${n.id}-${idx}`, type: 'choice', label: c.label, target, depth: 1 })
          collectPath(c.targetNodeId).forEach((p) => {
            rows.push({ key: `p${n.id}-${idx}-${p.id}`, type: 'node', node: p, depth: 2 })
          })
        })
      } else {
        consumed.add(n.id)
        rows.push({ key: 'n' + n.id, type: 'node', node: n, depth: 0 })
      }
    })
    return rows
  })

  /** 结构提示：只报能直接定位、能当场修的问题 */
  const storyIssues = computed(() => {
    const list = []
    nodes.value.forEach((n) => {
      if (n.nodeType !== 'BRANCH') return
      const cs = choicesOf(n.id)
      if (cs.length < 2) list.push(`分支「${n.title}」只有 ${cs.length} 个选项，发布至少需要 2 个`)
      const seen = new Set()
      cs.forEach((c) => {
        if (c.targetNodeId === n.id) list.push(`分支「${n.title}」有选项指向分支自身，请改为其他节点`)
        if (seen.has(c.targetNodeId)) list.push(`分支「${n.title}」有多个选项指向同一节点，请合并`)
        seen.add(c.targetNodeId)
      })
    })
    // 环检测：从每个非分支节点沿有效后继走，出现重复节点即成环（默认链 + 覆盖边）
    // 有效后继与剧情树用同一套算法（effectiveNextOf），避免两处口径不一致
    const sortedNodes = [...nodes.value].sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id)
    const nextMap = effectiveNextOf(sortedNodes)
    const guardWalk = new Set()
    nodes.value.forEach((start) => {
      if (start.nodeType === 'BRANCH' || guardWalk.has(start.id)) return
      const seen = new Set()
      let cur = start
      while (cur && !seen.has(cur.id)) {
        seen.add(cur.id)
        if (cur.nodeType === 'BRANCH') return // 分支点交给选项逻辑判断
        const nextId = nextMap[cur.id]
        if (nextId == null) return
        cur = nodes.value.find((x) => x.id === nextId)
      }
      if (cur && seen.has(cur.id)) {
        guardWalk.add(start.id)
        list.push(`节点「${start.title}」所在的流向链出现环，请检查流向目标设置`)
      }
    })
    return list
  })

  // ---------------- 添加分支向导 ----------------

  const branchVisible = ref(false)
  const branchSaving = ref(false)
  const branchForm = reactive({ anchorId: null, title: '分支抉择', content: '', mergeNodeId: null, choices: [] })
  /** 选项可选目标：本章节节点，排除自身/分支锚点（不能指向自己）与汇合点≠锚点的情况 */
  const branchTargetOptions = computed(() => nodes.value.filter((n) => n.id !== nodeForm.id))
  // 汇合点不能与分叉位置相同，直接排除，少一次试错
  const branchMergeOptions = computed(() => nodes.value.filter((n) => n.id !== branchForm.anchorId))

  function openBranchWizard() {
    const last = nodes.value[nodes.value.length - 1]
    branchForm.anchorId = last ? last.id : null
    branchForm.title = '分支抉择'
    branchForm.content = ''
    branchForm.mergeNodeId = null
    branchForm.choices = [
      { label: '', targetNodeId: null },
      { label: '', targetNodeId: null }
    ]
    branchVisible.value = true
  }

  function addBranchChoice() {
    branchForm.choices.push({ label: '', targetNodeId: null })
  }

  /**
   * 提交一键创建分支：服务端单事务完成建节点、建选项、接前序、自动汇合。
   * 前端不再分多步调用，避免中途失败留下半成品。
   */
  async function submitBranch() {
    if (!branchForm.title.trim()) {
      ElMessage.warning('请填写分支标题')
      return
    }
    const valid = branchForm.choices.filter((c) => c.label && c.targetNodeId)
    if (valid.length < 2) {
      ElMessage.warning('至少需要两个填好文案和目标节点的选项')
      return
    }
    if (new Set(valid.map((c) => c.targetNodeId)).size !== valid.length) {
      ElMessage.warning('多个选项指向同一节点，请合并')
      return
    }
    branchSaving.value = true
    try {
      await chapterApi.createBranch(chapterId, {
        anchorNodeId: branchForm.anchorId || null,
        title: branchForm.title.trim(),
        content: branchForm.content,
        mergeNodeId: branchForm.mergeNodeId || null,
        choices: valid.map((c) => ({ label: c.label, targetNodeId: c.targetNodeId }))
      })
      ElMessage.success(branchForm.mergeNodeId
        ? '分支已创建，各路线末端已汇合到指定节点'
        : '分支已创建，可在剧情树里继续完善各条路线')
      branchVisible.value = false
      await load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      branchSaving.value = false
    }
  }

  const editorRef = shallowRef()
  const valueHtml = ref('<p><br></p>')
  const toolbarConfig = { excludeKeys: ['group-video', 'insertVideo', 'uploadVideo'] }
  const editorConfig = {
    placeholder: '开始编写正文：直接输入文字，工具栏可加粗、插图……',
    MENU_CONF: {
      uploadImage: {
        server: uploadConfig.action,
        fieldName: 'file',
        headers: uploadConfig.headers(),
        // 限制类型与体积，避免选错文件后上传失败却不说明原因
        allowedFileTypes: ['image/*'],
        maxFileSize: 10 * 1024 * 1024,
        onError(file, err, res) {
          ElMessage.error((res && res.msg) || `图片「${file.name}」上传失败`)
        },
        customInsert(res, insertFn) {
          if (res && res.code === 0 && res.data && res.data.url) {
            insertFn(fullUrl(res.data.url), '', '')
          } else {
            ElMessage.error((res && res.msg) || '图片上传失败')
          }
        }
      }
    }
  }
  function onEditorCreated(editor) {
    editorRef.value = editor
  }
  onBeforeUnmount(() => {
    const editor = editorRef.value
    if (editor) editor.destroy()
  })

  // 术语名称字典：右侧小程序预览需要把 [[term:ID]] 显示成术语名
  const termsForInsert = ref([])
  const mediaMap = {}

  const events = ref([])
  const inheritors = ref([])
  const crafts = ref([])
  const craftSteps = ref([])
  const relationArtifacts = ref([])

  const relationsVisible = ref(false)
  const relationDraft = ref([])
  const newRelation = reactive({ targetType: 'artifact', targetId: null })
  const recordsVisible = ref(false)
  const records = ref([])
  const publishDialog = ref(false)
  const publishSummary = ref('')

  /** 关联目标下拉数据源：按所选类型取对应列表（替代手填数字 ID） */
  const relationTargetOptions = computed(() => {
    if (newRelation.targetType === 'artifact') {
      return relationArtifacts.value.map((a) => ({ value: a.id, label: a.name }))
    }
    if (newRelation.targetType === 'craft') {
      return crafts.value.map((c) => ({ value: c.id, label: c.name }))
    }
    return inheritors.value.map((p) => ({ value: p.id, label: p.name }))
  })

  function relationTargetName(type, id) {
    const list = type === 'artifact' ? relationArtifacts.value
      : type === 'craft' ? crafts.value : inheritors.value
    const item = list.find((x) => x.id === id)
    return item ? item.name : '#' + id
  }

  function addChapterRelation() {
    if (!newRelation.targetId) {
      ElMessage.warning('请选择关联目标')
      return
    }
    const exists = relationDraft.value.some((r) =>
      r.targetType === newRelation.targetType && r.targetId === newRelation.targetId)
    if (exists) {
      ElMessage.warning('该目标已在关联列表中')
      return
    }
    relationDraft.value.push({ ...newRelation })
    newRelation.targetId = null
  }

  const nodeRules = {
    nodeType: [{ required: true, message: '类型必选', trigger: 'change' }],
    title: [{ required: true, message: '标题必填', trigger: 'blur' }],
    eventIds: [{ required: true, type: 'array', min: 1, message: '至少引用一个历史事件', trigger: 'change' }],
    inheritorId: [{ required: true, message: '传承人必选', trigger: 'change' }],
    quoteText: [{ required: true, message: '口述文本必填', trigger: 'blur' }],
    craftId: [{ required: true, message: '工艺必选', trigger: 'change' }]
  }

  function pad(n) {
    return String(n || 0).padStart(2, '0')
  }
  function typeLabel(t) {
    return { TEXT: '图文', TIMELINE: '时间轴', QUOTE: '人物口述', PROCESS: '工序步骤', BRANCH: '分支抉择' }[t] || t
  }
  function relationLabel(t) {
    return { artifact: '藏品', craft: '工艺', inheritor: '传承人' }[t] || t
  }
  function recordStatus(s) {
    return { 0: '发布中', 1: '发布成功', 2: '发布失败', 3: '回滚成功', 4: '回滚失败' }[s] || s
  }
  function stepLabel(i) {
    return String.fromCharCode(65 + (i % 26))
  }

  async function load() {
    const detail = await chapterApi.detail(chapterId)
    chapter.value = detail.chapter
    Object.assign(chapterForm, detail.chapter)
    nodes.value = detail.nodes || []
    relationDraft.value = (detail.relations || []).map((r) => ({ targetType: r.targetType, targetId: r.targetId }))
    markChapterClean()
    // 并行拉取每个节点的扩展数据（含分支选项），供剧情树与预览使用
    await Promise.all(nodes.value.map(async (n) => {
      try {
        nodeDetails[n.id] = await nodeApi.detail(chapterId, n.id)
      } catch (e) {
        nodeDetails[n.id] = null
      }
    }))
  }

  async function loadOptions() {
    try { events.value = (await eventApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { }
    try { inheritors.value = (await inheritorApi.list()) || [] } catch (e) { }
    try { crafts.value = (await craftApi.list()) || [] } catch (e) { }
    try { relationArtifacts.value = (await artifactApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { }
    try { termsForInsert.value = (await termApi.page({ pageNum: 1, pageSize: 100 })).list || [] } catch (e) { }
    try {
      const mediaPage = await mediaApi.page({ pageNum: 1, pageSize: 200 })
      ;(mediaPage.list || []).forEach((m) => { mediaMap[m.id] = m.url })
    } catch (e) { /* 媒体映射缺失仅影响历史图片块回显 */ }
  }

  function onCoverSuccess(resp) {
    if (resp && resp.code === 0 && resp.data) chapterForm.coverUrl = resp.data.url
  }

  async function saveChapter() {
    if (!(await safeValidate(chapterFormRef.value))) return
    saving.value = true
    try {
      await chapterApi.update(chapterId, { ...chapterForm })
      markChapterClean()
      ElMessage.success('章节已保存')
      load()
    } catch (e) { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  }

  // ---------------- 节点编辑（内联模式） ----------------

  async function openNodeDialog(row) {
    Object.assign(nodeForm, {
      id: null, nodeType: 'TEXT', title: '', subtitle: '', content: '', source: '',
      media: [], eventIds: [], inheritorId: null, quoteText: '', quoteSource: '',
      authorizationNote: '', craftId: null, craftStepIds: [],
      nextNodeId: null, flowPos: null,
      choices: []
    })
    choicesLoaded = false
    valueHtml.value = '<p><br></p>'
    craftSteps.value = []
    if (row) {
      nodeMode.value = 'node'
      // 缓存缺失时补拉一次详情，确保分支选项能正确回显（否则保存会把选项清空）
      let d = nodeDetails[row.id]
      if (!d) {
        try {
          d = await nodeApi.detail(chapterId, row.id)
          nodeDetails[row.id] = d
        } catch (e) {
          d = null
        }
      }
      nodeForm.id = row.id
      nodeForm.nodeType = row.nodeType
      nodeForm.title = row.title
      nodeForm.subtitle = row.subtitle
      nodeForm.source = row.source
      // 记录结构字段原值，保存时原样回传（防止显式 set 清空覆盖边与画布坐标）
      nodeForm.nextNodeId = row.nextNodeId ?? null
      nodeForm.flowPos = row.flowPos ?? null
      if (d && d.node) Object.assign(nodeForm, { content: d.node.content || '' })
      if (d && d.quote) {
        nodeForm.inheritorId = d.quote.inheritorId
        nodeForm.quoteText = d.quote.quoteText
        nodeForm.quoteSource = d.quote.source
        nodeForm.authorizationNote = d.quote.authorizationNote
      }
      if (d && d.eventRefs) nodeForm.eventIds = d.eventRefs.map((r) => r.eventId)
      // 回填节点配图引用：编辑非 TEXT 节点时若不回填，保存会以空数组覆盖清空（node_media_relation）
      if (d && d.mediaRefs && d.mediaRefs.length) {
        nodeForm.media = d.mediaRefs.map((r) => ({
          mediaId: r.mediaId,
          caption: r.caption || '',
          url: mediaMap[r.mediaId] || ''
        }))
      }
      if (d && d.craftRefs && d.craftRefs.length) {
        nodeForm.craftId = d.craftRefs[0].craftId
        nodeForm.craftStepIds = d.craftRefs.map((r) => r.craftStepId).filter((x) => x)
        loadSteps()
      }
      if (nodeForm.nodeType === 'TEXT') {
        valueHtml.value = contentToHtml(
          d && d.node ? d.node.content : row.content,
          d ? d.mediaRefs : []
        )
      }
      if (nodeForm.nodeType === 'BRANCH') {
        choicesLoaded = !!(d && d.choices)
        nodeForm.choices = ((d && d.choices) || []).map((c) => ({
          label: c.label,
          targetNodeId: c.targetNodeId
        }))
      }
    } else {
      nodeMode.value = 'node'
    }
    // 记录回填后快照：backToChapterMode 用它判断节点是否有未保存修改
    nodeFormSnapshot = JSON.stringify(nodeForm)
    // 载入后编辑器在 dialog-less 卡片中创建，稍后 onCreated 触发
  }

  function backToChapterMode() {
    // 离开节点编辑前比对快照：有未保存修改先确认，避免静默丢弃
    if (nodeMode.value === 'node' && nodeFormSnapshot && JSON.stringify(nodeForm) !== nodeFormSnapshot) {
      ElMessageBox.confirm('节点有未保存的修改，返回将丢失这些内容。确认返回？', '未保存提醒', {
        type: 'warning', confirmButtonText: '返回', cancelButtonText: '继续编辑'
      }).then(() => { nodeMode.value = 'chapter' }).catch(() => {})
      return
    }
    nodeMode.value = 'chapter'
  }

  async function loadSteps() {
    craftSteps.value = []
    nodeForm.craftStepIds = []
    if (nodeForm.craftId) {
      try {
        craftSteps.value = (await craftApi.steps(nodeForm.craftId)) || []
      } catch (e) { /* 拦截器已提示 */ }
    }
  }

  function onNodeImageSuccess(resp) {
    if (resp && resp.code === 0 && resp.data) {
      nodeForm.media.push({ mediaId: resp.data.id, caption: '', url: resp.data.url })
    } else {
      ElMessage.error((resp && resp.msg) || '上传失败')
    }
  }

  function removeNodeMedia(index) {
    nodeForm.media.splice(index, 1)
  }

  // ---- 术语插入：选中文字可直接替换为标记 ----
  const termPickerVisible = ref(false)
  const selectedText = ref('')

  function openTermPicker() {
    if (!editorRef.value) {
      ElMessage.warning('请先等待编辑器初始化完成')
      return
    }
    selectedText.value = (editorRef.value.getSelectionText() || '').trim()
    termPickerVisible.value = true
  }

  /** 插入术语标记：有选中文字时先删除，实现"选中原文→替换为术语" */
  function applyTerm(term) {
    const editor = editorRef.value
    if (!editor) return
    editor.restoreSelection()
    if (selectedText.value) {
      const stillSelected = (editor.getSelectionText() || '').trim()
      if (stillSelected && typeof editor.deleteFragment === 'function') {
        editor.deleteFragment()
      }
    }
    editor.insertText(`[[term:${term.id}]]`)
    ElMessage.success(`已插入术语「${term.name}」`)
  }

  // ---- 点击正文图片：调整宽度 / 对齐 / 说明 ----
  const imgEditorVisible = ref(false)
  const currentImgSrc = ref('')
  const imgForm = reactive({ width: 100, align: 'left', alt: '' })
  // 直接持有 DOM 元素而非响应式代理：操作的是编辑器里的真实节点
  let currentImgEl = null

  /** 编辑器区域事件委托：点到 img 就打开调整面板 */
  function onEditorAreaClick(e) {
    const el = e.target
    if (!el || el.tagName !== 'IMG') return
    currentImgEl = el
    currentImgSrc.value = el.getAttribute('src') || ''
    imgForm.width = parseFloat(el.style.width) || 100
    imgForm.align = el.dataset.align || 'left'
    imgForm.alt = el.getAttribute('alt') || ''
    imgEditorVisible.value = true
  }

  /** 把宽度/对齐/说明写回图片节点，并把最新 HTML 同步给 v-model */
  function applyImgToDom(img, width, align, alt) {
    img.style.width = width + '%'
    img.style.maxWidth = '100%'
    img.style.height = 'auto'
    img.style.display = 'block'
    img.style.margin = align === 'center' ? '8px auto'
      : align === 'right' ? '8px 0 8px auto' : '8px 0'
    img.dataset.align = align
    img.setAttribute('alt', alt || '')
  }

  function syncEditorHtml() {
    if (editorRef.value) valueHtml.value = editorRef.value.getHtml()
  }

  function applyImgEdit() {
    if (!currentImgEl) return
    applyImgToDom(currentImgEl, imgForm.width, imgForm.align, imgForm.alt)
    imgEditorVisible.value = false
    syncEditorHtml()
    ElMessage.success('图片已调整')
  }

  function removeCurrentImg() {
    if (!currentImgEl) return
    currentImgEl.remove()
    currentImgEl = null
    imgEditorVisible.value = false
    syncEditorHtml()
    ElMessage.success('图片已删除')
  }

  // ---- 从媒体库选图插入正文 ----
  const mediaPickVisible = ref(false)
  const mediaList = ref([])

  /** 打开媒体库选图：只列图片类型，避免混入音视频 */
  async function openMediaPicker() {
    if (!editorRef.value) {
      ElMessage.warning('请先等待编辑器初始化完成')
      return
    }
    try {
      const page = await mediaApi.page({ pageNum: 1, pageSize: 200 })
      mediaList.value = (page.list || []).filter((m) => m.mediaType === 'image')
    } catch (e) {
      /* 拦截器已提示 */
    }
    mediaPickVisible.value = true
  }

  /** 把选中的媒体插入到当前光标处，限宽避免撑破正文宽度 */
  function insertMedia(m) {
    if (!editorRef.value) return
    const url = fullUrl(m.url)
    editorRef.value.dangerouslyInsertHtml(
      `<img src="${url}" alt="${m.name || ''}" data-align="left" ` +
      `style="max-width:100%;height:auto;display:block;margin:8px 0;" />`
    )
    mediaPickVisible.value = false
    ElMessage.success('图片已插入正文')
  }

  function moveChoice(index, delta) {
    const target = index + delta
    const arr = nodeForm.choices
    if (target < 0 || target >= arr.length) return
    ;[arr[index], arr[target]] = [arr[target], arr[index]]
    nodeForm.choices = [...arr]
  }

  function addChoice() {
    // 用户手动加选项即视为已接管该字段，保存时允许提交 choices
    choicesLoaded = true
    nodeForm.choices.push({ label: '', targetNodeId: null })
  }

  async function saveNode() {
    if (!(await safeValidate(nodeFormRef.value))) return
    // 分支选项：文案与目标都要填，否则后端会拒绝保存
    if (nodeForm.nodeType === 'BRANCH') {
      const incomplete = nodeForm.choices.find((c) => !c.label || !c.targetNodeId)
      if (incomplete) {
        ElMessage.warning('每个选项的按钮文案与目标节点都要填写')
        return
      }
    }
    saving.value = true
    try {
      const isText = nodeForm.nodeType === 'TEXT'
      const payload = {
        nodeType: nodeForm.nodeType,
        title: nodeForm.title,
        subtitle: nodeForm.subtitle,
        content: isText ? valueHtml.value : nodeForm.content,
        source: nodeForm.source,
        media: isText ? [] : (nodeForm.media || []).map((m) => ({ mediaId: m.mediaId, caption: m.caption })),
        eventIds: nodeForm.eventIds,
        inheritorId: nodeForm.inheritorId,
        quoteText: nodeForm.quoteText,
        quoteSource: nodeForm.quoteSource,
        authorizationNote: nodeForm.authorizationNote,
        craftId: nodeForm.craftId,
        craftStepIds: nodeForm.craftStepIds,
        // 结构字段原样回传：后端 update 对 nextNodeId/flowPos 是显式 set，缺失会被清空
        nextNodeId: nodeForm.nextNodeId ?? null,
        flowPos: nodeForm.flowPos ?? null,
        // 仅在选项已回显（或用户手动改过）时提交，避免误清空已有选项
        choices: nodeForm.nodeType === 'BRANCH' && choicesLoaded ? nodeForm.choices : undefined
      }
      if (nodeForm.id) {
        await nodeApi.update(chapterId, nodeForm.id, payload)
      } else {
        await nodeApi.create(chapterId, payload)
      }
      ElMessage.success('节点已保存')
      nodeMode.value = 'chapter'
      await load()
    } catch (e) {
      /* 拦截器已提示 */
    } finally {
      saving.value = false
    }
  }

  async function moveNode(row, direction) {
    await nodeApi.move(chapterId, row.id, direction)
    load()
  }

  async function removeNode(row) {
    // 删除前检查被引用情况：其他节点的流向与分支选项指向该节点时，提示引用方
    const inboundNext = nodes.value.filter((n) => n.id !== row.id && n.nextNodeId === row.id)
    const inboundChoices = []
    nodes.value.forEach((n) => {
      if (n.id === row.id) return
      (choicesOf(n.id) || []).forEach((c) => {
        if (c.targetNodeId === row.id) inboundChoices.push(`分支「${n.title}」的选项「${c.label}」`)
      })
    })
    const refs = [
      ...inboundNext.map((n) => `节点「${n.title}」的流向目标`),
      ...inboundChoices
    ]
    const refTip = refs.length
      ? `\n该节点正被以下 ${refs.length} 处引用，删除后这些引用将指向已删除节点（后端会清空覆盖边，选项需手工调整）：\n${refs.join('；')}`
      : ''
    await ElMessageBox.confirm(`删除节点「${row.title}」？${refTip}`, '删除节点', {
      type: 'warning',
      customStyle: { maxWidth: '480px', whiteSpace: 'pre-line' }
    })
    await nodeApi.remove(chapterId, row.id)
    ElMessage.success('已删除')
    load()
  }

  // ---------------- 关联 / 发布 / 记录 ----------------

  function openRelations() {
    relationsVisible.value = true
  }

  async function saveRelations() {
    saving.value = true
    try {
      await chapterApi.setRelations(chapterId, relationDraft.value)
      ElMessage.success('关联已保存')
      relationsVisible.value = false
    } catch (e) { /* 拦截器已提示 */ } finally {
      saving.value = false
    }
  }

  async function doPublish() {
    if (!publishSummary.value.trim()) {
      ElMessage.warning('修改内容说明必填（7.14）')
      return
    }
    publishing.value = true
    try {
      await chapterApi.publish(chapterId, publishSummary.value.trim())
      ElMessage.success('发布成功')
      publishDialog.value = false
      load()
    } catch (e) { /* 拦截器已提示 */ } finally {
      publishing.value = false
    }
  }

  // ---------------- 预览数据（实时联动） ----------------

  const editingKey = computed(() => (nodeMode.value === 'node' ? String(nodeForm.id || 'new') : null))

  /** 正在编辑的节点用表单实时值覆盖已保存数据；新增节点追加到末尾 */
  const previewNodes = computed(() => {
    const list = nodes.value.map((n) => {
      if (nodeMode.value === 'node' && nodeForm.id && nodeForm.id === n.id) {
        return liveNode(n)
      }
      return n
    })
    if (nodeMode.value === 'node' && !nodeForm.id) {
      list.push(liveNode({ id: 'new', sortOrder: nodes.value.length + 1 }))
    }
    return list
  })

  function liveNode(base) {
    const n = Object.assign({}, base, {
      nodeType: nodeForm.nodeType,
      title: nodeForm.title || base.title || '未命名节点',
      subtitle: nodeForm.subtitle,
      source: nodeForm.source
    })
    if (n.nodeType === 'TEXT') {
      n.previewHtml = markerToSpanHtml(valueHtml.value || contentToHtml(nodeForm.content, []))
    }
    if (n.nodeType === 'TIMELINE') {
      n.events = (nodeForm.eventIds || [])
        .map((id) => events.value.find((e) => e.id === id))
        .filter(Boolean)
        .map((e) => ({ id: e.id, eventTime: e.eventTime, title: e.title, description: e.description }))
    }
    if (n.nodeType === 'QUOTE') {
      const p = inheritors.value.find((x) => x.id === nodeForm.inheritorId)
      n.quoteText = nodeForm.quoteText
      n.inheritorName = p ? p.name : ''
      n.inheritorPhotoUrl = p ? p.photoUrl : ''
    }
    if (n.nodeType === 'PROCESS') {
      const c = crafts.value.find((x) => x.id === nodeForm.craftId)
      n.craft = c || null
      n.steps = (nodeForm.craftStepIds || [])
        .map((id) => craftSteps.value.find((s) => s.id === id))
        .filter(Boolean)
      n.content = nodeForm.content
    }
    return n
  }

  function nodeEvents(n) {
    if (n.events) return n.events
    const d = nodeDetails[n.id]
    return (d && d.eventRefs ? d.eventRefs : [])
      .map((r) => {
        const ev = events.value.find((e) => e.id === r.eventId)
        return ev ? { id: ev.id, eventTime: ev.eventTime, title: ev.title, description: ev.description } : null
      })
      .filter(Boolean)
  }

  function nodeQuote(n) {
    const d = nodeDetails[n.id]
    if (!d || !d.quote) return {}
    const p = inheritors.value.find((x) => x.id === d.quote.inheritorId)
    return {
      quoteText: d.quote.quoteText,
      inheritorName: p ? p.name : ''
    }
  }

  function nodeSteps(n) {
    const d = nodeDetails[n.id]
    const refs = d && d.craftRefs ? d.craftRefs : []
    return refs
      .map((r) => r.craftStepId)
      .filter(Boolean)
      .map((id) => {
        const found = craftSteps.value.find((s) => s.id === id)
        return found || { id: id, name: '工序 #' + id }
      })
  }

  /** 已保存节点 → 预览 HTML（历史块状 JSON / 纯文本自动转换，术语标记转高亮词） */
  function previewHtmlOf(node) {
    const d = nodeDetails[node.id]
    const refs = d ? d.mediaRefs : []
    return markerToSpanHtml(contentToHtml(node.content, refs))
  }

  function markerToSpanHtml(html) {
    return splitRichByTerms(html)
      .map((seg) => seg.type === 'term'
        ? `<span class="pv-term">${escapeHtml(termName(seg.id))}</span>`
        : seg.html)
      .join('')
  }

  function termName(id) {
    const t = termsForInsert.value.find((x) => x.id === id)
    return t ? t.name : '术语'
  }

  function escapeHtml(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  }

  /** 历史内容转 HTML（与小程序渲染口径一致） */
  function contentToHtml(content, mediaRefs) {
    if (!content) return ''
    const t = content.trim()
    if (t.startsWith('<')) return content
    let blocks = null
    if (t.startsWith('[')) {
      try { blocks = JSON.parse(t) } catch (e) { blocks = null }
    }
    let html = ''
    if (Array.isArray(blocks)) {
      for (const b of blocks) {
        if (b.type === 'image') {
          const url = mediaMap[b.mediaId] || ''
          html += url ? `<p><img src="${url}" style="max-width:100%;"/></p>` : ''
        } else {
          html += `<p>${escapeHtml(b.text || '')}</p>`
        }
      }
    } else {
      html = content.split(/\n+/).map((line) => `<p>${escapeHtml(line)}</p>`).join('')
      for (const r of (mediaRefs || [])) {
        const url = mediaMap[r.mediaId] || ''
        if (url) html += `<p><img src="${url}" style="max-width:100%;"/></p>`
      }
    }
    return html
  }

  onMounted(async () => {
    await load()
    loadOptions()
  })
</script>

<style scoped>
  .edit-page { }
  /* .block / .hint 统一在 styles/admin.scss */
  .editor-wrap { width: 100%; }
  .editor-extra { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
  .editor-shell {
    width: 100%; border: 1px solid #e6dccd; border-radius: 8px;
    overflow: hidden; background: #fff; z-index: 1;
  }
  .editor-toolbar { border-bottom: 1px solid #e6dccd; }
  /* 正文区高度在 Editor 上以 inline style 设置（wangEditor 推荐做法），
     这里只保证内部滚动容器撑满，避免只显示一条窄区 */
  .editor-content :deep(.w-e-text-container) { height: 100% !important; }
  .editor-content :deep(.w-e-scroll) { height: 100% !important; }
  .mp-grid {
    display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px;
    max-height: 460px; overflow-y: auto;
  }
  .mp-item {
    border: 1px solid #eee0cb; border-radius: 8px; overflow: hidden; cursor: pointer;
    background: #fffdf8; transition: all .15s;
  }
  .mp-item:hover { border-color: #a75c42; box-shadow: 0 2px 8px rgba(167, 92, 66, .18); }
  .mp-item img { width: 100%; height: 110px; object-fit: cover; display: block; }
  .mp-name {
    display: block; padding: 6px 8px; font-size: 12px; color: #6b5b48;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .img-preview-box {
    margin-top: 8px; padding: 12px; background: #faf7f1;
    border: 1px dashed #e0d3bd; border-radius: 8px; text-align: center;
  }
  .img-preview-tip { display: block; font-size: 12px; color: #a08a70; margin-bottom: 8px; }
  .img-preview-box img { max-width: 100%; height: auto; border-radius: 6px; display: block; margin: 0 auto; }
  .node-media-list { width: 100%; margin-top: 10px; }
  .node-media-item {
    display: flex; align-items: center; gap: 8px; margin-bottom: 8px;
    padding: 6px 8px; background: #faf7f1; border: 1px solid #eee0cb; border-radius: 8px;
  }
  .node-media-thumb { width: 56px; height: 40px; border-radius: 6px; flex: none; }
  .node-media-missing {
    flex: none; width: 56px; height: 40px; line-height: 40px; text-align: center;
    font-size: 11px; color: #a08a70; background: #efe7d9; border-radius: 6px;
  }
  .node-media-caption { flex: 1; }
  :deep(.w-e-drop-panel),
  :deep(.w-e-modal),
  :deep(.w-e-select-list) { z-index: 4000 !important; }
  .choice-table { width: 100%; }
  .choice-add { margin-top: 8px; }

  /* ---- 剧情树 ---- */
  .st-head { display: flex; justify-content: space-between; align-items: center; }
  .st-alert { margin-bottom: 12px; }
  .story-tree { display: flex; flex-direction: column; gap: 4px; }
  .st-row { display: flex; align-items: center; gap: 8px; padding: 6px 10px; border-radius: 6px; font-size: 13px; }
  .st-d0 { background: #fffdf8; border: 1px solid #f0e6d6; }
  .st-d1 { margin-left: 26px; color: #8a6a42; }
  .st-d2 { margin-left: 52px; border-left: 2px solid #eadcc6; }
  .st-seq { width: 22px; text-align: center; color: #b18c5c; font-family: Georgia, serif; }
  .st-title { flex: 1; color: #4a3a2c; font-weight: 600; }
  .st-ops { display: flex; gap: 2px; }
  .st-choice { color: #a85f1f; }
  .st-arrow { color: #6b5b48; margin-left: 6px; }
  .st-arrow.missing { color: #c0392b; }
  .st-empty { color: #a08a70; font-style: italic; }
  .st-empty-all { padding: 24px; text-align: center; color: #a08a70; }
  .wz-choice { display: flex; gap: 8px; align-items: center; margin-bottom: 8px; }

  /* 手机预览框架样式统一在 PhonePreview 组件（iPhone 12 Pro 390×844） */
  .pv-hero {
    margin: 10px 14px 0; border-radius: 16px; overflow: hidden; position: relative;
    min-height: 180px; background: radial-gradient(ellipse at 75% 28%, #a75c42 0%, #7e352d 39%, #351b1b 100%);
  }
  .pv-hero-img { position: absolute; width: 100%; height: 100%; object-fit: cover; }
  .pv-hero-fallback { position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; }
  .pv-hero-no { color: rgba(232, 201, 154, .5); font-size: 48px; font-family: Georgia, serif; }
  .pv-hero-copy { position: relative; padding: 46px 20px 18px; color: #fff8ea; }
  .pv-chapter-no { display: block; font-size: 10px; letter-spacing: 2px; color: #eacb9c; font-family: Georgia, serif; }
  .pv-hero-title { display: block; font-size: 26px; letter-spacing: 4px; margin: 4px 0 6px; }
  .pv-hero-sub { display: block; font-size: 11px; color: #f1e0ce; }
  .pv-intro { padding: 20px 22px 8px; }
  .pv-kicker { font-size: 9px; color: #b58a4a; letter-spacing: 2px; display: block; margin-bottom: 6px; }
  .pv-intro-text { margin: 0; font-size: 12px; color: #655d54; line-height: 1.9; }
  .pv-section { padding: 20px 18px 16px; border-bottom: 1px solid #e6dccd; position: relative; }
  .pv-section.pv-editing { background: rgba(181, 138, 74, .08); box-shadow: inset 3px 0 0 #9c4939; }
  .pv-sec-head { display: flex; align-items: baseline; gap: 8px; margin-bottom: 10px; }
  .pv-sec-index { font-family: Georgia, serif; font-size: 18px; color: #b18c5c; }
  .pv-sec-title { font-size: 16px; font-weight: 600; color: #28231f; flex: 1; }
  .pv-sec-type { font-size: 10px; color: #b58a4a; border: 1px solid #e0d3bf; border-radius: 10px; padding: 1px 8px; }
  .pv-rich { font-size: 12px; color: #645b52; line-height: 2; }
  .pv-rich :deep(p) { margin: 0 0 10px; }
  .pv-rich :deep(img) { max-width: 100%; border-radius: 8px; display: block; margin: 8px auto; }
  .pv-term {
    color: #762d25; border-bottom: 1px dashed #9c4939; font-weight: 600;
  }
  .pv-timeline { margin-left: 8px; border-left: 1px solid #c9ad83; padding-left: 16px; }
  .pv-tl-item { position: relative; padding-bottom: 14px; }
  .pv-tl-item::before {
    content: ''; position: absolute; left: -21px; top: 5px; width: 7px; height: 7px;
    border-radius: 50%; background: #f6f1e8; border: 2px solid #a77c48;
  }
  .pv-tl-time { display: block; font-size: 11px; color: #762d25; font-weight: 600; }
  .pv-tl-title { display: block; font-size: 13px; color: #28231f; }
  .pv-tl-desc { margin: 4px 0 0; font-size: 11px; color: #6c6258; line-height: 1.8; }
  .pv-quote {
    border-radius: 12px; background: linear-gradient(135deg, #3b2924, #754337);
    padding: 16px; color: #fbf0dd;
  }
  .pv-quote-mark { font-family: Georgia, serif; font-size: 28px; color: #d0ad77; }
  .pv-quote-text { margin: 4px 0 10px; font-size: 13px; line-height: 1.9; }
  .pv-quote-person { display: flex; align-items: center; gap: 8px; border-top: 1px solid rgba(237, 213, 175, .25); padding-top: 10px; }
  .pv-avatar {
    width: 26px; height: 26px; border-radius: 50%; background: #bd9360; color: #3a2924;
    display: inline-flex; align-items: center; justify-content: center; font-size: 12px;
  }
  .pv-q-name { font-size: 11px; }
  .pv-step {
    display: flex; align-items: center; gap: 10px; border: 1px solid #e4d8c8;
    border-radius: 10px; background: #fffdf8; padding: 10px 12px; margin-bottom: 8px;
  }
  .pv-step-no {
    width: 24px; height: 24px; border-radius: 50%; background: #f1e6d7; color: #762d25;
    display: inline-flex; align-items: center; justify-content: center; font-size: 11px; font-family: Georgia, serif;
  }
  .pv-step-name { font-size: 13px; }
  .pv-branch { background: #fff7ec; border: 1px solid #ecc394; border-radius: 12px; padding: 14px; }
  .pv-branch-q { margin: 0 0 8px; font-size: 12px; color: #6b4a26; line-height: 1.8; }
  .pv-branch-btn {
    border: 1px solid #d8863c; color: #b06a1e; border-radius: 18px; padding: 6px 0;
    text-align: center; font-size: 11px;
  }
  .pv-note {
    background: #eee6da; border-radius: 10px; padding: 10px 12px;
    font-size: 11px; color: #685e52; line-height: 1.8; margin-top: 10px;
  }
  .pv-note b { color: #5a4030; }
  .pv-relation {
    display: flex; align-items: center; gap: 10px; border: 1px solid #e5d8c7;
    border-radius: 10px; background: #fffdf8; padding: 10px 12px; margin-bottom: 8px;
  }
  .pv-rel-thumb {
    width: 40px; height: 40px; border-radius: 8px; background: #eee0cb; color: #a07b4d;
    display: inline-flex; align-items: center; justify-content: center; font-size: 16px;
  }
  .pv-rel-name { font-size: 12px; color: #28231f; }
  .pv-finish { margin: 20px 14px; padding: 22px 16px; text-align: center; background: #eee5d8; border-radius: 14px; }
  .pv-finish-mark {
    width: 36px; height: 36px; border-radius: 50%; border: 1px solid #b58a4a; color: #94703e;
    display: inline-flex; align-items: center; justify-content: center; font-size: 16px;
  }
  .pv-finish-title { margin: 10px 0 6px; font-size: 16px; color: #28231f; }
  .pv-complete-btn {
    display: inline-block; margin-top: 10px; background: #762d25; color: #fff5e9;
    border-radius: 22px; padding: 8px 28px; font-size: 12px; letter-spacing: 2px;
  }
</style>
