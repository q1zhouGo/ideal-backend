package com.fanlong.ideal.idea;

import com.fanlong.ideal.agent.core.CreateIdeaAgentRequest;
import com.fanlong.ideal.agent.core.IdeaAgentClient;
import com.fanlong.ideal.agent.core.IdeaAgentException;
import com.fanlong.ideal.agent.core.IdeaAgentResult;
import com.fanlong.ideal.agent.core.NextStepResult;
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
    private final ObjectMapper objectMapper;

    public IdeaService(IdeaRepository ideaRepository, IdeaAgentClient ideaAgentClient, ObjectMapper objectMapper) {
        this.ideaRepository = ideaRepository;
        this.ideaAgentClient = ideaAgentClient;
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

        capturedIdea.setTitle(result.title());
        capturedIdea.setDescription(result.summary());
        capturedIdea.setType(result.ideaType());
        capturedIdea.setStatus(result.status());
        capturedIdea.setCompletionScore(result.completionScore());
        capturedIdea.setContextJson(toJson(contextMap(result)));
        capturedIdea.setClarifyingQuestionsJson(toJson(result.clarifyingQuestions()));
        capturedIdea.setNextStepJson(toJson(result.nextStep()));

        return toResponse(ideaRepository.save(capturedIdea));
    }

    public List<IdeaListItemResponse> listIdeas(String userId) {
        return ideaRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(this::toListItemResponse)
                .toList();
    }

    public IdeaResponse getIdea(Long id) {
        return ideaRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Idea not found"));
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
                stringListValue(context, "blockers"),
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
            return objectMapper.readValue(json, NextStepResult.class);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Invalid next step JSON", ex);
        }
    }

    private Map<String, Object> contextMap(IdeaAgentResult result) {
        return Map.of(
                "motivation", safe(result.motivation()),
                "expected_outcome", safe(result.expectedOutcome()),
                "known_context", safeList(result.knownContext()),
                "missing_context", safeList(result.missingContext()),
                "blockers", result.blockers() == null ? List.of() : result.blockers()
        );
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
            throw new IllegalStateException("Failed to serialize idea data", ex);
        }
    }
}
