package com.fanlong.ideal.agent.core;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.node.IdeaNodeStatus;

public record CurrentNodeResult(
        String title,
        String description,
        @JsonProperty("completion_criteria")
        String completionCriteria,
        IdeaNodeStatus status
) {
}
