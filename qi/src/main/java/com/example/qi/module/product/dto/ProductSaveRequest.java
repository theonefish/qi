package com.example.qi.module.product.dto;

import lombok.Data;

import java.util.List;

/**
 * 文创商品保存请求（ADM-15）。
 * 草稿阶段允许字段不完整，必填项在发布校验（5.2）时统一检查。
 */
@Data
public class ProductSaveRequest {

    private Long id;

    private Long categoryId;

    private String name;

    /** 简短介绍（列表展示） */
    private String brief;

    /** 详细介绍（富文本 HTML） */
    private String description;

    private String mainImageUrl;

    /** 图片组地址列表 */
    private List<String> images;

    /** 展示价格（选填） */
    private String displayPrice;

    /** 外部购买链接（与 contact 至少配置一项） */
    private String purchaseUrl;

    /** 商家联系方式或购买说明 */
    private String contact;

    /** 图片来源与授权说明（发布必填） */
    private String imageAuthNote;

    private Integer sortOrder;
}
