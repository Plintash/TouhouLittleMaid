package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.config.subconfig.AIConfig;

public final class AgentBackends {
    private AgentBackends() {
    }

    public static AgentBackend configured() {
        return switch (AIConfig.AGENT_BACKEND_TYPE.get()) {
            case HERMES -> new HermesAgentBackend();
            case OPENAI -> new OpenAIAgentBackend();
        };
    }
}
