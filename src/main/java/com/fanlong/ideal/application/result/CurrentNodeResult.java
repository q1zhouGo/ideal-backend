package com.fanlong.ideal.application.result;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;

public record CurrentNodeResult(
        String title,
        String description,
        @JsonProperty("completion_criteria")
        String completionCriteria,
        IdeaNodeStatus status
) {
}
