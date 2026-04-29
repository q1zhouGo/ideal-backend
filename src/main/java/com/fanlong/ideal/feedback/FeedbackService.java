package com.fanlong.ideal.feedback;

import com.fanlong.ideal.agent.AgentRunEntity;
import com.fanlong.ideal.agent.AgentRunRepository;
import com.fanlong.ideal.agent.IdeaAgentClient;
import com.fanlong.ideal.agent.IdeaAgentResult;
import com.fanlong.ideal.agent.UpdateIdeaAgentRequest;
import com.fanlong.ideal.history.IdeaHistoryEntity;
import com.fanlong.ideal.history.IdeaHistoryRepository;
import com.fanlong.ideal.idea.IdeaEntity;
import com.fanlong.ideal.idea.IdeaRepository;
import com.fanlong.ideal.idea.IdeaResponse;
import com.fanlong.ideal.idea.IdeaService;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class FeedbackService {

    private final IdeaRepository ideaRepository;
    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final IdeaHistoryRepository ideaHistoryRepository;
    private final AgentRunRepository agentRunRepository;
    private final IdeaAgentClient ideaAgentClient;
    private final IdeaService ideaService;
    private final ObjectMapper objectMapper;

    public FeedbackService(
            IdeaRepository ideaRepository,
            IdeaFeedbackRepository ideaFeedbackRepository,
            IdeaHistoryRepository ideaHistoryRepository,
            AgentRunRepository agentRunRepository,
            IdeaAgentClient ideaAgentClient,
            IdeaService ideaService,
            ObjectMapper objectMapper
    ) {
        this.ideaRepository = ideaRepository;
        this.ideaFeedbackRepository = ideaFeedbackRepository;
        this.ideaHistoryRepository = ideaHistoryRepository;
        this.agentRunRepository = agentRunRepository;
        this.ideaAgentClient = ideaAgentClient;
        this.ideaService = ideaService;
        this.objectMapper = objectMapper;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public IdeaResponse createFeedback(Long ideaId, CreateFeedbackRequest request) {
        IdeaEntity idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Idea not found"));

        IdeaFeedbackEntity feedback = new IdeaFeedbackEntity();
        feedback.setIdea(idea);
        feedback.setUserId(request.userId());
        feedback.setType(resolveFeedbackType(request.feedbackText()));
        feedback.setContent(request.feedbackText());
        feedback.setPayloadJson(toJson(Map.of("feedback_text", request.feedbackText())));
        ideaFeedbackRepository.save(feedback);

        String beforeSnapshot = snapshot(idea);
        AgentRunEntity agentRun = new AgentRunEntity();
        agentRun.setIdea(idea);
        agentRun.setRunType("UPDATE_IDEA");
        agentRun.setInputJson(toJson(agentInput(idea, request.feedbackText())));
        agentRun.setStartedAt(OffsetDateTime.now());

        IdeaAgentResult result;
        try {
            result = ideaAgentClient.updateIdea(new UpdateIdeaAgentRequest(
                    idea.getId(),
                    request.userId(),
                    idea.getTitle(),
                    idea.getDescription(),
                    idea.getStatus(),
                    idea.getCompletionScore(),
                    request.feedbackText()
            ));
            if (result == null) {
                throw new IllegalStateException("Idea agent returned no result");
            }
            agentRun.setStatus("SUCCESS");
            agentRun.setOutputJson(toJson(result));
        } catch (Exception ex) {
            agentRun.setStatus("FAILED");
            agentRun.setErrorMessage(ex.getMessage());
            agentRun.setOutputJson(toJson(Map.of("error", ex.getMessage() == null ? "Unknown agent error" : ex.getMessage())));
            agentRun.setFinishedAt(OffsetDateTime.now());
            agentRunRepository.save(agentRun);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Idea agent update failed: " + agentRun.getErrorMessage(), ex);
        }

        agentRun.setFinishedAt(OffsetDateTime.now());
        agentRunRepository.save(agentRun);

        var fromStatus = idea.getStatus();
        idea.setTitle(result.title());
        idea.setDescription(result.description());
        idea.setType(result.type());
        idea.setStatus(result.status());
        idea.setCompletionScore(result.completionScore());
        idea.setClarifyingQuestionsJson(toJson(result.clarifyingQuestions()));
        idea.setNextStepJson(toJson(result.nextStep()));
        IdeaEntity updatedIdea = ideaRepository.save(idea);

        String afterSnapshot = snapshot(updatedIdea);
        IdeaHistoryEntity history = new IdeaHistoryEntity();
        history.setIdea(updatedIdea);
        history.setFromStatus(fromStatus);
        history.setToStatus(updatedIdea.getStatus());
        history.setEventType("FEEDBACK_UPDATE");
        history.setChangeReason(result.reason() == null || result.reason().isBlank() ? request.feedbackText() : result.reason());
        history.setSnapshotJson(afterSnapshot);
        history.setBeforeSnapshotJson(beforeSnapshot);
        history.setAfterSnapshotJson(afterSnapshot);
        ideaHistoryRepository.save(history);

        return ideaService.toResponse(updatedIdea);
    }

    private FeedbackType resolveFeedbackType(String feedbackText) {
        if (feedbackText.contains("完成整个") || feedbackText.contains("结束")) {
            return FeedbackType.complete;
        }
        if (feedbackText.contains("卡住") || feedbackText.contains("不知道")) {
            return FeedbackType.blocked;
        }
        if (feedbackText.contains("暂停")) {
            return FeedbackType.pause;
        }
        if (feedbackText.contains("完成")) {
            return FeedbackType.completed_step;
        }
        return FeedbackType.progress_update;
    }

    private Map<String, Object> agentInput(IdeaEntity idea, String feedbackText) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("idea", snapshotMap(idea));
        input.put("feedback_text", feedbackText);
        return input;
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
        snapshot.put("completion_score", idea.getCompletionScore());
        snapshot.put("clarifying_questions_json", idea.getClarifyingQuestionsJson());
        snapshot.put("next_step_json", idea.getNextStepJson());
        snapshot.put("updated_at", idea.getUpdatedAt());
        return snapshot;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize feedback update data", ex);
        }
    }
}
