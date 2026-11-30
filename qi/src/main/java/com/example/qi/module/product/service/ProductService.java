package com.example.qi.module.product.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.qi.common.BusinessException;
import com.example.qi.common.ContentStatus;
import com.example.qi.module.artifact.entity.Artifact;
import com.example.qi.module.artifact.mapper.ArtifactMapper;
import com.example.qi.module.chapter.entity.Chapter;
import com.example.qi.module.chapter.mapper.ChapterMapper;
import com.example.qi.module.craft.entity.Craft;
import com.example.qi.module.craft.mapper.CraftMapper;
import com.example.qi.module.product.dto.ProductPageRequest;
import com.example.qi.module.product.dto.ProductSaveRequest;
import com.example.qi.module.product.entity.CulturalProduct;
import com.example.qi.module.product.entity.ProductCategory;
import com.example.qi.module.product.mapper.CulturalProductMapper;
import com.example.qi.module.product.mapper.ProductCategoryMapper;
import com.example.qi.module.publish.entity.PublishRecord;
import com.example.qi.module.publish.service.PublishRecordService;
import com.example.qi.module.relation.dto.RelationSaveRequest;
import com.example.qi.module.relation.entity.ContentRelation;
import com.example.qi.module.relation.service.RelationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 文创商品业务（ADM-15 / FR-13 / 5.5）。
 * 只处理商品图文与购买引导；库存、订单、支付、物流、售后均不在本系统内。
 * 发布流程与藏品一致：插入“发布中”记录 → 更新内容 → 标记成功/失败，失败不改变线上状态。
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    /** 小程序端商品视图：与前端字段一一对应，images 已解析为数组 */
    public record AppProductView(Long id, Long categoryId, String categoryName, String name, String brief,
                                 String description, String mainImageUrl, List<String> images,
                                 String displayPrice, String purchaseUrl, String contact,
                                 String imageAuthNote, Integer sortOrder) {
    }

    /** 小程序关联卡（5.4 / FR-13：仅有效目标） */
    public record RelationCard(String targetType, Long targetId, String name, String image) {
    }

    public record AppProductDetail(AppProductView product, List<RelationCard> relations) {
    }

    /** 后台详情：保留原始实体，便于表单回填与关联维护 */
    public record ProductDetail(CulturalProduct product, String categoryName, List<String> images,
                                List<ContentRelation> relations) {
    }

    private final CulturalProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ChapterMapper chapterMapper;
    private final CraftMapper craftMapper;
    private final ArtifactMapper artifactMapper;
    private final RelationService relationService;
    private final PublishRecordService publishRecordService;
    private final ObjectMapper objectMapper;

    // ---------------- 小程序端 ----------------

    /**
     * 小程序商品列表：仅返回已发布商品，按展示顺序、创建时间排序。
     * 只取列表需要的字段，避免把详细介绍等大字段带进列表响应。
     */
    public Page<CulturalProduct> appPage(long pageNum, long pageSize, Long categoryId) {
        return productMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<CulturalProduct>lambdaQuery()
                        .select(CulturalProduct::getId, CulturalProduct::getCategoryId, CulturalProduct::getName,
                                CulturalProduct::getBrief, CulturalProduct::getMainImageUrl,
                                CulturalProduct::getDisplayPrice, CulturalProduct::getSortOrder)
                        .eq(CulturalProduct::getStatus, ContentStatus.PUBLISHED.getCode())
                        .eq(categoryId != null, CulturalProduct::getCategoryId, categoryId)
                        .orderByAsc(CulturalProduct::getSortOrder)
                        .orderByDesc(CulturalProduct::getCreateTime));
    }

    /** 小程序商品详情：已下架或不存在时统一抛出，前端落到空态（6.13） */
    public AppProductDetail appDetail(Long id) {
        CulturalProduct product = productMapper.selectById(id);
        if (product == null || product.getStatus() != ContentStatus.PUBLISHED.getCode()) {
            throw new BusinessException(404, "商品不存在或已下架");
        }
        ProductCategory category = categoryMapper.selectById(product.getCategoryId());
        AppProductView view = new AppProductView(
                product.getId(), product.getCategoryId(),
                category == null ? null : category.getName(),
                product.getName(), product.getBrief(), product.getDescription(),
                product.getMainImageUrl(), splitImages(product.getImages()),
                product.getDisplayPrice(), product.getPurchaseUrl(), product.getContact(),
                product.getImageAuthNote(), product.getSortOrder());
        return new AppProductDetail(view, assembleRelations(id));
    }

    /** 小程序类别筛选项：只返回实际存在已发布商品的类别（不虚构空分类） */
    public List<ProductCategory> appCategories() {
        List<Object> usedIds = productMapper.selectObjs(new QueryWrapper<CulturalProduct>()
                .select("DISTINCT category_id")
                .eq("status", ContentStatus.PUBLISHED.getCode()));
        Set<Long> ids = new HashSet<>();
        for (Object id : usedIds) {
            if (id instanceof Long l) {
                ids.add(l);
            }
        }
        return categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                        .orderByAsc(ProductCategory::getSortOrder)
                        .orderByAsc(ProductCategory::getId))
                .stream().filter(c -> ids.contains(c.getId())).toList();
    }

    // ---------------- 后台 ----------------

    public Page<CulturalProduct> adminPage(ProductPageRequest request) {
        return productMapper.selectPage(new Page<>(request.getPageNum(), request.getPageSize()),
                Wrappers.<CulturalProduct>lambdaQuery()
                        .like(StringUtils.hasText(request.getName()), CulturalProduct::getName, request.getName())
                        .eq(request.getCategoryId() != null, CulturalProduct::getCategoryId, request.getCategoryId())
                        .eq(request.getStatus() != null, CulturalProduct::getStatus, request.getStatus())
                        .orderByAsc(CulturalProduct::getSortOrder)
                        .orderByDesc(CulturalProduct::getCreateTime));
    }

    public ProductDetail adminDetail(Long id) {
        CulturalProduct product = requireProduct(id);
        ProductCategory category = categoryMapper.selectById(product.getCategoryId());
        return new ProductDetail(product, category == null ? null : category.getName(),
                splitImages(product.getImages()), relationService.listBySource("product", id));
    }

    public Long save(ProductSaveRequest request) {
        requireCategory(request.getCategoryId());
        CulturalProduct product = new CulturalProduct();
        copyProperties(request, product);
        if (request.getId() == null) {
            product.setStatus(ContentStatus.DRAFT.getCode());
            productMapper.insert(product);
            return product.getId();
        }
        requireProduct(request.getId());
        product.setId(request.getId());
        // 显式 set 全部可编辑字段：MyBatis-Plus 的 updateById 默认跳过 null，
        // 会导致清空图片组（joinImages 返回 null）等操作不生效，旧值继续在小程序展示
        productMapper.update(null, Wrappers.<CulturalProduct>lambdaUpdate()
                .eq(CulturalProduct::getId, request.getId())
                .set(CulturalProduct::getCategoryId, product.getCategoryId())
                .set(CulturalProduct::getName, product.getName())
                .set(CulturalProduct::getBrief, product.getBrief())
                .set(CulturalProduct::getDescription, product.getDescription())
                .set(CulturalProduct::getMainImageUrl, product.getMainImageUrl())
                .set(CulturalProduct::getImages, product.getImages())
                .set(CulturalProduct::getDisplayPrice, product.getDisplayPrice())
                .set(CulturalProduct::getPurchaseUrl, product.getPurchaseUrl())
                .set(CulturalProduct::getContact, product.getContact())
                .set(CulturalProduct::getImageAuthNote, product.getImageAuthNote())
                .set(CulturalProduct::getSortOrder, product.getSortOrder()));
        return product.getId();
    }

    /** 发布（5.2 校验 + 7.14 发布记录） */
    public PublishRecord publish(Long id, String modifySummary) {
        CulturalProduct product = requireProduct(id);
        validateForPublish(product);
        PublishRecord record = publishRecordService.createPublishing(
                "content", null, "product", id, modifySummary, toJson(product));
        try {
            // 内容更新放独立事务：与发布记录的创建/收尾解耦，失败不留永久「发布中」
            publishRecordService.runInTransaction(() -> {
                product.setStatus(ContentStatus.PUBLISHED.getCode());
                productMapper.updateById(product);
            });
            publishRecordService.finish(record, true, null);
            return record;
        } catch (Exception e) {
            publishRecordService.finish(record, false, e.getMessage());
            throw e;
        }
    }

    public void offShelf(Long id) {
        CulturalProduct product = requireProduct(id);
        product.setStatus(ContentStatus.OFF_SHELF.getCode());
        productMapper.updateById(product);
    }

    /** 删除商品：级联清理商品关联（逻辑删除，错建的商品可移除） */
    @Transactional
    public void delete(Long id) {
        requireProduct(id);
        relationService.deleteBySource("product", id);
        relationService.deleteByTarget("product", id);
        productMapper.deleteById(id);
    }

    /** 保存关联（ADM-09）：商品可关联藏品、工艺或章节，均为选填 */
    public void setRelations(Long id, RelationSaveRequest request) {
        requireProduct(id);
        List<ContentRelation> relations = new ArrayList<>();
        if (request.getTargets() != null) {
            for (RelationSaveRequest.TargetItem item : request.getTargets()) {
                ContentRelation relation = new ContentRelation();
                relation.setTargetType(item.getTargetType());
                relation.setTargetId(item.getTargetId());
                relations.add(relation);
            }
        }
        relationService.setRelations("product", id, relations);
    }

    // ---------------- 内部方法 ----------------

    /** 组装有效关联卡：目标不存在或未发布时跳过，前台不产生死链 */
    private List<RelationCard> assembleRelations(Long productId) {
        List<RelationCard> cards = new ArrayList<>();
        for (ContentRelation relation : relationService.listBySource("product", productId)) {
            switch (relation.getTargetType()) {
                case "chapter" -> {
                    Chapter chapter = chapterMapper.selectById(relation.getTargetId());
                    if (chapter != null && chapter.getStatus() == ContentStatus.PUBLISHED.getCode()) {
                        cards.add(new RelationCard("chapter", chapter.getId(), chapter.getTitle(), chapter.getCoverUrl()));
                    }
                }
                case "craft" -> {
                    Craft craft = craftMapper.selectById(relation.getTargetId());
                    if (craft != null && craft.getStatus() == ContentStatus.PUBLISHED.getCode()) {
                        cards.add(new RelationCard("craft", craft.getId(), craft.getName(), null));
                    }
                }
                case "artifact" -> {
                    Artifact artifact = artifactMapper.selectById(relation.getTargetId());
                    if (artifact != null && artifact.getStatus() == ContentStatus.PUBLISHED.getCode()) {
                        cards.add(new RelationCard("artifact", artifact.getId(), artifact.getName(),
                                artifact.getMainImageUrl()));
                    }
                }
                default -> {
                }
            }
        }
        return cards;
    }

    /** 发布前校验（5.2）：名称、类别、主图、商品介绍、图片来源/授权、至少一种购买方式 */
    private void validateForPublish(CulturalProduct product) {
        if (!StringUtils.hasText(product.getName()) || product.getCategoryId() == null
                || !StringUtils.hasText(product.getMainImageUrl())
                || !StringUtils.hasText(product.getImageAuthNote())) {
            throw new BusinessException("发布条件不满足：商品名称、类别、主图、图片来源与授权说明必填（5.2）");
        }
        if (!StringUtils.hasText(product.getBrief()) && !StringUtils.hasText(product.getDescription())) {
            throw new BusinessException("发布条件不满足：商品介绍必填（5.2）");
        }
        String purchaseUrl = trimToNull(product.getPurchaseUrl());
        boolean hasUrl = purchaseUrl != null;
        boolean hasContact = StringUtils.hasText(product.getContact());
        if (!hasUrl && !hasContact) {
            throw new BusinessException("发布条件不满足：至少配置一种有效购买方式（外部链接或商家联系方式）");
        }
        if (hasUrl && !isHttpUrl(purchaseUrl)) {
            throw new BusinessException("购买链接格式不正确，需以 http:// 或 https:// 开头");
        }
    }

    private boolean isHttpUrl(String url) {
        return url.startsWith("http://") || url.startsWith("https://");
    }

    private CulturalProduct requireProduct(Long id) {
        CulturalProduct product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException("文创商品不存在");
        }
        return product;
    }

    private void requireCategory(Long categoryId) {
        if (categoryId == null) {
            throw new BusinessException("请选择商品类别");
        }
        if (categoryMapper.selectById(categoryId) == null) {
            throw new BusinessException("商品类别不存在，请先在类别字典中维护");
        }
    }

    private void copyProperties(ProductSaveRequest request, CulturalProduct product) {
        product.setCategoryId(request.getCategoryId());
        product.setName(request.getName());
        product.setBrief(request.getBrief());
        product.setDescription(request.getDescription());
        product.setMainImageUrl(request.getMainImageUrl());
        product.setImages(joinImages(request.getImages()));
        product.setDisplayPrice(request.getDisplayPrice());
        product.setPurchaseUrl(trimToNull(request.getPurchaseUrl()));
        product.setContact(request.getContact());
        product.setImageAuthNote(request.getImageAuthNote());
        product.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
    }

    /** 购买链接去空白：纯空白统一存 null，避免「看起来有链接」却打不开 */
    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /** 图片组序列化：空值统一存 null，避免出现空串分段 */
    private String joinImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        String joined = images.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .collect(Collectors.joining(","));
        return joined.isEmpty() ? null : joined;
    }

    /** 图片组反序列化：过滤空分段，供前端直接渲染 */
    private List<String> splitImages(String images) {
        if (!StringUtils.hasText(images)) {
            return List.of();
        }
        return Arrays.stream(images.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private String toJson(CulturalProduct product) {
        try {
            return objectMapper.writeValueAsString(product);
        } catch (Exception e) {
            throw new BusinessException("生成发布快照失败");
        }
    }
}
