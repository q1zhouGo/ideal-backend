package com.fanlong.ideal.application.service;

import com.fanlong.ideal.application.command.CreateIdeaAgentRequest;
import com.fanlong.ideal.application.result.CompletionDecisionResult;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentClient;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentException;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.request.CreateIdeaRequest;
import com.fanlong.ideal.interfaces.web.response.IdeaListItemResponse;
import com.fanlong.ideal.interfaces.web.response.IdeaResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdeaService {

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final IdeaRepository ideaRepository;
    private final IdeaAgentClient ideaAgentClient;
    private final IdeaNodeLifecycleService ideaNodeLifecycleService;
    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final ObjectMapper objectMapper;

    public IdeaService(
            IdeaRepository ideaRepository,
            IdeaAgentClient ideaAgentClient,
            IdeaNodeLifecycleService ideaNodeLifecycleService,
            IdeaFeedbackRepository ideaFeedbackRepository,
            ObjectMapper objectMapper
    ) {
        this.ideaRepository = ideaRepository;
        this.ideaAgentClient = ideaAgentClient;
        this.ideaNodeLifecycleService = ideaNodeLifecycleService;
        this.ideaFeedbackRepository = ideaFeedbackRepository;
        this.objectMapper = objectMapper;
    }

    public IdeaResponse createIdea(CreateIdeaRequest request) {
        IdeaEntity entity = new IdeaEntity();
        entity.setUserId(request.userId());
        entity.setRawInput(request.rawInput());
        entity.setTitle(initialTitle(request.rawInput()));
        entity.setDescription("");
        entity.setType(IdeaType.other);
        entity.setStatus(IdeaStatus.Captured);
        entity.setCompletionScore(0);
        entity.setContextJson("{}");
        entity.setClarifyingQuestionsJson("[]");
        entity.setNextStepJson("{}");
        IdeaEntity capturedIdea = ideaRepository.save(entity);

        IdeaAgentResult result;
        try {
            result = ideaAgentClient.createIdea(new CreateIdeaAgentRequest(
                    capturedIdea.getId(),
                    request.userId(),
                    request.rawInput()
            ));
        } catch (IdeaAgentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, ex.getMessage(), ex);
        }

        applyAgentResult(capturedIdea, result);
        IdeaEntity savedIdea = ideaRepository.save(capturedIdea);
        ideaNodeLifecycleService.replaceActiveNode(savedIdea, result);

        return toResponse(savedIdea);
    }

    public List<IdeaListItemResponse> listIdeas(String userId) {
        return ideaRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(this::toListItemResponse)
                .toList();
    }

    public IdeaResponse getIdea(Long id) {
        return ideaRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "idea 不存在"));
    }

    public IdeaResponse toResponse(IdeaEntity entity) {
        Map<String, Object> context = readContext(entity.getContextJson());
        return new IdeaResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getRawInput(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getDescription(),
                entity.getType(),
                entity.getType(),
                entity.getStatus(),
                entity.getCompletionScore(),
                stringValue(context, "motivation"),
                stringValue(context, "expected_outcome"),
                stringListValue(context, "known_context"),
                stringListValue(context, "missing_context"),
                readClarifyingQuestions(entity.getClarifyingQuestionsJson()),
                readNextStep(entity.getNextStepJson()),
                ideaNodeLifecycleService.toActiveNodeResponse(entity.getId()),
                latestProcessingStatus(entity.getId()),
                stringListValue(context, "blockers"),
                stringListValue(context, "optional_suggestions"),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getArchivedAt()
        );
    }

    private IdeaListItemResponse toListItemResponse(IdeaEntity entity) {
        return new IdeaListItemResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getDescription(),
                entity.getType(),
                entity.getType(),
                entity.getStatus(),
                entity.getCompletionScore(),
                readNextStep(entity.getNextStepJson()),
                entity.getUpdatedAt()
        );
    }

    public void applyAgentResult(IdeaEntity idea, IdeaAgentResult result) {
        idea.setTitle(result.title());
        idea.setDescription(result.summary());
        idea.setType(result.ideaType());
        boolean complete = shouldMarkComplete(result);
        idea.setStatus(complete ? IdeaStatus.Completed : result.status());
        idea.setCompletionScore(complete ? 100 : completionScore(result));
        idea.setContextJson(toJson(contextMap(result)));
        idea.setClarifyingQuestionsJson(toJson(complete ? List.of() : result.clarifyingQuestions()));
        idea.setNextStepJson(toJson(complete ? Map.of() : nextStepOrEmpty(result)));
    }

    public Map<String, Object> readContext(String json) {
        try {
            if (json == null || json.isBlank()) {
                return Map.of();
            }
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Invalid idea context JSON", ex);
        }
    }

    private List<String> readClarifyingQuestions(String json) {
        try {
            return objectMapper.readValue(json, STRING_LIST_TYPE);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Invalid clarifying questions JSON", ex);
        }
    }

    private NextStepResult readNextStep(String json) {
        try {
            if (json == null || json.isBlank()) {
                return null;
            }
            return objectMapper.readValue(json, NextStepResult.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Invalid next step JSON", ex);
        }
    }

    private FeedbackProcessingStatus latestProcessingStatus(Long ideaId) {
        return ideaFeedbackRepository.findFirstByIdeaIdOrderByCreatedAtDesc(ideaId)
                .map(feedback -> feedback.getProcessingStatus())
                .orElse(null);
    }

    private Object nextStepOrEmpty(IdeaAgentResult result) {
        if (result.nextStep() != null) {
            return result.nextStep();
        }
        if (result.currentNode() == null) {
            return Map.of();
        }
        return Map.of(
                "title", safe(result.currentNode().title()),
                "description", safe(result.currentNode().description()),
                "completion_criteria", safe(result.currentNode().completionCriteria())
        );
    }

    private Map<String, Object> contextMap(IdeaAgentResult result) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("motivation", safe(result.motivation()));
        context.put("expected_outcome", safe(result.expectedOutcome()));
        context.put("known_context", safeList(result.knownContext()));
        context.put("missing_context", shouldMarkComplete(result) ? List.of() : safeList(result.missingContext()));
        context.put("blockers", result.blockers() == null ? List.of() : result.blockers());
        context.put("optional_suggestions", optionalSuggestions(result));
        if (result.completionDecision() != null) {
            context.put("completion_decision", result.completionDecision());
        }
        return context;
    }

    private boolean shouldMarkComplete(IdeaAgentResult result) {
        CompletionDecisionResult decision = result.completionDecision();
        if (decision == null) {
            return result.status() == IdeaStatus.Completed || result.completionScore() >= 100;
        }
        if (decision.isComplete()) {
            return true;
        }
        return safeList(decision.requiredRemainingWork()).isEmpty();
    }

    private int completionScore(IdeaAgentResult result) {
        CompletionDecisionResult decision = result.completionDecision();
        int score = decision == null ? result.completionScore() : decision.completionScore();
        return Math.max(0, Math.min(100, score));
    }

    private List<String> optionalSuggestions(IdeaAgentResult result) {
        CompletionDecisionResult decision = result.completionDecision();
        if (decision == null) {
            return List.of();
        }
        return safeList(decision.optionalSuggestions());
    }

    private String stringValue(Map<String, Object> context, String key) {
        Object value = context.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private List<String> stringListValue(Map<String, Object> context, String key) {
        Object value = context.get(key);
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        if (value == null || String.valueOf(value).isBlank()) {
            return List.of();
        }
        return List.of(String.valueOf(value));
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private List<String> safeList(List<String> value) {
        return value == null ? List.of() : value;
    }

    private String initialTitle(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return "Untitled idea";
        }
        String trimmed = rawInput.trim();
        return trimmed.length() > 40 ? trimmed.substring(0, 40) : trimmed;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("idea 数据序列化失败", ex);
        }
    }
}
