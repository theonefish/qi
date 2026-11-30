package com.example.qi.module.relation.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.ContentStatus;
import com.example.qi.module.artifact.entity.Artifact;
import com.example.qi.module.artifact.mapper.ArtifactMapper;
import com.example.qi.module.chapter.entity.Chapter;
import com.example.qi.module.chapter.mapper.ChapterMapper;
import com.example.qi.module.craft.entity.Craft;
import com.example.qi.module.craft.mapper.CraftMapper;
import com.example.qi.module.culture.entity.TimelineEvent;
import com.example.qi.module.culture.mapper.TimelineEventMapper;
import com.example.qi.module.inheritor.entity.Inheritor;
import com.example.qi.module.inheritor.mapper.InheritorMapper;
import com.example.qi.module.motif.entity.Motif;
import com.example.qi.module.motif.mapper.MotifMapper;
import com.example.qi.module.relation.entity.ContentRelation;
import com.example.qi.module.relation.mapper.ContentRelationMapper;
import com.example.qi.module.term.entity.Term;
import com.example.qi.module.term.mapper.TermMapper;
import com.example.qi.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 内容关联服务（ADM-09）。
 * isTargetVisible 统一实现 5.4：关联目标必须存在且已发布；发布校验与前台关联卡共用该口径。
 */
@Service
@RequiredArgsConstructor
public class RelationService {

    /** 单个内容对象的关联数量上限（防御脏数据与无限增长） */
    public static final int MAX_RELATIONS = 20;

    private final ContentRelationMapper contentRelationMapper;
    private final ChapterMapper chapterMapper;
    private final ArtifactMapper artifactMapper;
    private final CraftMapper craftMapper;
    private final InheritorMapper inheritorMapper;
    private final TermMapper termMapper;
    private final TimelineEventMapper timelineEventMapper;
    private final MotifMapper motifMapper;

    /** 整体替换某内容对象的关联列表：去重、校验目标存在、限量，避免脏关联一直存到发布校验才暴露 */
    @Transactional
    public void setRelations(String sourceType, Long sourceId, List<ContentRelation> relations) {
        contentRelationMapper.delete(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getSourceType, sourceType)
                .eq(ContentRelation::getSourceId, sourceId));
        if (relations == null || relations.isEmpty()) {
            return;
        }
        Set<String> seen = new HashSet<>();
        int saved = 0;
        for (ContentRelation relation : relations) {
            if (relation == null || relation.getTargetType() == null || relation.getTargetId() == null) {
                continue;
            }
            if (!targetExists(relation.getTargetType(), relation.getTargetId())) {
                throw new BusinessException("关联目标不存在：" + relation.getTargetType() + "#" + relation.getTargetId());
            }
            // 同一目标去重（后写的 sort 靠前无意义，保留先出现的）
            if (!seen.add(relation.getTargetType() + "#" + relation.getTargetId())) {
                continue;
            }
            // 上限判断放在插入之前：恰好 MAX_RELATIONS 条时合法，再多一条才拒绝
            if (saved >= MAX_RELATIONS) {
                throw new BusinessException("关联数量超出上限（最多 " + MAX_RELATIONS + " 条）");
            }
            relation.setId(null);
            relation.setSourceType(sourceType);
            relation.setSourceId(sourceId);
            relation.setSortOrder(saved);
            contentRelationMapper.insert(relation);
            saved++;
        }
    }

    /** 目标存在性校验（任意状态均可关联，发布时再校验已发布口径 5.4） */
    private boolean targetExists(String targetType, Long targetId) {
        return switch (targetType) {
            case "chapter" -> chapterMapper.selectById(targetId) != null;
            case "artifact" -> artifactMapper.selectById(targetId) != null;
            case "craft" -> craftMapper.selectById(targetId) != null;
            case "inheritor" -> inheritorMapper.selectById(targetId) != null;
            case "term" -> termMapper.selectById(targetId) != null;
            case "event" -> timelineEventMapper.selectById(targetId) != null;
            case "motif" -> motifMapper.selectById(targetId) != null;
            default -> false;
        };
    }

    /** 删除某对象作为来源的全部关联（内容删除时的级联清理） */
    public void deleteBySource(String sourceType, Long sourceId) {
        contentRelationMapper.delete(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getSourceType, sourceType)
                .eq(ContentRelation::getSourceId, sourceId));
    }

    /** 删除某对象作为目标的全部关联（内容删除时的级联清理） */
    public void deleteByTarget(String targetType, Long targetId) {
        contentRelationMapper.delete(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getTargetType, targetType)
                .eq(ContentRelation::getTargetId, targetId));
    }

    public List<ContentRelation> listBySource(String sourceType, Long sourceId) {
        return contentRelationMapper.selectList(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getSourceType, sourceType)
                .eq(ContentRelation::getSourceId, sourceId)
                .orderByAsc(ContentRelation::getSortOrder));
    }

    /** 反向关联：某内容被哪些内容引用（7.9） */
    public List<ContentRelation> listByTarget(String targetType, Long targetId) {
        return contentRelationMapper.selectList(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getTargetType, targetType)
                .eq(ContentRelation::getTargetId, targetId));
    }

    /** 原始关联计数（不做目标状态过滤） */
    public long countBySource(String sourceType, Long sourceId) {
        Long count = contentRelationMapper.selectCount(Wrappers.<ContentRelation>lambdaQuery()
                .eq(ContentRelation::getSourceType, sourceType)
                .eq(ContentRelation::getSourceId, sourceId));
        return count == null ? 0 : count;
    }

    /** 有效关联计数：目标存在且已发布（5.2 / 5.4，发布校验用） */
    public long countValidRelations(String sourceType, Long sourceId) {
        long valid = 0;
        for (ContentRelation relation : listBySource(sourceType, sourceId)) {
            if (isTargetVisible(relation.getTargetType(), relation.getTargetId())) {
                valid++;
            }
        }
        return valid;
    }

    /** 目标前台可见性：存在且已发布（5.3） */
    public boolean isTargetVisible(String targetType, Long targetId) {
        if (targetType == null || targetId == null) {
            return false;
        }
        return switch (targetType) {
            case "chapter" -> {
                Chapter chapter = chapterMapper.selectById(targetId);
                yield chapter != null && chapter.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "artifact" -> {
                Artifact artifact = artifactMapper.selectById(targetId);
                yield artifact != null && artifact.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "craft" -> {
                Craft craft = craftMapper.selectById(targetId);
                yield craft != null && craft.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "inheritor" -> {
                Inheritor inheritor = inheritorMapper.selectById(targetId);
                yield inheritor != null && inheritor.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "term" -> {
                Term term = termMapper.selectById(targetId);
                yield term != null && term.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "event" -> {
                TimelineEvent event = timelineEventMapper.selectById(targetId);
                yield event != null && event.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            case "motif" -> {
                Motif motif = motifMapper.selectById(targetId);
                yield motif != null && motif.getStatus() == ContentStatus.PUBLISHED.getCode();
            }
            default -> false;
        };
    }
}
