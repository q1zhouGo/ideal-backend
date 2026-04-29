package com.fanlong.ideal.agent.core;

import com.fasterxml.jackson.annotation.JsonProperty;

public record NextStepResult(
        String title,
        String description,
        @JsonProperty("completion_criteria")
        String completionCriteria
) {
}
