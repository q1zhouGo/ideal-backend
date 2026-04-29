package com.fanlong.ideal.idea;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.agent.NextStepResult;
import java.time.OffsetDateTime;
import java.util.List;

public record IdeaResponse(
        Long id,
        @JsonProperty("user_id")
        String userId,
        @JsonProperty("raw_input")
        String rawInput,
        String title,
        String description,
        IdeaType type,
        IdeaStatus status,
        @JsonProperty("completion_score")
        Integer completionScore,
        @JsonProperty("clarifying_questions")
        List<String> clarifyingQuestions,
        @JsonProperty("next_step")
        NextStepResult nextStep,
        @JsonProperty("created_at")
        OffsetDateTime createdAt,
        @JsonProperty("updated_at")
        OffsetDateTime updatedAt,
        @JsonProperty("archived_at")
        OffsetDateTime archivedAt
) {
}
