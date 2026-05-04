package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import org.apache.commons.lang3.StringUtils;

public record AgentResponse(AgentBackendType type, boolean accepted, String message) {
    public static AgentResponse accepted(AgentBackendType type) {
        return new AgentResponse(type, true, StringUtils.EMPTY);
    }

    public static AgentResponse rejected(AgentBackendType type, String message) {
        return new AgentResponse(type, false, message);
    }
}
