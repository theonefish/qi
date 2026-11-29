package com.example.qi.module.chapter.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 一键创建分支剧情（分支叙事 · 向导提交）。
 * 一次请求完成：建分支节点、建选项、接上前序节点、可选地把各路线末端汇合到指定节点，
 * 由服务端在一个事务内完成，避免前端多次调用留下的半成品数据。
 */
@Data
public class BranchCreateRequest {

    /** 分叉位置：在该节点之后插入分支；为空表示从章节开头分叉 */
    private Long anchorNodeId;

    /** 分支节点标题 */
    @NotBlank
    private String title;

    /** 引导文案（小程序按钮卡片上方提示语） */
    private String content;

    /** 汇合点：各选项路线末端的节点统一指向它；为空表示不做汇合处理 */
    private Long mergeNodeId;

    /** 分支选项，至少两个 */
    @Valid
    @NotEmpty
    private List<ChoiceItem> choices;

    @Data
    public static class ChoiceItem {

        /** 按钮文案 */
        @NotBlank
        private String label;

        /** 点击后进入的节点 */
        @NotNull
        private Long targetNodeId;
    }
}
