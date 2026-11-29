package com.example.qi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Web 全局配置：后台前端跨域 + 本地媒体文件静态映射。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${file.storage-dir}")
    private String storageDir;

    /**
     * CORS 白名单（P2 上线整改）：从配置读取，默认只放开本机开发地址，
     * 不再 allowedOriginPatterns("*") 放任任意站点携带凭证调后台接口。
     * 局域网 IP 调试或生产部署时通过配置覆盖：application.yml 的
     * app.cors.allowed-origin-patterns，或环境变量 APP_CORS_ALLOWED_ORIGIN_PATTERNS
     * （逗号分隔，如 https://admin.example.com,http://192.168.1.8:5173）。
     */
    @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}")
    private List<String> corsAllowedOriginPatterns;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(corsAllowedOriginPatterns.toArray(new String[0]))
                .allowedMethods("*")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    /** 本地磁盘存储映射为 /files/** 访问地址（9.1 部署与存储口径） */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + storageDir);
    }
}
