package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai;

import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.Usage;

import java.net.http.HttpRequest;

@FunctionalInterface
public interface TokenUsageSink {
    boolean consume(LLMCallback callback, HttpRequest request, Usage usage);
}
