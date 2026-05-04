package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai;


import com.github.tartaricacid.touhoulittlemaid.TouhouLittleMaid;
import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.DefaultLLMSite;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ResponseFormat;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.net.HttpHeaders;
import com.google.common.net.MediaType;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class LLMOpenAIClient implements LLMClient {
    protected static final Duration MAX_TIMEOUT = Duration.ofSeconds(60);

    protected final HttpClient httpClient;
    protected final LLMOpenAISite site;

    public LLMOpenAIClient(HttpClient httpClient, LLMOpenAISite site) {
        this.httpClient = httpClient;
        this.site = site;
    }

    @Override
    public void chat(LLMCallback callback) {
        EntityMaid maid = callback.getMaid();

        // 模型站点信息获取
        URI url = URI.create(this.site.url());
        String apiKey = this.site.secretKey();
        String model = maid.getAiChatManager().getLLMModel();
        boolean isReasoningModel = this.site.isReasoningModel(model);

        // 构建对话
        ChatCompletion chatCompletion = ChatCompletion.create().model(model)
                .setResponseFormat(ResponseFormat.text());

        // 添加额外参数
        chatCompletion = this.extraArgs(chatCompletion);

        // 添加消息和 tools
        chatCompletion = OpenAIChatCompletionBuilder.append(callback, isReasoningModel, chatCompletion);

        // 如果是 minimax 站点，它不支持输入多个 system 消息，所以需要将 system 消息合并到一起
        // https://github.com/MiniMax-AI/MiniMax-M2/issues/51#issuecomment-3570551456
        if (this.site.id().equals(DefaultLLMSite.MINIMAX.id())) {
            chatCompletion.mergeSystemMessages();
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.JSON_UTF_8.toString())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(chatCompletion)))
                .timeout(MAX_TIMEOUT).uri(url);

        if (TouhouLittleMaid.DEBUG) {
            TouhouLittleMaid.LOGGER.info(GSON.toJson(chatCompletion));
        }

        this.site.headers().forEach(builder::header);
        HttpRequest httpRequest = builder.build();
        httpClient.sendAsync(httpRequest, HttpResponse.BodyHandlers.ofString())
                .whenComplete((response, throwable) ->
                        handle(callback, response, throwable, httpRequest));
    }

    /**
     * 用于添加额外的参数，主要用于一些非标准 OpenAI API 模型的额外参数添加
     *
     */
    protected ChatCompletion extraArgs(ChatCompletion chatCompletion) {
        // 部分国内模型站点会添加此字段
        if (this.site.hasThinkingField()) {
            return chatCompletion.disableThinking();
        }
        return chatCompletion;
    }

    protected void handle(LLMCallback callback, HttpResponse<String> response, Throwable throwable, HttpRequest request) {
        OpenAIChatResponseHandler.handle(this, callback, response, throwable, request);
    }
}
