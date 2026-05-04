package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai;

import com.github.tartaricacid.touhoulittlemaid.TouhouLittleMaid;
import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.manager.response.ResponseChat;
import com.github.tartaricacid.touhoulittlemaid.ai.service.ErrorCode;
import com.github.tartaricacid.touhoulittlemaid.ai.service.ResponseCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.ChatCompletionResponse;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.Message;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.Usage;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import org.apache.commons.lang3.StringUtils;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public final class OpenAIChatResponseHandler {
    private OpenAIChatResponseHandler() {
    }

    public static void handle(LLMClient client, LLMCallback callback,
                              HttpResponse<String> response, Throwable throwable, HttpRequest request) {
        handle(client, callback, response, throwable, request, DataAttachmentTokenUsageSink.INSTANCE);
    }

    public static void handle(LLMClient client, LLMCallback callback,
                              HttpResponse<String> response, Throwable throwable, HttpRequest request,
                              TokenUsageSink tokenUsageSink) {
        EntityMaid maid = callback.getMaid();
        if (client.shouldStopChat(maid)) {
            return;
        }

        client.<ChatCompletionResponse>handleResponse(callback, response, throwable, request, chat -> {
            if (TouhouLittleMaid.DEBUG) {
                TouhouLittleMaid.LOGGER.info(LLMClient.GSON.toJson(chat));
            }

            if (chat == null) {
                String message = "No Chat Completion Response Found: %s".formatted(response);
                callback.onFailure(request, new Throwable(message), ErrorCode.CHAT_CHOICE_IS_EMPTY);
                return;
            }

            Usage usage = chat.getUsage();
            if (usage != null && !tokenUsageSink.consume(callback, request, usage)) {
                return;
            }

            Message firstChoice = chat.getFirstChoice();
            if (firstChoice == null) {
                String message = "No Choice Found: %s".formatted(response);
                callback.onFailure(request, new Throwable(message), ErrorCode.CHAT_CHOICE_IS_EMPTY);
                return;
            }
            if (firstChoice.hasToolCall()) {
                callback.onFunctionCall(firstChoice, client);
            } else {
                onTextCall(callback, firstChoice);
            }
        }, ChatCompletionResponse.class);
    }

    private static void onTextCall(ResponseCallback<ResponseChat> callback, Message firstChoice) {
        String content = firstChoice.getContent();
        if (StringUtils.isBlank(content)) {
            callback.onSuccess(new ResponseChat(StringUtils.EMPTY, StringUtils.EMPTY));
            return;
        }
        callback.onSuccess(new ResponseChat(content));
    }
}
