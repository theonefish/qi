package com.example.qi.module.stats.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.qi.module.artifact.entity.Artifact;
import com.example.qi.module.artifact.mapper.ArtifactMapper;
import com.example.qi.module.chapter.entity.Chapter;
import com.example.qi.module.chapter.entity.ChapterNode;
import com.example.qi.module.chapter.entity.NodeChoice;
import com.example.qi.module.chapter.mapper.ChapterMapper;
import com.example.qi.module.chapter.mapper.ChapterNodeMapper;
import com.example.qi.module.chapter.mapper.NodeChoiceMapper;
import com.example.qi.module.craft.mapper.CraftMapper;
import com.example.qi.module.inheritor.mapper.InheritorMapper;
import com.example.qi.module.visitor.entity.BehaviorEvent;
import com.example.qi.module.visitor.mapper.BehaviorEventMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 参观行为统计（ADM-11 / ADM-02）：汇总口径见主文档 7.11。
 * 聚合使用常量列名的分组查询，不拼接外部输入。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final BehaviorEventMapper behaviorEventMapper;
    private final ChapterMapper chapterMapper;
    private final ChapterNodeMapper chapterNodeMapper;
    private final NodeChoiceMapper nodeChoiceMapper;
    private final ArtifactMapper artifactMapper;
    private final CraftMapper craftMapper;
    private final InheritorMapper inheritorMapper;

    public record Overview(long publishedChapters, long publishedArtifacts, long draftArtifacts,
                           long publishedCrafts, long publishedInheritors,
                           long visitorCount, long todayEventCount) {
    }

    public record ChapterStat(Long chapterId, String title, long enterCount, long viewNodeCount,
                              long completeCount, long backMainCount) {
    }

    /** 关联跳转统计：按来源章节与目标内容（7.11：按来源内容和目标内容统计跳转） */
    public record RelationStat(Long chapterId, String targetType, Long targetId, long count) {
    }

    public Overview overview() {
        long publishedChapters = chapterMapper.selectCount(
                new QueryWrapper<Chapter>().eq("status", 1).eq("chapter_type", 1));
        long publishedArtifacts = artifactMapper.selectCount(new QueryWrapper<Artifact>().eq("status", 1));
        long draftArtifacts = artifactMapper.selectCount(new QueryWrapper<Artifact>().eq("status", 0));
        long publishedCrafts = craftMapper.selectCount(new QueryWrapper<com.example.qi.module.craft.entity.Craft>().eq("status", 1));
        long publishedInheritors = inheritorMapper.selectCount(
                new QueryWrapper<com.example.qi.module.inheritor.entity.Inheritor>().eq("status", 1));
        List<Object> visitorRows = behaviorEventMapper.selectObjs(
                new QueryWrapper<BehaviorEvent>().select("COUNT(DISTINCT anonymous_id) AS cnt"));
        long visitorCount = visitorRows.isEmpty() || visitorRows.get(0) == null
                ? 0 : asLong(visitorRows.get(0));
        Long todayEvents = behaviorEventMapper.selectCount(
                new QueryWrapper<BehaviorEvent>().ge("occur_time", LocalDate.now().atStartOfDay()));
        return new Overview(publishedChapters, publishedArtifacts, draftArtifacts,
                publishedCrafts, publishedInheritors, visitorCount, todayEvents == null ? 0 : todayEvents);
    }

    public List<ChapterStat> chapterStats() {
        List<Chapter> chapters = chapterMapper.selectList(
                new QueryWrapper<Chapter>().orderByAsc("sort_order").orderByAsc("id"));
        List<Map<String, Object>> rows = behaviorEventMapper.selectMaps(
                new QueryWrapper<BehaviorEvent>()
                        .select("chapter_id", "event_type", "COUNT(*) AS cnt")
                        .isNotNull("chapter_id")
                        .groupBy("chapter_id", "event_type"));
        Map<Long, Map<String, Long>> counters = new HashMap<>();
        for (Map<String, Object> row : rows) {
            Long chapterId = asLong(row.get("chapter_id"));
            String eventType = String.valueOf(row.get("event_type"));
            long cnt = asLong(row.get("cnt"));
            counters.computeIfAbsent(chapterId, k -> new HashMap<>()).merge(eventType, cnt, Long::sum);
        }
        List<ChapterStat> stats = new ArrayList<>();
        for (Chapter chapter : chapters) {
            Map<String, Long> byType = counters.getOrDefault(chapter.getId(), Map.of());
            stats.add(new ChapterStat(chapter.getId(), chapter.getTitle(),
                    byType.getOrDefault("enter_chapter", 0L),
                    byType.getOrDefault("view_node", 0L),
                    byType.getOrDefault("complete_chapter", 0L),
                    byType.getOrDefault("back_main", 0L)));
        }
        return stats;
    }

    public List<RelationStat> relationStats() {
        List<Map<String, Object>> rows = behaviorEventMapper.selectMaps(
                new QueryWrapper<BehaviorEvent>()
                        .select("chapter_id", "target_type", "target_id", "COUNT(*) AS cnt")
                        .eq("event_type", "click_relation")
                        .groupBy("chapter_id", "target_type", "target_id")
                        .last("ORDER BY cnt DESC LIMIT 50"));
        List<RelationStat> stats = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            stats.add(new RelationStat(asLong(row.get("chapter_id")),
                    String.valueOf(row.get("target_type")),
                    asLong(row.get("target_id")),
                    asLong(row.get("cnt"))));
        }
        return stats;
    }

    /**
     * 分支决策统计（后续功能规划第 5 项）：每个分支节点的各选项被选次数/占比的数据源。
     * choose_branch 事件：node_id = 分支节点，target_id = 选项 id（chapter.vue 上报口径）。
     */
    public record BranchChoiceStat(Long chapterId, String chapterTitle, Long nodeId, String nodeTitle,
                                   Long choiceId, String label, long count) {
    }

    public List<BranchChoiceStat> branchStats() {
        List<Map<String, Object>> rows = behaviorEventMapper.selectMaps(
                new QueryWrapper<BehaviorEvent>()
                        .select("chapter_id", "target_id", "COUNT(*) AS cnt")
                        .eq("event_type", "choose_branch")
                        .groupBy("chapter_id", "target_id"));
        if (rows.isEmpty()) {
            return List.of();
        }
        // 选项文案与所属分支节点
        List<Long> choiceIds = rows.stream()
                .map(r -> asLong(r.get("target_id")))
                .filter(id -> id > 0)
                .distinct()
                .toList();
        Map<Long, NodeChoice> choices = choiceIds.isEmpty() ? Map.of()
                : nodeChoiceMapper.selectBatchIds(choiceIds).stream()
                        .collect(Collectors.toMap(NodeChoice::getId, c -> c));
        Set<Long> nodeIds = new HashSet<>();
        choices.values().forEach(c -> nodeIds.add(c.getNodeId()));
        Map<Long, ChapterNode> nodes = nodeIds.isEmpty() ? Map.of()
                : chapterNodeMapper.selectBatchIds(nodeIds).stream()
                        .collect(Collectors.toMap(ChapterNode::getId, n -> n));
        Set<Long> chapterIds = new HashSet<>();
        rows.forEach(r -> chapterIds.add(asLong(r.get("chapter_id"))));
        Map<Long, Chapter> chapters = chapterIds.isEmpty() ? Map.of()
                : chapterMapper.selectBatchIds(chapterIds).stream()
                        .collect(Collectors.toMap(Chapter::getId, c -> c));
        List<BranchChoiceStat> stats = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Long choiceId = asLong(row.get("target_id"));
            NodeChoice choice = choices.get(choiceId);
            if (choice == null) {
                continue; // 选项可能已被重编排删除，无法归属章节/节点
            }
            ChapterNode node = nodes.get(choice.getNodeId());
            Chapter chapter = chapters.get(asLong(row.get("chapter_id")));
            stats.add(new BranchChoiceStat(
                    asLong(row.get("chapter_id")),
                    chapter == null ? null : chapter.getTitle(),
                    choice.getNodeId(),
                    node == null ? null : node.getTitle(),
                    choiceId,
                    choice.getLabel(),
                    asLong(row.get("cnt"))));
        }
        // 章节顺序 → 分支节点 → 选项次数倒序，后台直接按此顺序渲染条形图
        stats.sort(Comparator.comparing(BranchChoiceStat::chapterId,
                Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(BranchChoiceStat::nodeId,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(BranchChoiceStat::count, Comparator.reverseOrder()));
        return stats;
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0;
    }
}
