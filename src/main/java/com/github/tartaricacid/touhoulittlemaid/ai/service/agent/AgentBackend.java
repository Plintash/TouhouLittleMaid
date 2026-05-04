package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

public interface AgentBackend {
    AgentBackendType type();

    AgentResponse chat(AgentRequest request);
}
