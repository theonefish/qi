package com.example.qi.module.page.controller;

import com.example.qi.common.Result;
import com.example.qi.module.page.service.PageConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 小程序页面配置接口：仅返回已发布（线上）配置；
 * 从未发布过的页面返回 data=null，前端按「接口优先、静态默认兜底」渲染。
 */
@RestController
@RequestMapping("/app/page-configs")
@RequiredArgsConstructor
public class AppPageConfigController {

    private final PageConfigService pageConfigService;

    @GetMapping("/{pageCode}")
    public Result<Map<String, Object>> view(@PathVariable String pageCode) {
        return Result.ok(pageConfigService.appView(pageCode));
    }
}
