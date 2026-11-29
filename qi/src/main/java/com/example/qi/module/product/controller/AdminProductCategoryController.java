package com.example.qi.module.product.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.qi.common.Result;
import com.example.qi.module.product.entity.ProductCategory;
import com.example.qi.module.product.mapper.ProductCategoryMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 文创商品类别字典维护（ADM-15）。
 * 与藏品类别同口径：受控字典，后台维护、表单下拉选择。
 */
@RestController
@RequestMapping("/admin/product-categories")
@RequiredArgsConstructor
public class AdminProductCategoryController {

    private final ProductCategoryMapper categoryMapper;

    public record CategorySaveRequest(@NotBlank(message = "类别名称不能为空") String name) {
    }

    @GetMapping
    public Result<List<ProductCategory>> list() {
        return Result.ok(categoryMapper.selectList(Wrappers.<ProductCategory>lambdaQuery()
                .orderByAsc(ProductCategory::getSortOrder)
                .orderByAsc(ProductCategory::getId)));
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody CategorySaveRequest request) {
        ProductCategory category = new ProductCategory();
        category.setName(request.name());
        category.setSortOrder(0);
        categoryMapper.insert(category);
        return Result.ok(category.getId());
    }
}
