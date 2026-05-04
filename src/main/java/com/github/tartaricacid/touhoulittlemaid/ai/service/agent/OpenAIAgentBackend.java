package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

public class OpenAIAgentBackend implements AgentBackend {
    @Override
    public AgentBackendType type() {
        return AgentBackendType.OPENAI;
    }

    @Override
    public AgentResponse chat(AgentRequest request) {
        request.site().client().chat(request.callback());
        return AgentResponse.accepted(this.type());
    }
}
