package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMSite;

public record AgentRequest(LLMCallback callback, LLMSite site) {
}
