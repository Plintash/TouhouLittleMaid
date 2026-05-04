package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai;

import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.ErrorCode;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.Usage;
import com.github.tartaricacid.touhoulittlemaid.capability.ChatTokensCapabilityProvider;
import com.github.tartaricacid.touhoulittlemaid.config.subconfig.AIConfig;
import net.minecraft.server.level.ServerPlayer;

import java.net.http.HttpRequest;

final class CapabilityTokenUsageSink implements TokenUsageSink {
    static final CapabilityTokenUsageSink INSTANCE = new CapabilityTokenUsageSink();

    private CapabilityTokenUsageSink() {
    }

    @Override
    public boolean consume(LLMCallback callback, HttpRequest request, Usage usage) {
        int totalTokens = usage.getTotalTokens();
        if (totalTokens <= 0 || !(callback.getMaid().getOwner() instanceof ServerPlayer serverPlayer)) {
            return true;
        }
        int tokenCount = serverPlayer.getCapability(ChatTokensCapabilityProvider.CHAT_TOKENS_CAP).map(tokens -> {
            tokens.addCount(totalTokens);
            return tokens.getCount();
        }).orElse(0);

        int tokenLimit = AIConfig.MAX_TOKENS_PER_PLAYER.get();
        if (tokenCount <= tokenLimit) {
            return true;
        }
        String message = "Token Limit Exceeded: %d tokens used, limit is %d".formatted(tokenCount, tokenLimit);
        callback.onFailure(request, new Throwable(message), ErrorCode.CHAT_TOKEN_LIMIT_EXCEEDED);
        return false;
    }
}
