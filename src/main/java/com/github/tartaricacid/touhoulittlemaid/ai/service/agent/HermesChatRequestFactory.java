package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.google.common.net.HttpHeaders;
import com.google.common.net.MediaType;
import org.apache.commons.lang3.StringUtils;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class HermesChatRequestFactory {
    private HermesChatRequestFactory() {
    }

    public static HttpRequest build(URI url, ChatCompletion chatCompletion, Duration timeout,
                                    String sessionId, String apiKey) {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.JSON_UTF_8.toString())
                .header("X-TLM-Agent-Backend", AgentBackendType.HERMES.name())
                .POST(HttpRequest.BodyPublishers.ofString(LLMClient.GSON.toJson(chatCompletion), StandardCharsets.UTF_8))
                .timeout(timeout)
                .uri(url);
        if (StringUtils.isNotBlank(sessionId)) {
            requestBuilder.header("X-Hermes-Session-Id", sessionId);
        }
        if (StringUtils.isNotBlank(apiKey)) {
            requestBuilder.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey);
        }
        return requestBuilder.build();
    }
}
