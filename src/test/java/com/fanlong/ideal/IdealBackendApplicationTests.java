package com.fanlong.ideal;

import static org.assertj.core.api.Assertions.assertThat;

import com.fanlong.ideal.idea.CreateIdeaRequest;
import com.fanlong.ideal.idea.IdeaResponse;
import com.fanlong.ideal.idea.IdeaService;
import com.fanlong.ideal.idea.IdeaStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IdealBackendApplicationTests {

    @Autowired
    private IdeaService ideaService;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads() {
    }

    @Test
    @Transactional
    void createListAndGetIdea() {
        String userId = "test-user-minimal-loop";

        IdeaResponse created = ideaService.createIdea(new CreateIdeaRequest(
                userId,
                "Build a personal idea tracking backend"
        ));

        assertThat(created.id()).isNotNull();
        assertThat(created.userId()).isEqualTo(userId);
        assertThat(created.status()).isEqualTo(IdeaStatus.Clarifying);
        assertThat(created.completionScore()).isBetween(20, 30);
        assertThat(created.clarifyingQuestions()).hasSizeLessThanOrEqualTo(3);
        assertThat(created.nextStep().title()).isNotBlank();
        assertThat(created.nextStep().description()).isNotBlank();
        assertThat(created.nextStep().completionCriteria()).isNotBlank();

        assertThat(ideaService.listIdeas(userId))
                .anyMatch(item -> item.id().equals(created.id()));

        IdeaResponse found = ideaService.getIdea(created.id());
        assertThat(found.id()).isEqualTo(created.id());
    }

    @Test
    @Transactional
    void createIdeaApiReturnsUnifiedResponse() throws Exception {
        mockMvc.perform(post("/api/ideas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "test-user-api",
                                  "raw_input": "Launch a weekly learning plan"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user_id").value("test-user-api"))
                .andExpect(jsonPath("$.data.status").value("Clarifying"))
                .andExpect(jsonPath("$.data.next_step.title").isNotEmpty())
                .andExpect(jsonPath("$.data.next_step.completion_criteria").isNotEmpty());
    }
}
