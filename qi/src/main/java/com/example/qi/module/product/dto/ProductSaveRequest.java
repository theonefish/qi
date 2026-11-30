package com.example.qi.module.product.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 文创商品保存请求（ADM-15）。
 * 草稿阶段允许字段不完整，必填项在发布校验（5.2）时统一检查；
 * 各字段长度与 cultural_product 表列宽对齐，避免超长入库报 500。
 */
@Data
public class ProductSaveRequest {

    private Long id;

    private Long categoryId;

    @Size(max = 100, message = "商品名称不能超过 100 字")
    private String name;

    /** 简短介绍（列表展示） */
    @Size(max = 300, message = "简短介绍不能超过 300 字")
    private String brief;

    /** 详细介绍（富文本 HTML） */
    private String description;

    @Size(max = 500, message = "主图地址不能超过 500 字符")
    private String mainImageUrl;

    /** 图片组地址列表 */
    private List<@Size(max = 500, message = "图片地址不能超过 500 字符") String> images;

    /** 展示价格（选填） */
    @Size(max = 50, message = "展示价格不能超过 50 字符")
    private String displayPrice;

    /** 外部购买链接（与 contact 至少配置一项） */
    @Size(max = 500, message = "购买链接不能超过 500 字符")
    private String purchaseUrl;

    /** 商家联系方式或购买说明 */
    @Size(max = 200, message = "联系方式不能超过 200 字")
    private String contact;

    /** 图片来源与授权说明（发布必填） */
    @Size(max = 500, message = "授权说明不能超过 500 字")
    private String imageAuthNote;

    private Integer sortOrder;
}
