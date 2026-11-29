package com.example.qi.module.product.dto;

import lombok.Data;

/**
 * 后台文创商品分页查询条件（ADM-15：名称查询、类别筛选、状态筛选）。
 */
@Data
public class ProductPageRequest {

    private long pageNum = 1;

    private long pageSize = 10;

    private Long categoryId;

    private String name;

    /** 0 草稿 / 1 已发布 / 2 已下架 */
    private Integer status;
}
