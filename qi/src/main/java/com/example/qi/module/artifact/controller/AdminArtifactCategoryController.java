package com.example.qi.module.artifact.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.BusinessException;
import com.example.qi.common.Result;
import com.example.qi.module.artifact.entity.Artifact;
import com.example.qi.module.artifact.entity.ArtifactCategory;
import com.example.qi.module.artifact.mapper.ArtifactCategoryMapper;
import com.example.qi.module.artifact.mapper.ArtifactMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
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
 * 藏品类别字典维护（D-27）：列表、新增、编辑、删除。
 * 删除前校验是否仍有藏品使用该类别，避免藏品类别变成空值。
 */
@RestController
@RequestMapping("/admin/artifact-categories")
@RequiredArgsConstructor
public class AdminArtifactCategoryController {

    private final ArtifactCategoryMapper categoryMapper;
    private final ArtifactMapper artifactMapper;

    public record CategorySaveRequest(@NotBlank(message = "类别名称不能为空") String name,
                                      Integer sortOrder) {
    }

    @GetMapping
    public Result<List<ArtifactCategory>> list() {
        return Result.ok(categoryMapper.selectList(Wrappers.<ArtifactCategory>lambdaQuery()
                .orderByAsc(ArtifactCategory::getSortOrder)
                .orderByAsc(ArtifactCategory::getId)));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody CategorySaveRequest request) {
        String name = request.name().trim();
        ensureNameAvailable(name, null);
        ArtifactCategory category = new ArtifactCategory();
        category.setName(name);
        category.setSortOrder(normalizeSortOrder(request.sortOrder()));
        categoryMapper.insert(category);
        return Result.ok(category.getId());
    }

    /** 编辑类别名称与排序 */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest request) {
        ArtifactCategory category = requireCategory(id);
        String name = request.name().trim();
        ensureNameAvailable(name, id);
        category.setName(name);
        category.setSortOrder(normalizeSortOrder(request.sortOrder()));
        categoryMapper.updateById(category);
        return Result.ok();
    }

    /** 删除类别：仍被藏品使用时拒绝，提示先调整藏品类别 */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        requireCategory(id);
        Long usedCount = artifactMapper.selectCount(
                Wrappers.<Artifact>lambdaQuery().eq(Artifact::getCategoryId, id));
        if (usedCount != null && usedCount > 0) {
            throw new BusinessException("该类别下还有 " + usedCount + " 件藏品，请先调整藏品类别再删除");
        }
        categoryMapper.deleteById(id);
        return Result.ok();
    }

    private ArtifactCategory requireCategory(Long id) {
        ArtifactCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(404, "类别不存在");
        }
        return category;
    }

    /** 类别名称不能重复（编辑时排除自身） */
    private void ensureNameAvailable(String name, Long excludeId) {
        Long count = categoryMapper.selectCount(Wrappers.<ArtifactCategory>lambdaQuery()
                .eq(ArtifactCategory::getName, name)
                .ne(excludeId != null, ArtifactCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("类别名称已存在");
        }
    }

    private int normalizeSortOrder(Integer sortOrder) {
        return sortOrder == null || sortOrder < 0 ? 0 : sortOrder;
    }
}
