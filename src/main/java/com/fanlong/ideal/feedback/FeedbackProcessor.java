package com.fanlong.ideal.feedback;

import com.fanlong.ideal.agent.AgentRunRecorder;
import com.fanlong.ideal.agent.AgentRunRecorder.AgentRunRecord;
import com.fanlong.ideal.agent.core.IdeaAgentClient;
import com.fanlong.ideal.agent.core.IdeaAgentException;
import com.fanlong.ideal.agent.core.IdeaAgentResult;
import com.fanlong.ideal.agent.core.UpdateIdeaAgentRequest;
import com.fanlong.ideal.history.IdeaHistoryEntity;
import com.fanlong.ideal.history.IdeaHistoryRepository;
import com.fanlong.ideal.idea.IdeaEntity;
import com.fanlong.ideal.idea.IdeaRepository;
import com.fanlong.ideal.idea.IdeaResponse;
import com.fanlong.ideal.idea.IdeaService;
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
        Map<String, Object> input = agentInput(idea, currentIdea, feedback.getContent());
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
                    currentIdea.blockers(),
                    feedback.getContent()
            ));
            if (result == null) {
                throw new IllegalStateException("Idea agent returned no result");
            }

            var fromStatus = idea.getStatus();
            idea.setTitle(result.title());
            idea.setDescription(result.summary());
            idea.setType(result.ideaType());
            idea.setStatus(result.status());
            idea.setCompletionScore(result.completionScore());
            idea.setContextJson(toJson(contextMap(result)));
            idea.setClarifyingQuestionsJson(toJson(result.clarifyingQuestions()));
            idea.setNextStepJson(toJson(result.nextStep()));
            IdeaEntity updatedIdea = ideaRepository.save(idea);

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

    private Map<String, Object> agentInput(IdeaEntity idea, IdeaResponse currentIdea, String feedbackText) {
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
        input.put("blockers", currentIdea.blockers());
        input.put("feedback_text", feedbackText);
        return input;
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
        snapshot.put("updated_at", idea.getUpdatedAt());
        return snapshot;
    }

    private Map<String, Object> contextMap(IdeaAgentResult result) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("motivation", safe(result.motivation()));
        context.put("expected_outcome", safe(result.expectedOutcome()));
        context.put("known_context", safeList(result.knownContext()));
        context.put("missing_context", safeList(result.missingContext()));
        context.put("blockers", result.blockers() == null ? List.of() : result.blockers());
        return context;
    }

    private String errorMessage(Exception ex) {
        return ex.getMessage() == null ? "Unknown feedback processing error" : ex.getMessage();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private List<String> safeList(List<String> value) {
        return value == null ? List.of() : value;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize feedback processing data", ex);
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
