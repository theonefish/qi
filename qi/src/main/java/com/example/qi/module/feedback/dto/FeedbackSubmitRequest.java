package com.example.qi.module.feedback.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 访客提交意见反馈请求。content 去空白后 10-1000 字，contact 选填 ≤100。
 * anonymousId 与 feedback.anonymous_id 列宽（64）及前端 UUID 格式对齐，避免超长入库报 500。
 */
@Data
public class FeedbackSubmitRequest {

    @NotBlank(message = "缺少匿名标识")
    @Size(max = 64, message = "匿名标识过长")
    @Pattern(regexp = "[0-9a-zA-Z_-]+", message = "匿名标识格式不正确")
    private String anonymousId;

    @Size(max = 100, message = "联系方式过长")
    private String contact;

    @NotBlank(message = "反馈内容不能为空")
    @Size(min = 10, max = 1000, message = "反馈内容需在 10-1000 字之间")
    private String content;
}
