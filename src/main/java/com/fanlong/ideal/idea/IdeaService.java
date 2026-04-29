package com.fanlong.ideal.idea;

import com.fanlong.ideal.agent.CreateIdeaAgentRequest;
import com.fanlong.ideal.agent.IdeaAgentClient;
import com.fanlong.ideal.agent.IdeaAgentResult;
import com.fanlong.ideal.agent.NextStepResult;
import java.util.List;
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

    private final IdeaRepository ideaRepository;
    private final IdeaAgentClient ideaAgentClient;
    private final ObjectMapper objectMapper;

    public IdeaService(IdeaRepository ideaRepository, IdeaAgentClient ideaAgentClient, ObjectMapper objectMapper) {
        this.ideaRepository = ideaRepository;
        this.ideaAgentClient = ideaAgentClient;
        this.objectMapper = objectMapper;
    }

    public IdeaResponse createIdea(CreateIdeaRequest request) {
        IdeaAgentResult result = ideaAgentClient.createIdea(
                new CreateIdeaAgentRequest(request.userId(), request.rawInput())
        );

        IdeaEntity entity = new IdeaEntity();
        entity.setUserId(request.userId());
        entity.setRawInput(request.rawInput());
        entity.setTitle(result.title());
        entity.setDescription(result.description());
        entity.setType(result.type());
        entity.setStatus(result.status());
        entity.setCompletionScore(result.completionScore());
        entity.setClarifyingQuestionsJson(toJson(result.clarifyingQuestions()));
        entity.setNextStepJson(toJson(result.nextStep()));

        return toResponse(ideaRepository.save(entity));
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

    private IdeaResponse toResponse(IdeaEntity entity) {
        return new IdeaResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getRawInput(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getType(),
                entity.getStatus(),
                entity.getCompletionScore(),
                readClarifyingQuestions(entity.getClarifyingQuestionsJson()),
                readNextStep(entity.getNextStepJson()),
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
                entity.getType(),
                entity.getStatus(),
                entity.getCompletionScore(),
                entity.getUpdatedAt()
        );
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

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Failed to serialize idea data", ex);
        }
    }
}
