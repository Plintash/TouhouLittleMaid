package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai;

import com.github.tartaricacid.touhoulittlemaid.ai.agent.tool.ITool;
import com.github.tartaricacid.touhoulittlemaid.ai.agent.tool.ToolRegister;
import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.function.schema.FunctionTool;
import com.github.tartaricacid.touhoulittlemaid.ai.service.function.schema.parameter.ObjectParameter;
import com.github.tartaricacid.touhoulittlemaid.ai.service.function.schema.parameter.Parameter;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMMessage;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.Role;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ResponseFormat;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

import java.util.List;

public final class OpenAIChatCompletionBuilder {
    private OpenAIChatCompletionBuilder() {
    }

    public static ChatCompletion build(LLMCallback callback, String model, boolean reasoningModel) {
        ChatCompletion chatCompletion = ChatCompletion.create().model(model)
                .setResponseFormat(ResponseFormat.text());
        return append(callback, reasoningModel, chatCompletion);
    }

    public static ChatCompletion append(LLMCallback callback, boolean reasoningModel, ChatCompletion chatCompletion) {
        EntityMaid maid = callback.getMaid();
        appendMessages(callback.getMessages(), reasoningModel, chatCompletion);
        addTools(callback, maid, chatCompletion);
        return chatCompletion;
    }

    public static ChatCompletion appendMessages(List<LLMMessage> messages, boolean reasoningModel, ChatCompletion chatCompletion) {
        for (LLMMessage message : messages) {
            if (message.role() == Role.USER) {
                chatCompletion.userChat(message.message());
            } else if (message.role() == Role.ASSISTANT) {
                if (message.toolCalls() == null || message.toolCalls().isEmpty()) {
                    chatCompletion.assistantChat(message.message());
                } else {
                    chatCompletion.assistantChat(message.message(), message.toolCalls());
                }
            } else if (message.role() == Role.SYSTEM) {
                if (reasoningModel) {
                    chatCompletion.developerChat(message.message());
                } else {
                    chatCompletion.systemChat(message.message());
                }
            } else if (message.role() == Role.TOOL) {
                chatCompletion.toolChat(message.message(), message.toolCallId());
            }
        }
        return chatCompletion;
    }

    private static void addTools(LLMCallback callback, EntityMaid maid, ChatCompletion chatCompletion) {
        if (!callback.needAddTools) {
            return;
        }
        for (var entry : ToolRegister.getAllTools().entrySet()) {
            String toolId = entry.getKey();
            ITool<?> tool = entry.getValue();

            if (tool == null || !tool.trigger(maid, chatCompletion)) {
                continue;
            }

            String summary = tool.summary(maid);
            ObjectParameter root = ObjectParameter.create();
            Parameter parameter = tool.parameters(root, maid);
            chatCompletion.addTool(FunctionTool.create()
                    .setName(toolId)
                    .setDescription(summary)
                    .setParameters(parameter)
                    .build()
            );
        }
    }
}
