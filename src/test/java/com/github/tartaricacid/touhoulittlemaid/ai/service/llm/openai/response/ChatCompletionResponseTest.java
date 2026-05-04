package com.github.tartaricacid.touhoulittlemaid.ai.service.llm.openai.response;

import com.github.tartaricacid.touhoulittlemaid.ai.service.llm.LLMClient;
import org.junit.Test;

import static org.junit.Assert.assertNull;

public class ChatCompletionResponseTest {
    @Test
    public void getFirstChoiceReturnsNullWhenFirstChoiceIsNull() {
        ChatCompletionResponse response = LLMClient.GSON.fromJson("{\"choices\":[null]}", ChatCompletionResponse.class);

        assertNull(response.getFirstChoice());
    }
}
