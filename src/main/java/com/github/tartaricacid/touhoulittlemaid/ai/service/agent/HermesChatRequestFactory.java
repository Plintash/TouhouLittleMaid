package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.google.gson.Gson;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class HermesChatRequestFactory {
    private static final Gson GSON = new Gson();
    private static final String CONTENT_TYPE_JSON_UTF_8 = "application/json; charset=utf-8";
    private static final String HERMES_BACKEND = "HERMES";

    private HermesChatRequestFactory() {
    }

    public static HttpRequest build(URI url, ChatCompletion chatCompletion, Duration timeout,
                                    String sessionId, String apiKey) {
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .header("Content-Type", CONTENT_TYPE_JSON_UTF_8)
                .header("X-TLM-Agent-Backend", HERMES_BACKEND)
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(chatCompletion), StandardCharsets.UTF_8))
                .timeout(timeout)
                .uri(url);
        if (isNotBlank(sessionId)) {
            requestBuilder.header("X-Hermes-Session-Id", sessionId);
        }
        if (isNotBlank(apiKey)) {
            requestBuilder.header("Authorization", "Bearer " + apiKey);
        }
        return requestBuilder.build();
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
