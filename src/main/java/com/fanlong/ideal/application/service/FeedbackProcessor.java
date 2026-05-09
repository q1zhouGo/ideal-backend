package com.fanlong.ideal.application.service;

import com.fanlong.ideal.infrastructure.llm.client.AgentRunRecorder;
import com.fanlong.ideal.infrastructure.llm.client.AgentRunRecorder.AgentRunRecord;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentClient;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentException;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.application.command.UpdateIdeaAgentRequest;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.FeedbackSource;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaHistoryEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaHistoryRepository;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaFeedbackEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.response.IdeaResponse;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class FeedbackProcessor {

    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final IdeaRepository ideaRepository;
    private final IdeaHistoryRepository ideaHistoryRepository;
    private final IdeaAgentClient ideaAgentClient;
    private final IdeaService ideaService;
    private final IdeaNodeLifecycleService ideaNodeLifecycleService;
    private final AgentRunRecorder agentRunRecorder;
    private final ObjectMapper objectMapper;
    private final int maxRetryCount;
    private final String agentProvider;

    public FeedbackProcessor(
            IdeaFeedbackRepository ideaFeedbackRepository,
            IdeaRepository ideaRepository,
            IdeaHistoryRepository ideaHistoryRepository,
            IdeaAgentClient ideaAgentClient,
            IdeaService ideaService,
            IdeaNodeLifecycleService ideaNodeLifecycleService,
            AgentRunRecorder agentRunRecorder,
            ObjectMapper objectMapper,
            @Value("${ideal.feedback.rocketmq.max-retry-count:3}") int maxRetryCount,
            @Value("${ideal.agent.provider:fake}") String agentProvider
    ) {
        this.ideaFeedbackRepository = ideaFeedbackRepository;
        this.ideaRepository = ideaRepository;
        this.ideaHistoryRepository = ideaHistoryRepository;
        this.ideaAgentClient = ideaAgentClient;
        this.ideaService = ideaService;
        this.ideaNodeLifecycleService = ideaNodeLifecycleService;
        this.agentRunRecorder = agentRunRecorder;
        this.objectMapper = objectMapper;
        this.maxRetryCount = maxRetryCount;
        this.agentProvider = agentProvider;
    }

    @Transactional
    public ProcessingResult processFeedback(Long feedbackId) {
        IdeaFeedbackEntity feedback = ideaFeedbackRepository.findById(feedbackId).orElse(null);
        if (feedback == null || feedback.getProcessingStatus() == FeedbackProcessingStatus.SUCCESS) {
            return ProcessingResult.done();
        }
        if (feedback.getProcessingStatus() == FeedbackProcessingStatus.FAILED) {
            return ProcessingResult.done();
        }

        feedback.setProcessingStatus(FeedbackProcessingStatus.PROCESSING);
        feedback.setLastError(null);
        ideaFeedbackRepository.save(feedback);

        IdeaEntity idea = feedback.getIdea();
        String beforeSnapshot = snapshot(idea);
        IdeaResponse currentIdea = ideaService.toResponse(idea);
        Map<String, Object> input = agentInput(idea, currentIdea, feedback.getSource(), feedback.getContent());
        OffsetDateTime startedAt = OffsetDateTime.now();
        long startNanos = System.nanoTime();

        try {
            IdeaAgentResult result = ideaAgentClient.updateIdea(new UpdateIdeaAgentRequest(
                    idea.getId(),
                    feedback.getUserId(),
                    idea.getRawInput(),
                    idea.getTitle(),
                    idea.getDescription(),
                    idea.getType(),
                    idea.getStatus(),
                    idea.getCompletionScore(),
                    currentIdea.motivation(),
                    currentIdea.expectedOutcome(),
                    currentIdea.knownContext(),
                    currentIdea.missingContext(),
                    currentIdea.clarifyingQuestions(),
                    currentIdea.nextStep(),
                    currentNodeFor(currentIdea.activeNode()),
                    tasksFor(currentIdea.activeNode()),
                    completedTasksFor(idea.getId()),
                    currentIdea.blockers(),
                    feedback.getSource().name(),
                    feedback.getContent()
            ));
            if (result == null) {
                throw new IllegalStateException("Idea agent returned no result");
            }

            var fromStatus = idea.getStatus();
            ideaService.applyAgentResult(idea, result);
            IdeaEntity updatedIdea = ideaRepository.save(idea);
            ideaNodeLifecycleService.replaceActiveNode(updatedIdea, result);

            String afterSnapshot = snapshot(updatedIdea);
            IdeaHistoryEntity history = new IdeaHistoryEntity();
            history.setIdea(updatedIdea);
            history.setFromStatus(fromStatus);
            history.setToStatus(updatedIdea.getStatus());
            history.setEventType("FEEDBACK_UPDATE");
            history.setChangeReason(result.reason() == null || result.reason().isBlank() ? feedback.getContent() : result.reason());
            history.setSnapshotJson(afterSnapshot);
            history.setBeforeSnapshotJson(beforeSnapshot);
            history.setAfterSnapshotJson(afterSnapshot);
            ideaHistoryRepository.save(history);

            feedback.setProcessingStatus(FeedbackProcessingStatus.SUCCESS);
            feedback.setProcessedAt(OffsetDateTime.now());
            ideaFeedbackRepository.save(feedback);
            recordForNonSpringAi("SUCCESS", idea.getId(), input, result, null, startedAt, startNanos);
            return ProcessingResult.done();
        } catch (Exception ex) {
            int retryCount = feedback.getRetryCount() == null ? 1 : feedback.getRetryCount() + 1;
            feedback.setRetryCount(retryCount);
            feedback.setLastError(errorMessage(ex));
            feedback.setProcessingStatus(retryCount >= maxRetryCount
                    ? FeedbackProcessingStatus.FAILED
                    : FeedbackProcessingStatus.PENDING);
            if (feedback.getProcessingStatus() == FeedbackProcessingStatus.FAILED) {
                feedback.setProcessedAt(OffsetDateTime.now());
            }
            ideaFeedbackRepository.save(feedback);
            recordFailureIfNeeded(idea.getId(), input, ex, startedAt, startNanos);
            return retryCount < maxRetryCount ? ProcessingResult.retry() : ProcessingResult.done();
        }
    }

    private Map<String, Object> agentInput(
            IdeaEntity idea,
            IdeaResponse currentIdea,
            FeedbackSource feedbackSource,
            String feedbackText
    ) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("idea_id", idea.getId());
        input.put("user_id", currentIdea.userId());
        input.put("raw_input", idea.getRawInput());
        input.put("title", idea.getTitle());
        input.put("summary", idea.getDescription());
        input.put("idea_type", idea.getType());
        input.put("status", idea.getStatus());
        input.put("completion_score", idea.getCompletionScore());
        input.put("motivation", currentIdea.motivation());
        input.put("expected_outcome", currentIdea.expectedOutcome());
        input.put("known_context", currentIdea.knownContext());
        input.put("missing_context", currentIdea.missingContext());
        input.put("clarifying_questions", currentIdea.clarifyingQuestions());
        input.put("next_step", currentIdea.nextStep());
        input.put("current_node", currentIdea.activeNode());
        input.put("tasks", currentIdea.activeNode() == null ? List.of() : currentIdea.activeNode().tasks());
        input.put("completed_tasks", ideaNodeLifecycleService.recentCompletedTasks(idea.getId()));
        input.put("blockers", currentIdea.blockers());
        input.put("feedback_source", feedbackSource);
        input.put("feedback_text", feedbackText);
        return input;
    }

    private CurrentNodeResult currentNodeFor(IdeaNodeResponse activeNode) {
        if (activeNode == null) {
            return null;
        }
        return new CurrentNodeResult(
                activeNode.title(),
                activeNode.description(),
                activeNode.completionCriteria(),
                activeNode.status()
        );
    }

    private List<NodeTaskResult> tasksFor(IdeaNodeResponse activeNode) {
        if (activeNode == null || activeNode.tasks() == null) {
            return List.of();
        }
        return activeNode.tasks().stream()
                .map(task -> new NodeTaskResult(task.title(), task.description(), task.status()))
                .toList();
    }

    private List<NodeTaskResult> completedTasksFor(Long ideaId) {
        return ideaNodeLifecycleService.recentCompletedTasks(ideaId).stream()
                .map(task -> new NodeTaskResult(task.title(), task.description(), task.status()))
                .toList();
    }

    private void recordForNonSpringAi(
            String status,
            Long ideaId,
            Map<String, Object> input,
            Object output,
            String errorMessage,
            OffsetDateTime startedAt,
            long startNanos
    ) {
        if ("springai".equalsIgnoreCase(agentProvider)) {
            return;
        }
        recordAgentRun(status, ideaId, input, output, errorMessage, startedAt, startNanos);
    }

    private void recordAgentRun(
            String status,
            Long ideaId,
            Map<String, Object> input,
            Object output,
            String errorMessage,
            OffsetDateTime startedAt,
            long startNanos
    ) {
        agentRunRecorder.record(new AgentRunRecord(
                ideaId,
                "UPDATE_IDEA",
                status,
                toJson(input),
                toJson(output),
                errorMessage,
                agentProvider,
                null,
                null,
                null,
                Duration.ofNanos(System.nanoTime() - startNanos).toMillis(),
                startedAt,
                OffsetDateTime.now()
        ));
    }

    private void recordFailureIfNeeded(Long ideaId, Map<String, Object> input, Exception ex, OffsetDateTime startedAt, long startNanos) {
        if ("springai".equalsIgnoreCase(agentProvider) && ex instanceof IdeaAgentException) {
            return;
        }
        recordAgentRun(
                "FAILED",
                ideaId,
                input,
                Map.of("error", errorMessage(ex)),
                errorMessage(ex),
                startedAt,
                startNanos
        );
    }

    private String snapshot(IdeaEntity idea) {
        return toJson(snapshotMap(idea));
    }

    private Map<String, Object> snapshotMap(IdeaEntity idea) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", idea.getId());
        snapshot.put("user_id", idea.getUserId());
        snapshot.put("raw_input", idea.getRawInput());
        snapshot.put("title", idea.getTitle());
        snapshot.put("description", idea.getDescription());
        snapshot.put("type", idea.getType());
        snapshot.put("status", idea.getStatus());
        snapshot.put("context_json", idea.getContextJson());
        snapshot.put("completion_score", idea.getCompletionScore());
        snapshot.put("clarifying_questions_json", idea.getClarifyingQuestionsJson());
        snapshot.put("next_step_json", idea.getNextStepJson());
        snapshot.put("active_node", ideaNodeLifecycleService.toActiveNodeResponse(idea.getId()));
        snapshot.put("updated_at", idea.getUpdatedAt());
        return snapshot;
    }

    private String errorMessage(Exception ex) {
        return ex.getMessage() == null ? "反馈处理失败" : ex.getMessage();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("反馈处理数据序列化失败", ex);
        }
    }

    public record ProcessingResult(boolean shouldRetry) {

        static ProcessingResult retry() {
            return new ProcessingResult(true);
        }

        static ProcessingResult done() {
            return new ProcessingResult(false);
        }
    }
}
