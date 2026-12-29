package com.lidekai.smartpool.ai;

import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * AI 助手模型配置。
 * - 密钥只读后端环境变量 OPENAI_API_KEY，模型名读 OPENAI_MODEL（也读不到时用 ai.model 配置），
 *   两者都不写进 application.yml、源码、日志或前端。
 * - 没有配置密钥或模型名时，应用照常启动（登录、预约等业务不受影响），
 *   调用 AI 接口时返回明确的失败提示（fault 事件），不会编造回答。
 * - 不使用 Spring AI starter 的自动配置，直接手工创建 OpenAiChatModel + ChatClient，
 *   避免缺少密钥时整个应用启动失败。
 */
@Configuration
public class AiModelConfig {

    /**
     * 模型服务地址（OpenAI 兼容的 Chat Completions，含 /v1）和模型名默认值。
     * 地址可由配置 ai.base-url 修改；模型名优先使用环境变量 OPENAI_MODEL。
     */
    @Bean
    public AiModelHolder aiModelHolder(
            @Value("${ai.base-url:https://maas.opc.shangyuninfo.com/v1}") String baseUrl,
            @Value("${ai.model:}") String configModel,
            @Value("${ai.timeout-seconds:120}") int timeoutSeconds) {

        String apiKey = System.getenv("OPENAI_API_KEY");
        String envModel = System.getenv("OPENAI_MODEL");
        String modelName = (envModel == null || envModel.isBlank())
                ? (configModel == null ? "" : configModel.trim())
                : envModel.trim();

        if (apiKey == null || apiKey.isBlank()) {
            return AiModelHolder.notConfigured(
                    "缺少配置：后端环境变量 OPENAI_API_KEY 未设置，请设置并重启后端后再使用 AI 助手");
        }
        if (modelName.isEmpty()) {
            return AiModelHolder.notConfigured(
                    "缺少配置：后端环境变量 OPENAI_MODEL 未设置，请设置并重启后端后再使用 AI 助手");
        }

        try {
            String url = baseUrl.endsWith("/")
                    ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            OpenAIClient client = new OpenAIClientImpl(ClientOptions.builder()
                    .baseUrl(url)
                    .apiKey(apiKey.trim())
                    // 使用 Spring AI 自带的 OkHttp 实现，带超时；不重试，失败直接给出提示
                    .httpClient(SpringAiOpenAiHttpClient.builder()
                            .timeout(Duration.ofSeconds(Math.max(10, timeoutSeconds)))
                            .build())
                    .maxRetries(0)
                    .build());
            OpenAiChatModel model = OpenAiChatModel.builder()
                    .openAiClient(client)
                    .openAiClientAsync(client.async())
                    .options(OpenAiChatOptions.builder().model(modelName).build())
                    .build();
            return AiModelHolder.configured(ChatClient.builder(model).build(), modelName);
        } catch (RuntimeException e) {
            return AiModelHolder.notConfigured("AI 模型初始化失败：" + summarize(e));
        }
    }

    private static String summarize(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        String msg = t.getMessage();
        if (msg == null || msg.isBlank()) {
            msg = t.getClass().getSimpleName();
        }
        msg = msg.replaceAll("\\s+", " ").strip();
        return msg.length() > 200 ? msg.substring(0, 200) + "…" : msg;
    }
}
