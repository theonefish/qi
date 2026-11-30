package com.example.qi.module.page.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.BusinessException;
import com.example.qi.common.ContentStatus;
import com.example.qi.module.chapter.entity.Chapter;
import com.example.qi.module.chapter.mapper.ChapterMapper;
import com.example.qi.module.page.entity.PageConfig;
import com.example.qi.module.page.mapper.PageConfigMapper;
import com.example.qi.module.publish.entity.PublishRecord;
import com.example.qi.module.publish.service.PublishRecordService;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 小程序页面配置服务（ADM-12/13/14）。
 * 草稿可随意修改；发布将草稿整体替换为线上配置并递增版本（recordType=page，7.15.4/7.15.7）；
 * 回滚把历史版本快照写回草稿并作为新版本发布。字段白名单见 {@link #validateShape}（7.13）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PageConfigService {

    private final PageConfigMapper pageConfigMapper;
    private final ChapterMapper chapterMapper;
    private final PublishRecordService publishRecordService;
    private final ObjectMapper objectMapper;

    /** 支持页面配置的页面清单（page_code → 页面名），后台列表与小程序兜底共用 */
    private static final Map<String, String> SUPPORTED_PAGES = Map.of(
            "index", "首页",
            "exhibition", "云展馆");

    private static final int MAX_SLIDES = 6;

    public record PageOverview(Long id, String pageCode, String pageName, Object draftConfig,
                               Object onlineConfig, Integer onlineVersion, boolean hasDraft) {
    }

    public record PublishBody(String modifySummary) {
    }

    public record RollbackBody(Integer targetVersion,
                               @NotBlank(message = "修改内容说明不能为空") String modifySummary) {
    }

    /** 后台配置页清单：已知页面全部返回，未初始化的页面给空草稿占位 */
    public List<PageOverview> listAll() {
        return SUPPORTED_PAGES.entrySet().stream()
                .map(e -> {
                    PageConfig config = getOrCreate(e.getKey(), e.getValue());
                    return toOverview(config);
                })
                .toList();
    }

    public PageOverview adminGet(String pageCode) {
        requireSupported(pageCode);
        return toOverview(getOrCreate(pageCode, SUPPORTED_PAGES.get(pageCode)));
    }

    /** 保存草稿：先按页面字段白名单校验，再整体替换草稿（7.13） */
    public void saveDraft(String pageCode, Map<String, Object> draft) {
        requireSupported(pageCode);
        PageConfig config = getOrCreate(pageCode, SUPPORTED_PAGES.get(pageCode));
        validateShape(pageCode, draft);
        config.setDraftConfig(toJson(draft));
        pageConfigMapper.updateById(config);
        log.info("页面草稿已保存：pageCode={}", pageCode);
    }

    /** 发布：草稿 → 线上，版本 +1；发布记录快照存线上配置，供版本查看与回滚 */
    public PublishRecord publish(String pageCode, String modifySummary) {
        requireSupported(pageCode);
        if (!StringUtils.hasText(modifySummary)) {
            throw new BusinessException("修改内容说明不能为空（7.14）");
        }
        PageConfig config = getOrCreate(pageCode, SUPPORTED_PAGES.get(pageCode));
        if (!StringUtils.hasText(config.getDraftConfig())) {
            throw new BusinessException("草稿为空，无法发布");
        }
        Map<String, Object> draft = parseConfig(config.getDraftConfig(), pageCode);
        validateShape(pageCode, draft);
        PublishRecord record = publishRecordService.createPublishing(
                "page", pageCode, "page_config", config.getId(), modifySummary, config.getDraftConfig());
        try {
            publishRecordService.runInTransaction(() -> {
                config.setOnlineConfig(config.getDraftConfig());
                config.setOnlineVersion((config.getOnlineVersion() == null ? 0 : config.getOnlineVersion()) + 1);
                pageConfigMapper.updateById(config);
            });
            publishRecordService.finish(record, true, null);
            log.info("页面配置发布成功：pageCode={} version={}", pageCode, config.getOnlineVersion());
            return record;
        } catch (Exception e) {
            publishRecordService.finish(record, false, e.getMessage());
            throw e;
        }
    }

    /** 回滚：把目标版本的线上配置写回草稿并作为新版本发布（7.15：回滚也是一次发布） */
    public PublishRecord rollback(String pageCode, Integer targetVersion, String modifySummary) {
        requireSupported(pageCode);
        // 先校验说明再拼接：否则 null 会被拼成「回滚到 v2：null」，绕过 publish 的必填检查
        if (!StringUtils.hasText(modifySummary)) {
            throw new BusinessException("修改内容说明不能为空（7.14）");
        }
        if (targetVersion == null || targetVersion < 1) {
            throw new BusinessException("请指定要回滚到的版本号");
        }
        PublishRecord target = publishRecordService.listPageVersions(pageCode).stream()
                .filter(r -> Integer.valueOf(targetVersion).equals(r.getVersion()))
                .filter(r -> r.getPublishStatus() != null && r.getPublishStatus() == 1)
                .findFirst()
                .orElseThrow(() -> new BusinessException("目标版本不存在或发布未成功：v" + targetVersion));
        if (!StringUtils.hasText(target.getSnapshot())) {
            throw new BusinessException("该版本缺少快照数据，无法回滚");
        }
        // 校验快照仍符合当前字段白名单（页面结构演进后旧快照可能过期）
        Map<String, Object> snapshot = parseConfig(target.getSnapshot(), pageCode);
        validateShape(pageCode, snapshot);
        PageConfig config = getOrCreate(pageCode, SUPPORTED_PAGES.get(pageCode));
        config.setDraftConfig(target.getSnapshot());
        pageConfigMapper.updateById(config);
        return publish(pageCode, "回滚到 v" + targetVersion + "：" + modifySummary);
    }

    /** 版本记录：该页面的发布历史（仅查看 + 回滚入口） */
    public List<PublishRecord> versions(String pageCode) {
        requireSupported(pageCode);
        return publishRecordService.listPageVersions(pageCode);
    }

    /** 小程序端：仅返回已发布配置；从未发布过返回 null（前端走静态默认兜底） */
    public Map<String, Object> appView(String pageCode) {
        requireSupported(pageCode);
        PageConfig config = pageConfigMapper.selectOne(Wrappers.<PageConfig>lambdaQuery()
                .eq(PageConfig::getPageCode, pageCode));
        if (config == null || !StringUtils.hasText(config.getOnlineConfig())
                || config.getOnlineVersion() == null || config.getOnlineVersion() < 1) {
            return null;
        }
        return parseConfig(config.getOnlineConfig(), pageCode);
    }

    // ---------------------------- 私有方法 ----------------------------

    private PageConfig getOrCreate(String pageCode, String pageName) {
        PageConfig config = pageConfigMapper.selectOne(Wrappers.<PageConfig>lambdaQuery()
                .eq(PageConfig::getPageCode, pageCode));
        if (config != null) {
            return config;
        }
        PageConfig created = new PageConfig();
        created.setPageCode(pageCode);
        created.setPageName(pageName);
        created.setOnlineVersion(0);
        pageConfigMapper.insert(created);
        return created;
    }

    private PageOverview toOverview(PageConfig config) {
        return new PageOverview(config.getId(), config.getPageCode(), config.getPageName(),
                parseOrNull(config.getDraftConfig()), parseOrNull(config.getOnlineConfig()),
                config.getOnlineVersion(), StringUtils.hasText(config.getDraftConfig()));
    }

    private Object parseOrNull(String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> parseConfig(String json, String pageCode) {
        try {
            return objectMapper.readValue(json, new tools.jackson.core.type.TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            throw new BusinessException("页面配置 JSON 解析失败：" + pageCode);
        }
    }

    private void requireSupported(String pageCode) {
        if (!SUPPORTED_PAGES.containsKey(pageCode)) {
            throw new BusinessException("不支持的页面编码：" + pageCode);
        }
    }

    /**
     * 字段白名单校验（7.13）：不同页面结构不同，未知字段直接拒绝。
     * index：brand{eyebrow,title,sub} + slides[{eyebrow,title,sub,cover,chapterId}]（≤6）
     * exhibition：banner{eyebrow,title,sub}
     */
    private void validateShape(String pageCode, Map<String, Object> draft) {
        if (draft == null) {
            throw new BusinessException("页面配置不能为空");
        }
        for (String key : draft.keySet()) {
            List<String> allowed = switch (pageCode) {
                case "index" -> List.of("brand", "slides");
                case "exhibition" -> List.of("banner");
                default -> List.of();
            };
            if (!allowed.contains(key)) {
                throw new BusinessException("页面配置含未知字段「" + key + "」（字段白名单见 7.13）");
            }
        }
        switch (pageCode) {
            case "index" -> {
                // brand 与 slides 均可省略（省略的字段由小程序走静态默认），但至少配置一项
                if (!draft.containsKey("brand") && !draft.containsKey("slides")) {
                    throw new BusinessException("首页配置至少包含 brand 或 slides 之一");
                }
                if (draft.containsKey("brand")) {
                    checkTexts(section(draft, "brand", true), "brand", 60, 30, 100);
                }
                Object slidesObj = draft.get("slides");
                if (slidesObj != null) {
                    if (!(slidesObj instanceof List<?> slides)) {
                        throw new BusinessException("slides 必须是数组");
                    }
                    if (slides.size() > MAX_SLIDES) {
                        throw new BusinessException("轮播最多 " + MAX_SLIDES + " 张");
                    }
                    int i = 0;
                    // 轮播可绑定章节：先收集，再一次性批量校验存在性与发布状态
                    Map<Integer, Long> boundChapterIds = new LinkedHashMap<>();
                    for (Object item : slides) {
                        i++;
                        if (!(item instanceof Map<?, ?> rawSlide)) {
                            throw new BusinessException("第 " + i + " 个轮播项格式不正确");
                        }
                        @SuppressWarnings("unchecked")
                        Map<String, Object> slide = (Map<String, Object>) rawSlide;
                        for (String key : slide.keySet()) {
                            if (!List.of("eyebrow", "title", "sub", "cover", "chapterId").contains(key)) {
                                throw new BusinessException("轮播第 " + i + " 项含未知字段「" + key + "」");
                            }
                        }
                        checkTexts(slide, "slides[" + i + "]", 60, 30, 100);
                        checkCover(slide.get("cover"), i);
                        Long chapterId = chapterIdOf(slide, i);
                        if (chapterId != null) {
                            boundChapterIds.put(i, chapterId);
                        }
                    }
                    checkBoundChapters(boundChapterIds);
                }
            }
            case "exhibition" -> {
                if (draft.containsKey("banner")) {
                    checkTexts(section(draft, "banner", true), "banner", 60, 30, 100);
                }
            }
            default -> throw new BusinessException("不支持的页面编码：" + pageCode);
        }
    }

    /** 轮播封面地址：留空走默认；填写时必须是 /files/ 或 http(s) 地址 */
    private void checkCover(Object cover, int index) {
        if (cover == null) {
            return;
        }
        if (!(cover instanceof String s)) {
            throw new BusinessException("轮播第 " + index + " 项 cover 必须是字符串");
        }
        if (!s.isBlank() && !s.startsWith("/files/") && !s.startsWith("http")) {
            throw new BusinessException("轮播第 " + index + " 项 cover 需为 /files/ 或 http(s) 地址");
        }
    }

    /** 读取轮播绑定的章节 ID：未配置或空白视为不绑定，数字字符串也接受 */
    private Long chapterIdOf(Map<String, Object> slide, int index) {
        Object value = slide.get("chapterId");
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            if (!StringUtils.hasText(text)) {
                return null;
            }
            try {
                return Long.valueOf(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException("轮播第 " + index + " 项 chapterId 格式不正确");
            }
        }
        throw new BusinessException("轮播第 " + index + " 项 chapterId 格式不正确");
    }

    /** 轮播绑定章节校验：一次批量查回，避免逐张轮播查库；不存在或未发布的章节不允许绑定 */
    private void checkBoundChapters(Map<Integer, Long> boundChapterIds) {
        if (boundChapterIds.isEmpty()) {
            return;
        }
        Map<Long, Chapter> chapters = chapterMapper.selectBatchIds(boundChapterIds.values()).stream()
                .collect(Collectors.toMap(Chapter::getId, chapter -> chapter));
        for (Map.Entry<Integer, Long> entry : boundChapterIds.entrySet()) {
            Chapter chapter = chapters.get(entry.getValue());
            if (chapter == null || chapter.getStatus() == null
                    || chapter.getStatus() != ContentStatus.PUBLISHED.getCode()) {
                throw new BusinessException("轮播绑定的章节不存在或未发布");
            }
        }
    }

    /** 取必填的子配置段，并确保是对象 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> section(Map<String, Object> draft, String key, boolean required) {
        Object value = draft.get(key);
        if (value == null) {
            if (required) {
                throw new BusinessException("缺少「" + key + "」配置段");
            }
            return Map.of();
        }
        if (!(value instanceof Map)) {
            throw new BusinessException("「" + key + "」必须是对象");
        }
        return (Map<String, Object>) value;
    }

    /** 文本字段长度校验：eyebrow / title / sub */
    private void checkTexts(Map<String, Object> section, String label, int eyebrowMax, int titleMax, int subMax) {
        checkLength(section, "eyebrow", label, eyebrowMax);
        checkLength(section, "title", label, titleMax);
        checkLength(section, "sub", label, subMax);
    }

    private void checkLength(Map<String, Object> section, String key, String label, int max) {
        Object value = section.get(key);
        if (value == null) {
            return;
        }
        if (!(value instanceof String s)) {
            throw new BusinessException(label + "." + key + " 必须是字符串");
        }
        if (s.length() > max) {
            throw new BusinessException(label + "." + key + " 不能超过 " + max + " 字");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException("页面配置序列化失败");
        }
    }
}
