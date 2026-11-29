package com.example.qi.module.page.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序页面配置（ADM-12/13/14），对应表 page_config。
 * 草稿与线上分离：草稿可随意改，发布时整体替换 online_config 并递增 online_version；
 * 历史版本走 publish_record（recordType=page、page_code=页面编码）。
 */
@Data
@TableName("page_config")
public class PageConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 页面编码：index / exhibition */
    private String pageCode;

    private String pageName;

    /** 草稿配置（JSON 字符串，字段白名单见 PageConfigService 校验） */
    private String draftConfig;

    /** 当前线上配置（JSON 字符串） */
    private String onlineConfig;

    /** 当前线上版本号，从 v1 递增 */
    private Integer onlineVersion;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
