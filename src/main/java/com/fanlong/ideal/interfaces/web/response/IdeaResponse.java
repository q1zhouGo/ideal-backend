package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeResponse;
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
        String summary,
        IdeaType type,
        @JsonProperty("idea_type")
        IdeaType ideaType,
        IdeaStatus status,
        @JsonProperty("completion_score")
        Integer completionScore,
        String motivation,
        @JsonProperty("expected_outcome")
        String expectedOutcome,
        @JsonProperty("known_context")
        List<String> knownContext,
        @JsonProperty("missing_context")
        List<String> missingContext,
        @JsonProperty("clarifying_questions")
        List<String> clarifyingQuestions,
        @JsonProperty("next_step")
        NextStepResult nextStep,
        @JsonProperty("active_node")
        IdeaNodeResponse activeNode,
        @JsonProperty("latest_processing_status")
        FeedbackProcessingStatus latestProcessingStatus,
        List<String> blockers,
        @JsonProperty("optional_suggestions")
        List<String> optionalSuggestions,
        @JsonProperty("created_at")
        OffsetDateTime createdAt,
        @JsonProperty("updated_at")
        OffsetDateTime updatedAt,
        @JsonProperty("archived_at")
        OffsetDateTime archivedAt
) {
}
