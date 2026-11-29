package com.example.qi.module.feedback.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 意见反馈（FR-12 补充）：访客提交，管理员查看与回复。
 * 无发布/审核流程；管理员删除为物理删除。
 */
@Data
@TableName("feedback")
public class Feedback {

    /** 0 待处理 / 1 已回复 */
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_REPLIED = 1;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String anonymousId;

    /** 联系方式（选填） */
    private String contact;

    /** 反馈内容（10-1000 字） */
    private String content;

    /** 管理员回复（回复后 status=1） */
    private String reply;

    /** 0 待处理 / 1 已回复 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
