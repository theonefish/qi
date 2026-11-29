package com.example.qi.module.product.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文创商品（ADM-15 / FR-13），对应表 cultural_product。
 * 仅承载图文展示与购买引导信息，不维护库存、订单、支付和售后数据。
 */
@Data
@TableName("cultural_product")
public class CulturalProduct {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 类别，来自 product_category 字典 */
    private Long categoryId;

    private String name;

    /** 简短介绍，用于列表展示 */
    private String brief;

    /** 详细介绍（富文本 HTML） */
    private String description;

    private String mainImageUrl;

    /** 图片组：逗号分隔的图片地址（独立表收益不大，图片仅用于展示） */
    private String images;

    /** 展示价格（选填，文本形式，避免价格缺失导致无法展示） */
    private String displayPrice;

    /** 外部购买链接，与 contact 至少配置一项 */
    private String purchaseUrl;

    /** 商家联系方式或购买说明 */
    private String contact;

    /** 图片来源与授权说明（发布必填） */
    private String imageAuthNote;

    private Integer sortOrder;

    /** 0 草稿 / 1 已发布 / 2 已下架（5.3） */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
