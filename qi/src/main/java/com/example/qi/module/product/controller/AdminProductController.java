package com.example.qi.module.product.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.qi.common.PageResult;
import com.example.qi.common.Result;
import com.example.qi.module.product.dto.ProductPageRequest;
import com.example.qi.module.product.dto.ProductSaveRequest;
import com.example.qi.module.product.dto.PublishRequest;
import com.example.qi.module.product.entity.CulturalProduct;
import com.example.qi.module.product.service.ProductService;
import com.example.qi.module.publish.entity.PublishRecord;
import com.example.qi.module.publish.service.PublishRecordService;
import com.example.qi.module.relation.dto.RelationSaveRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台文创商品管理（ADM-15）：增删改查、发布、下架与关联维护。
 */
@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;
    private final PublishRecordService publishRecordService;

    @GetMapping
    public Result<PageResult<CulturalProduct>> page(ProductPageRequest request) {
        Page<CulturalProduct> page = productService.adminPage(request);
        return Result.ok(PageResult.of(page));
    }

    @GetMapping("/{id}")
    public Result<ProductService.ProductDetail> detail(@PathVariable Long id) {
        return Result.ok(productService.adminDetail(id));
    }

    @PostMapping
    public Result<Long> save(@Valid @RequestBody ProductSaveRequest request) {
        return Result.ok(productService.save(request));
    }

    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody ProductSaveRequest request) {
        request.setId(id);
        return Result.ok(productService.save(request));
    }

    /** 保存关联列表（ADM-09）：藏品 / 工艺 / 章节，均为选填 */
    @PutMapping("/{id}/relations")
    public Result<Void> setRelations(@PathVariable Long id, @Valid @RequestBody RelationSaveRequest request) {
        productService.setRelations(id, request);
        return Result.ok();
    }

    /** 发布（5.2 校验 + 7.14 发布记录） */
    @PostMapping("/{id}/publish")
    public Result<PublishRecord> publish(@PathVariable Long id, @Valid @RequestBody PublishRequest request) {
        return Result.ok(productService.publish(id, request.getModifySummary()));
    }

    @PostMapping("/{id}/off-shelf")
    public Result<Void> offShelf(@PathVariable Long id) {
        productService.offShelf(id);
        return Result.ok();
    }

    /** 删除商品（逻辑删除）：错建的商品可移除，关联一并清理 */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }

    /** 该商品的发布记录（仅查看，不提供回滚，D-23） */
    @GetMapping("/{id}/publish-records")
    public Result<?> publishRecords(@PathVariable Long id) {
        return Result.ok(publishRecordService.listByObject("product", id));
    }

    /** 内容发布记录统一查询（ADM-13） */
    @GetMapping("/publish-records")
    public Result<PageResult<PublishRecord>> publishRecordPage(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) String objectType,
            @RequestParam(required = false) String keyword) {
        return Result.ok(PageResult.of(
                publishRecordService.pageContentRecords(pageNum, pageSize, objectType, keyword)));
    }
}
