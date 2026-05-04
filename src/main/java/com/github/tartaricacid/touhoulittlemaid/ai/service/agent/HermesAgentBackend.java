package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.ai.manager.entity.LLMCallback;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMSite;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.OpenAIChatCompletionBuilder;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.OpenAIChatResponseHandler;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.LLMOpenAISite;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.github.tartaricacid.touhoulittlemaid.config.subconfig.AIConfig;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class HermesAgentBackend implements AgentBackend {
    @Override
    public AgentBackendType type() {
        return AgentBackendType.HERMES;
    }

    @Override
    public AgentResponse chat(AgentRequest request) {
        URI url;
        try {
            url = URI.create(AIConfig.HERMES_AGENT_ENDPOINT.get());
        } catch (IllegalArgumentException exception) {
            return AgentResponse.rejected(this.type(), exception.getLocalizedMessage());
        }

        if (!HermesEndpointValidator.isLoopbackHttpEndpoint(url)) {
            String message = "Hermes agent endpoint must be an HTTP loopback URL";
            return AgentResponse.rejected(this.type(), message);
        }

        try {
            new HermesAgentClient(url, request.site()).chat(request.callback());
        } catch (RuntimeException exception) {
            return AgentResponse.rejected(this.type(), failureMessage(exception));
        }
        return AgentResponse.accepted(this.type());
    }

    private static String failureMessage(RuntimeException exception) {
        if (exception instanceof IllegalArgumentException) {
            return "Hermes agent request failed before dispatch: invalid request configuration";
        }
        String message = exception.getLocalizedMessage();
        if (message == null || message.isBlank()) {
            return "Hermes agent request failed before dispatch";
        }
        return "Hermes agent request failed before dispatch: " + message;
    }

    static final class HermesAgentClient implements LLMClient {
        private final URI url;
        private final LLMSite site;

        private HermesAgentClient(URI url, LLMSite site) {
            this.url = url;
            this.site = site;
        }

        @Override
        public void chat(LLMCallback callback) {
            EntityMaid maid = callback.getMaid();

            String model = maid.getAiChatManager().getLLMModel();
            boolean isReasoningModel = this.site instanceof LLMOpenAISite openAISite && openAISite.isReasoningModel(model);
            ChatCompletion chatCompletion = OpenAIChatCompletionBuilder.build(callback, model, isReasoningModel);
            Duration timeout = Duration.ofSeconds(AIConfig.HERMES_AGENT_TIMEOUT.get());
            String sessionId = AIConfig.HERMES_AGENT_SESSION_ID.get();
            String apiKey = AIConfig.HERMES_AGENT_API_KEY.get();
            HttpRequest request = HermesChatRequestFactory.build(this.url, chatCompletion, timeout, sessionId, apiKey);

            HttpClient httpClient = HttpClient.newBuilder()
                    .connectTimeout(timeout)
                    .version(HttpClient.Version.HTTP_1_1)
                    .build();
            httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                    .whenComplete((response, throwable) -> handle(callback, response, throwable, request));
        }

        private void handle(LLMCallback callback, HttpResponse<String> response, Throwable throwable, HttpRequest request) {
            OpenAIChatResponseHandler.handle(this, callback, response, throwable, request);
        }

    }
}
