package com.example.qi.module.product.controller;

import com.example.qi.common.PageResult;
import com.example.qi.common.Result;
import com.example.qi.module.product.entity.CulturalProduct;
import com.example.qi.module.product.entity.ProductCategory;
import com.example.qi.module.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序端文创商品接口（FR-13）：匿名访问，仅返回已发布商品（5.3）。
 */
@RestController
@RequestMapping("/app/products")
@RequiredArgsConstructor
public class AppProductController {

    private final ProductService productService;

    /** 商品列表：默认全部已发布，支持类别筛选，按展示顺序排序 */
    @GetMapping
    public Result<PageResult<CulturalProduct>> list(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) Long categoryId) {
        return Result.ok(PageResult.of(productService.appPage(pageNum, pageSize, categoryId)));
    }

    /** 商品详情：类别名称 + 图片组 + 有效关联卡；已下架不可见 */
    @GetMapping("/{id}")
    public Result<ProductService.AppProductDetail> detail(@PathVariable Long id) {
        return Result.ok(productService.appDetail(id));
    }

    /** 类别筛选项：仅展示实际存在已发布商品的类别 */
    @GetMapping("/categories")
    public Result<List<ProductCategory>> categories() {
        return Result.ok(productService.appCategories());
    }
}
