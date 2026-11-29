package com.example.qi.module.feedback.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员回复反馈请求：回复后反馈状态置为已回复。
 */
@Data
public class FeedbackReplyRequest {

    @NotBlank(message = "回复内容不能为空")
    @Size(max = 500, message = "回复内容需在 500 字以内")
    private String reply;
}
