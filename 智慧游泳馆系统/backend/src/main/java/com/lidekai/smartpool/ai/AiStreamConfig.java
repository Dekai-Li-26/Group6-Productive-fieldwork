package com.lidekai.smartpool.ai;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

/**
 * SSE 流式输出配置。
 *
 * Spring Framework 7.1 的 ServletServerHttpResponse.getBody() 默认返回一个忽略 flush() 的包装流
 * （spring.http.response.flush.enabled 默认为 false），导致 StreamingResponseBody 里每次写出后的
 * flush 不生效，delta 片段全被缓冲到请求结束才一次性发给浏览器——页面看起来就是“整段出现”，不是逐字流式。
 *
 * 该开关由 Spring 的 SpringProperties 读取（系统属性，不是 application.yml 配置），在启动时设置即可。
 * 设置后 Spring 直接返回 Servlet 输出流，SseWriter 每次写出后的 flush 会立即把 delta 推给前端。
 */
@Configuration
public class AiStreamConfig {

    private static final Logger log = LoggerFactory.getLogger(AiStreamConfig.class);

    public static final String FLUSH_ENABLED_PROPERTY = "spring.http.response.flush.enabled";

    @PostConstruct
    public void enableResponseFlush() {
        System.setProperty(FLUSH_ENABLED_PROPERTY, "true");
        log.info("AI 助手 SSE 流式输出：已设置 {} = true（每次 delta 立即 flush）", FLUSH_ENABLED_PROPERTY);
    }
}
