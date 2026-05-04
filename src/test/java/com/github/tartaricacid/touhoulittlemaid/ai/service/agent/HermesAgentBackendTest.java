package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import com.github.tartaricacid.touhoulittlemaid.ai.service.function.schema.FunctionTool;
import com.github.tartaricacid.touhoulittlemaid.ai.service.function.schema.parameter.ObjectParameter;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMMessage;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.Role;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.OpenAIChatCompletionBuilder;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.request.ChatCompletion;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.FunctionToolCall;
import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response.ToolCall;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HermesAgentBackendTest {
    @Test
    public void loopbackEndpointValidationOnlyAllowsLocalHttp() {
        assertTrue(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.0.0.1:8642/v1/chat/completions")));
        assertTrue(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.42.1.9:8642/v1/chat/completions")));
        assertTrue(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://localhost:8642/v1/chat/completions")));
        assertTrue(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://[::1]:8642/v1/chat/completions")));

        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("https://127.0.0.1:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://10.0.0.5:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://172.16.0.5:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://192.168.1.2:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://example.com/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.999.999.999:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127....:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.0.0.1.:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.1:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.0.0:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.0.0.256:8642/v1/chat/completions")));
        assertFalse(HermesEndpointValidator.isLoopbackHttpEndpoint(URI.create("http://127.0.0.1@example.com/v1/chat/completions")));
    }

    @Test
    public void buildRequestCreatesOpenAICompatibleToolTurnPostBody() throws Exception {
        URI endpoint = URI.create("http://127.0.0.1:8642/v1/chat/completions");
        ChatCompletion chatCompletion = createToolTurnCompletion();
        HttpRequest request = HermesChatRequestFactory.build(endpoint, chatCompletion, Duration.ofSeconds(5),
                "session-A", "secret");

        assertEquals(endpoint, request.uri());
        assertEquals("POST", request.method());
        assertEquals("application/json; charset=utf-8", request.headers().firstValue("Content-Type").orElse(""));
        assertEquals("session-A", request.headers().firstValue("X-Hermes-Session-Id").orElse(""));
        assertEquals("Bearer secret", request.headers().firstValue("Authorization").orElse(""));
        assertEquals(AgentBackendType.HERMES.name(), request.headers().firstValue("X-TLM-Agent-Backend").orElse(""));
        assertEquals(Duration.ofSeconds(5), request.timeout().orElseThrow(AssertionError::new));

        String body = bodyAsString(request);
        assertContains(body, "\"model\":\"fake-hermes\"");
        assertContains(body, "\"tools\":[");
        assertContains(body, "\"name\":\"query_context\"");
        assertContains(body, "\"role\":\"user\"");
        assertContains(body, "\"role\":\"assistant\"");
        assertContains(body, "\"role\":\"tool\"");
        assertContains(body, "\"tool_calls\":[");
        assertContains(body, "\"id\":\"call_1\"");
        assertContains(body, "\"tool_call_id\":\"call_1\"");
    }

    @Test
    public void buildRequestOmitsOptionalHeadersWhenBlank() {
        URI endpoint = URI.create("http://127.0.0.1:8642/v1/chat/completions");
        HttpRequest request = HermesChatRequestFactory.build(endpoint, createToolTurnCompletion(), Duration.ofSeconds(3),
                " ", "");

        assertFalse(request.headers().firstValue("X-Hermes-Session-Id").isPresent());
        assertFalse(request.headers().firstValue("Authorization").isPresent());
    }

    @Test
    public void reasoningModelSystemMessagesBecomeDeveloperMessages() {
        ChatCompletion completion = ChatCompletion.create().model("reasoning");
        OpenAIChatCompletionBuilder.appendMessages(List.of(
                new LLMMessage(Role.SYSTEM, "rules", 0),
                new LLMMessage(Role.USER, "hello", 0)
        ), true, completion);

        String body = LLMClient.GSON.toJson(completion);

        assertContains(body, "\"role\":\"developer\"");
        assertContains(body, "\"role\":\"user\"");
    }

    private static ChatCompletion createToolTurnCompletion() {
        ToolCall toolCall = new ToolCall("call_1", new FunctionToolCall("query_context", "{\"topic\":\"time\"}"));
        ChatCompletion completion = ChatCompletion.create().model("fake-hermes");
        OpenAIChatCompletionBuilder.appendMessages(List.of(
                new LLMMessage(Role.USER, "hello", 0),
                new LLMMessage(Role.ASSISTANT, "", 1, List.of(toolCall), null),
                new LLMMessage(Role.TOOL, "it is noon", 2, null, "call_1")
        ), false, completion);
        return completion.addTool(FunctionTool.create()
                .setName("query_context")
                .setDescription("Query game context")
                .setParameters(ObjectParameter.create())
                .build());
    }

    private static void assertContains(String actual, String expected) {
        assertTrue("Expected to find '%s' in '%s'".formatted(expected, actual), actual.contains(expected));
    }

    private static String bodyAsString(HttpRequest request) throws InterruptedException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> errorRef = new AtomicReference<>();
        request.bodyPublisher().orElseThrow(AssertionError::new).subscribe(new Flow.Subscriber<>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(ByteBuffer item) {
                byte[] bytes = new byte[item.remaining()];
                item.get(bytes);
                output.write(bytes, 0, bytes.length);
            }

            @Override
            public void onError(Throwable throwable) {
                errorRef.set(throwable);
                latch.countDown();
            }

            @Override
            public void onComplete() {
                latch.countDown();
            }
        });
        assertTrue(latch.await(5, TimeUnit.SECONDS));
        if (errorRef.get() != null) {
            throw new AssertionError(errorRef.get());
        }
        return output.toString(StandardCharsets.UTF_8);
    }
}
