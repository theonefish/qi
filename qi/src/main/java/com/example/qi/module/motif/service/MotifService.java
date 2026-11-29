package com.example.qi.module.motif.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.qi.common.BusinessException;
import com.example.qi.common.ContentStatus;
import com.example.qi.common.HtmlTextUtils;
import com.example.qi.module.publish.entity.PublishRecord;
import com.example.qi.module.publish.service.PublishRecordService;
import com.example.qi.module.relation.service.RelationService;
import com.example.qi.module.motif.entity.Motif;
import com.example.qi.module.motif.mapper.MotifMapper;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * 纹饰资料服务（ADM-07）：CRUD、发布与下架。
 * 发布条件：名称、文化解释、资料来源（5.2）。P0 在章节/藏品中引用展示；小程序纹饰主题列表（FR 补充）。
 */
@Service
@RequiredArgsConstructor
public class MotifService {

    private final MotifMapper motifMapper;
    private final PublishRecordService publishRecordService;
    private final RelationService relationService;
    private final ObjectMapper objectMapper;

    public record MotifSave(@NotBlank(message = "纹饰名称不能为空") String name,
                            String imageUrl, String culturalExplain, String source) {
    }

    /** 小程序纹饰列表视图 */
    public record AppMotif(Long id, String name, String imageUrl, String culturalExplain, String source) {
    }

    /** 小程序纹饰列表：仅已发布，按创建时间正序 */
    public List<AppMotif> appList() {
        return motifMapper.selectList(Wrappers.<Motif>lambdaQuery()
                        .eq(Motif::getStatus, ContentStatus.PUBLISHED.getCode())
                        .orderByAsc(Motif::getId)).stream()
                .map(m -> new AppMotif(m.getId(), m.getName(), m.getImageUrl(),
                        m.getCulturalExplain(), m.getSource()))
                .toList();
    }

    public Page<Motif> page(long pageNum, long pageSize, String keyword, Integer status) {
        return motifMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Motif>lambdaQuery()
                        .like(StringUtils.hasText(keyword), Motif::getName, keyword)
                        .eq(status != null, Motif::getStatus, status)
                        .orderByDesc(Motif::getCreateTime));
    }

    /** 后台编辑回显：按 id 取单条（任意状态，不做已发布过滤） */
    public Motif detail(Long id) {
        return requireMotif(id);
    }

    public Long save(Long id, MotifSave save) {
        if (id == null) {
            Motif motif = new Motif();
            apply(save, motif);
            motif.setStatus(ContentStatus.DRAFT.getCode());
            motifMapper.insert(motif);
            return motif.getId();
        }
        requireMotif(id);
        motifMapper.update(null, Wrappers.<Motif>lambdaUpdate()
                .eq(Motif::getId, id)
                .set(Motif::getName, save.name())
                .set(Motif::getImageUrl, save.imageUrl())
                .set(Motif::getCulturalExplain, save.culturalExplain())
                .set(Motif::getSource, save.source()));
        return id;
    }

    /** 删除纹饰：级联清理内容关联 */
    @Transactional
    public void delete(Long id) {
        requireMotif(id);
        relationService.deleteBySource("motif", id);
        relationService.deleteByTarget("motif", id);
        motifMapper.deleteById(id);
    }

    /** 发布（5.2：名称、文化解释、资料来源；无审核要求） */
    public PublishRecord publish(Long id, String modifySummary) {
        Motif motif = requireMotif(id);
        if (!StringUtils.hasText(motif.getName()) || !HtmlTextUtils.hasText(motif.getCulturalExplain())
                || !StringUtils.hasText(motif.getSource())) {
            throw new BusinessException("发布条件不满足：名称、文化解释和资料来源必填（5.2）");
        }
        PublishRecord record = publishRecordService.createPublishing(
                "content", null, "motif", id, modifySummary, toJson(motif));
        try {
            // 内容更新放独立事务：与发布记录的创建/收尾解耦，失败不留永久「发布中」
            publishRecordService.runInTransaction(() -> {
                motif.setStatus(ContentStatus.PUBLISHED.getCode());
                motifMapper.updateById(motif);
            });
            publishRecordService.finish(record, true, null);
            return record;
        } catch (Exception e) {
            publishRecordService.finish(record, false, e.getMessage());
            throw e;
        }
    }

    public void offShelf(Long id) {
        Motif motif = requireMotif(id);
        motif.setStatus(ContentStatus.OFF_SHELF.getCode());
        motifMapper.updateById(motif);
    }

    private void apply(MotifSave save, Motif motif) {
        motif.setName(save.name());
        motif.setImageUrl(save.imageUrl());
        motif.setCulturalExplain(save.culturalExplain());
        motif.setSource(save.source());
    }

    private Motif requireMotif(Long id) {
        Motif motif = motifMapper.selectById(id);
        if (motif == null) {
            throw new BusinessException("纹饰资料不存在");
        }
        return motif;
    }

    private String toJson(Motif motif) {
        try {
            return objectMapper.writeValueAsString(motif);
        } catch (Exception e) {
            throw new BusinessException("生成发布快照失败");
        }
    }
}
