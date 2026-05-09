package com.fanlong.ideal;

import static org.assertj.core.api.Assertions.assertThat;

import com.fanlong.ideal.infrastructure.persistence.repository.AgentRunRepository;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.application.service.FeedbackProcessor;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaHistoryRepository;
import com.fanlong.ideal.interfaces.web.request.CreateIdeaRequest;
import com.fanlong.ideal.interfaces.web.response.IdeaResponse;
import com.fanlong.ideal.application.service.IdeaService;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeTaskRepository;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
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

    @Autowired
    private IdeaNodeTaskRepository ideaNodeTaskRepository;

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
        assertThat(created.activeNode()).isNull();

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
                .andExpect(jsonPath("$.data.next_step.completion_criteria").isNotEmpty())
                .andExpect(jsonPath("$.data.active_node").doesNotExist());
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
        assertThat(updated.activeNode()).isNotNull();
        assertThat(updated.activeNode().tasks()).isNotEmpty();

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

    @Test
    @Transactional
    void feedbackWithClarifyingQuestionsClearsActiveNode() throws Exception {
        IdeaResponse created = ideaService.createIdea(new CreateIdeaRequest(
                "test-user-clarify-node",
                "无需澄清 Prepare a product demo"
        ));
        assertThat(created.clarifyingQuestions()).isEmpty();
        assertThat(created.activeNode()).isNotNull();

        mockMvc.perform(post("/api/ideas/{id}/feedbacks", created.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "test-user-clarify-node",
                                  "feedback_text": "我卡住了，不知道下一步要确认什么"
                                }
                                """))
                .andExpect(status().isOk());

        var feedback = ideaFeedbackRepository.findAll().stream()
                .filter(item -> item.getIdea().getId().equals(created.id()))
                .filter(item -> item.getContent().contains("卡住"))
                .findFirst()
                .orElseThrow();
        feedbackProcessor.processFeedback(feedback.getId());

        IdeaResponse updated = ideaService.getIdea(created.id());
        assertThat(updated.status()).isEqualTo(IdeaStatus.Blocked);
        assertThat(updated.clarifyingQuestions()).isNotEmpty();
        assertThat(updated.activeNode()).isNull();
    }

    @Test
    @Transactional
    void completeTaskApiOnlyQueuesFeedbackAfterLastTaskDone() throws Exception {
        IdeaResponse created = ideaService.createIdea(new CreateIdeaRequest(
                "test-user-task",
                "Prepare a product demo"
        ));
        mockMvc.perform(post("/api/ideas/{id}/feedbacks", created.id())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "user_id": "test-user-task",
                                  "feedback_text": "目标、受众和优先级已经明确，可以开始推进"
                                }
                                """))
                .andExpect(status().isOk());

        var setupFeedback = ideaFeedbackRepository.findAll().stream()
                .filter(item -> item.getIdea().getId().equals(created.id()))
                .filter(item -> item.getContent().contains("可以开始推进"))
                .findFirst()
                .orElseThrow();
        feedbackProcessor.processFeedback(setupFeedback.getId());

        IdeaResponse ready = ideaService.getIdea(created.id());
        assertThat(ready.clarifyingQuestions()).isEmpty();
        assertThat(ready.activeNode()).isNotNull();
        assertThat(ready.activeNode().tasks()).hasSizeGreaterThan(1);
        Long nodeId = ready.activeNode().id();
        Long taskId = ready.activeNode().tasks().getFirst().id();
        int feedbackCountBeforeTaskComplete = ideaFeedbackRepository.findAll().size();

        mockMvc.perform(post("/api/ideas/{ideaId}/tasks/{taskId}/complete", created.id(), taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.idea_id").value(created.id()))
                .andExpect(jsonPath("$.data.task_id").value(taskId))
                .andExpect(jsonPath("$.data.task_status").value("DONE"))
                .andExpect(jsonPath("$.data.processing_status").value("SUCCESS"));

        var task = ideaNodeTaskRepository.findById(taskId).orElseThrow();
        assertThat(task.getStatus()).isEqualTo(IdeaNodeTaskStatus.DONE);
        assertThat(task.getCompletedAt()).isNotNull();
        assertThat(ideaFeedbackRepository.findAll()).hasSize(feedbackCountBeforeTaskComplete);

        mockMvc.perform(post("/api/ideas/{ideaId}/nodes/{nodeId}/next", created.id(), nodeId))
                .andExpect(status().isBadRequest());

        for (int index = 1; index < ready.activeNode().tasks().size(); index += 1) {
            Long remainingTaskId = ready.activeNode().tasks().get(index).id();
            boolean isLastTask = index == ready.activeNode().tasks().size() - 1;
            mockMvc.perform(post("/api/ideas/{ideaId}/tasks/{taskId}/complete", created.id(), remainingTaskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.task_status").value("DONE"))
                    .andExpect(jsonPath("$.data.processing_status").value(isLastTask ? "PENDING" : "SUCCESS"));
        }

        var feedback = ideaFeedbackRepository.findAll().stream()
                .filter(item -> item.getIdea().getId().equals(created.id()))
                .filter(item -> item.getSource().name().equals("NODE_COMPLETED"))
                .findFirst()
                .orElseThrow();
        assertThat(feedback.getProcessingStatus()).isEqualTo(FeedbackProcessingStatus.PENDING);

        var result = feedbackProcessor.processFeedback(feedback.getId());
        assertThat(result.shouldRetry()).isFalse();
        IdeaResponse completed = ideaService.getIdea(created.id());
        assertThat(completed.status()).isEqualTo(IdeaStatus.Completed);
        assertThat(completed.completionScore()).isEqualTo(100);
        assertThat(completed.activeNode()).isNull();
        assertThat(completed.optionalSuggestions()).isNotEmpty();
    }
}
