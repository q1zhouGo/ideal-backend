package com.fanlong.ideal.infrastructure.llm.client;

import com.fanlong.ideal.infrastructure.persistence.entity.AgentRunEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.AgentRunRepository;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;

@Component
public class AgentRunRecorder {

    private final AgentRunRepository agentRunRepository;
    private final EntityManager entityManager;

    public AgentRunRecorder(AgentRunRepository agentRunRepository, EntityManager entityManager) {
        this.agentRunRepository = agentRunRepository;
        this.entityManager = entityManager;
    }

    public void record(AgentRunRecord record) {
        AgentRunEntity entity = new AgentRunEntity();
        if (record.ideaId() != null) {
            entity.setIdea(entityManager.getReference(IdeaEntity.class, record.ideaId()));
        }
        entity.setRunType(record.runType());
        entity.setStatus(record.status());
        entity.setInputJson(record.inputJson());
        entity.setOutputJson(record.outputJson());
        entity.setErrorMessage(record.errorMessage());
        entity.setModel(record.model());
        entity.setPromptVersion(record.promptVersion());
        entity.setInputTokens(record.inputTokens());
        entity.setOutputTokens(record.outputTokens());
        entity.setLatencyMs(record.latencyMs());
        entity.setStartedAt(record.startedAt());
        entity.setFinishedAt(record.finishedAt());
        agentRunRepository.save(entity);
    }

    public record AgentRunRecord(
            Long ideaId,
            String runType,
            String status,
            String inputJson,
            String outputJson,
            String errorMessage,
            String model,
            String promptVersion,
            Integer inputTokens,
            Integer outputTokens,
            Long latencyMs,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt
    ) {
    }
}
