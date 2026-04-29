package com.fanlong.ideal;

import static org.assertj.core.api.Assertions.assertThat;

import com.fanlong.ideal.agent.AgentRunRepository;
import com.fanlong.ideal.feedback.FeedbackProcessingStatus;
import com.fanlong.ideal.feedback.FeedbackProcessor;
import com.fanlong.ideal.feedback.IdeaFeedbackRepository;
import com.fanlong.ideal.history.IdeaHistoryRepository;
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

@SpringBootTest(properties = {
        "ideal.agent.provider=fake",
        "ideal.feedback.rocketmq.enabled=false"
})
@AutoConfigureMockMvc
class IdealBackendApplicationTests {

    @Autowired
    private IdeaService ideaService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IdeaHistoryRepository ideaHistoryRepository;

    @Autowired
    private IdeaFeedbackRepository ideaFeedbackRepository;

    @Autowired
    private FeedbackProcessor feedbackProcessor;

    @Autowired
    private AgentRunRepository agentRunRepository;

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

    @Test
    @Transactional
    void createFeedbackApiQueuesProcessingThenProcessorUpdatesIdeaAndRecordsHistory() throws Exception {
        IdeaResponse created = ideaService.createIdea(new CreateIdeaRequest(
                "test-user-feedback",
                "Create a launch checklist"
        ));

        mockMvc.perform(post("/api/ideas/{id}/feedbacks", created.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "test-user-feedback",
                                  "feedback_text": "我已经完成了第一版清单"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idea_id").value(created.id()))
                .andExpect(jsonPath("$.data.feedback_id").isNumber())
                .andExpect(jsonPath("$.data.processing_status").value("PENDING"));

        var feedback = ideaFeedbackRepository.findAll().stream()
                .filter(item -> item.getIdea().getId().equals(created.id()))
                .findFirst()
                .orElseThrow();
        assertThat(feedback.getProcessingStatus()).isEqualTo(FeedbackProcessingStatus.PENDING);

        var result = feedbackProcessor.processFeedback(feedback.getId());
        assertThat(result.shouldRetry()).isFalse();

        var processedFeedback = ideaFeedbackRepository.findById(feedback.getId()).orElseThrow();
        assertThat(processedFeedback.getProcessingStatus()).isEqualTo(FeedbackProcessingStatus.SUCCESS);

        IdeaResponse updated = ideaService.getIdea(created.id());
        assertThat(updated.status()).isEqualTo(IdeaStatus.Progressing);
        assertThat(updated.completionScore()).isEqualTo(40);

        assertThat(ideaHistoryRepository.findAll())
                .anyMatch(history -> history.getIdea().getId().equals(created.id())
                        && history.getEventType().equals("FEEDBACK_UPDATE")
                        && history.getBeforeSnapshotJson().contains("Clarifying")
                        && history.getAfterSnapshotJson().contains("Progressing"));
        assertThat(agentRunRepository.findAll())
                .anyMatch(run -> run.getIdea() != null
                        && run.getIdea().getId().equals(created.id())
                        && run.getRunType().equals("UPDATE_IDEA")
                        && run.getStatus().equals("SUCCESS"));
    }
}
