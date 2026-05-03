package com.fanlong.ideal;

import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentClient;
import com.fanlong.ideal.infrastructure.llm.springai.SpringAiIdeaAgentClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "ideal.agent.provider=springai",
        "ideal.feedback.rocketmq.enabled=false",
        "spring.ai.openai.api-key=test-key",
        "spring.ai.openai.base-url=https://api.deepseek.com",
        "spring.ai.openai.chat.options.model=deepseek-v4-flash"
})
class SpringAiProviderContextTests {

    @Autowired
    private IdeaAgentClient ideaAgentClient;

    @Test
    void springAiProviderContextLoads() {
        assertThat(ideaAgentClient).isInstanceOf(SpringAiIdeaAgentClient.class);
    }
}
