package com.example.qi.module.feedback.controller;

import com.example.qi.common.Result;
import com.example.qi.module.feedback.dto.FeedbackSubmitRequest;
import com.example.qi.module.feedback.service.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序意见反馈（FR-12 补充）：提交反馈、查看自己的反馈与回复。
 * 全部匿名（anonymousId 前端生成并长期保存）。
 */
@RestController
@RequestMapping("/app/feedback")
@RequiredArgsConstructor
public class AppFeedbackController {

    private final FeedbackService feedbackService;

    /** 提交反馈：内容 10-1000 字，联系方式选填 */
    @PostMapping
    public Result<Long> submit(@Valid @RequestBody FeedbackSubmitRequest request) {
        return Result.ok(feedbackService.submit(request.getAnonymousId(),
                request.getContact(), request.getContent()));
    }

    /** 我的反馈列表（含管理员回复），时间倒序 */
    @GetMapping
    public Result<List<FeedbackService.AppFeedbackView>> myFeedbacks(
            @RequestParam String anonymousId) {
        return Result.ok(feedbackService.listByAnonymous(anonymousId));
    }
}
