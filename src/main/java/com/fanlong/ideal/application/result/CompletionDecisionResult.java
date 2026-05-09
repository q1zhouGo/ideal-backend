package com.fanlong.ideal.application.result;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record CompletionDecisionResult(
        @JsonProperty("is_complete")
        boolean isComplete,
        @JsonProperty("completion_score")
        int completionScore,
        String reason,
        @JsonProperty("required_remaining_work")
        List<String> requiredRemainingWork,
        @JsonProperty("optional_suggestions")
        List<String> optionalSuggestions,
        @JsonProperty("should_create_next_node")
        boolean shouldCreateNextNode
) {
}
