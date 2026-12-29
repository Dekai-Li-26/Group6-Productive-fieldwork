package com.lidekai.smartpool.ai;

import org.springframework.ai.chat.client.ChatClient;

/**
 * 持有已配置好的 ChatClient（或者未配置时的失败原因）。
 * 未配置时 chatClient() 为 null，configured() 为 false。
 */
public final class AiModelHolder {

    private final ChatClient chatClient;
    private final String modelName;
    private final String missingMessage;

    private AiModelHolder(ChatClient chatClient, String modelName, String missingMessage) {
        this.chatClient = chatClient;
        this.modelName = modelName;
        this.missingMessage = missingMessage;
    }

    static AiModelHolder configured(ChatClient chatClient, String modelName) {
        return new AiModelHolder(chatClient, modelName, null);
    }

    static AiModelHolder notConfigured(String message) {
        return new AiModelHolder(null, "", message);
    }

    public boolean configured() {
        return chatClient != null;
    }

    /** 未配置时的提示（configured()==false 时有值）。 */
    public String missingMessage() {
        return missingMessage;
    }

    public ChatClient chatClient() {
        return chatClient;
    }

    /** 当前使用的模型名（只用于显示/日志，不含密钥）。 */
    public String modelName() {
        return modelName;
    }
}
