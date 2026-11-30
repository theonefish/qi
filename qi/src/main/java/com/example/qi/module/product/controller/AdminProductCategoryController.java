package com.example.qi.module.product.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.BusinessException;
import com.example.qi.common.Result;
import com.example.qi.module.product.entity.CulturalProduct;
import com.example.qi.module.product.entity.ProductCategory;
import com.example.qi.module.product.mapper.CulturalProductMapper;
import com.example.qi.module.product.mapper.ProductCategoryMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 文创商品类别字典维护（ADM-15）：列表、新增、编辑、删除。
 * 与藏品类别同口径：受控字典，删除前校验是否仍有商品使用该类别。
 */
@RestController
@RequestMapping("/admin/product-categories")
@RequiredArgsConstructor
public class AdminProductCategoryController {

    private final ProductCategoryMapper categoryMapper;
    private final CulturalProductMapper productMapper;

    public record CategorySaveRequest(@NotBlank(message = "类别名称不能为空") String name,
                                      Integer sortOrder) {
    }

    @GetMapping
    public Result<List<ProductCategory>> list() {
        return Result.ok(categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .orderByAsc(ProductCategory::getSortOrder)
                .orderByAsc(ProductCategory::getId)));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody CategorySaveRequest request) {
        String name = request.name().trim();
        ensureNameAvailable(name, null);
        ProductCategory category = new ProductCategory();
        category.setName(name);
        category.setSortOrder(normalizeSortOrder(request.sortOrder()));
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException e) {
            // 逻辑删除的类别仍占用唯一索引，selectCount 查不到，这里兜底成可读提示
            throw new BusinessException("类别名称已存在（含已删除的类别）");
        }
        return Result.ok(category.getId());
    }

    /** 编辑类别名称与排序 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest request) {
        ProductCategory category = requireCategory(id);
        String name = request.name().trim();
        ensureNameAvailable(name, id);
        category.setName(name);
        category.setSortOrder(normalizeSortOrder(request.sortOrder()));
        try {
            categoryMapper.updateById(category);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("类别名称已存在（含已删除的类别）");
        }
        return Result.ok();
    }

    /** 删除类别：仍被商品使用时拒绝，提示先调整商品类别 */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        requireCategory(id);
        Long usedCount = productMapper.selectCount(
                Wrappers.<CulturalProduct>lambdaQuery().eq(CulturalProduct::getCategoryId, id));
        if (usedCount != null && usedCount > 0) {
            throw new BusinessException("该类别下还有 " + usedCount + " 件商品，请先调整商品类别再删除");
        }
        categoryMapper.deleteById(id);
        return Result.ok();
    }

    private ProductCategory requireCategory(Long id) {
        ProductCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(404, "类别不存在");
        }
        return category;
    }

    /** 类别名称不能重复（编辑时排除自身） */
    private void ensureNameAvailable(String name, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getName, name)
                .ne(excludeId != null, ProductCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("类别名称已存在");
        }
    }

    private int normalizeSortOrder(Integer sortOrder) {
        return sortOrder == null || sortOrder < 0 ? 0 : sortOrder;
    }
}
