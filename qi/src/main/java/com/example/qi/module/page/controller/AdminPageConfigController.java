package com.example.qi.module.page.controller;

import com.example.qi.common.Result;
import com.example.qi.module.page.service.PageConfigService;
import com.example.qi.module.publish.entity.PublishRecord;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 页面配置后台接口（ADM-12/13/14）：草稿保存、发布、版本记录、快照查看与回滚。
 * 页面级发布与内容发布共用 publish_record（recordType=page），版本按 page_code 独立递增（7.15.7）。
 */
@RestController
@RequestMapping("/admin/page-configs")
@RequiredArgsConstructor
public class AdminPageConfigController {

    private final PageConfigService pageConfigService;

    /** 页面配置清单（已知页面全部返回，未初始化的给空草稿占位） */
    @GetMapping
    public Result<List<PageConfigService.PageOverview>> list() {
        return Result.ok(pageConfigService.listAll());
    }

    /** 单页配置：草稿 + 线上概览 */
    @GetMapping("/{pageCode}")
    public Result<PageConfigService.PageOverview> get(@PathVariable String pageCode) {
        return Result.ok(pageConfigService.adminGet(pageCode));
    }

    /** 保存草稿（7.13 字段白名单校验不通过直接拒绝） */
    @PutMapping("/{pageCode}/draft")
    public Result<Void> saveDraft(@PathVariable String pageCode,
                                  @RequestBody Map<String, Object> draft) {
        pageConfigService.saveDraft(pageCode, draft);
        return Result.ok();
    }

    /** 发布草稿：修改说明必填，记入发布记录（7.14） */
    @PostMapping("/{pageCode}/publish")
    public Result<PublishRecord> publish(@PathVariable String pageCode,
                                         @Valid @RequestBody PageConfigService.PublishBody request) {
        return Result.ok(pageConfigService.publish(pageCode, request.modifySummary()));
    }

    /** 版本记录（仅查看 + 回滚入口） */
    @GetMapping("/{pageCode}/publish-records")
    public Result<List<PublishRecord>> versions(@PathVariable String pageCode) {
        return Result.ok(pageConfigService.versions(pageCode));
    }

    /** 回滚到指定版本：快照写回草稿并作为新版本发布 */
    @PostMapping("/{pageCode}/rollback")
    public Result<PublishRecord> rollback(@PathVariable String pageCode,
                                          @Valid @RequestBody PageConfigService.RollbackBody request) {
        return Result.ok(pageConfigService.rollback(pageCode, request.targetVersion(), request.modifySummary()));
    }
}
