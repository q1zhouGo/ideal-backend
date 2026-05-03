package com.fanlong.ideal.application.result;

import com.fasterxml.jackson.annotation.JsonProperty;

public record NextStepResult(
        String title,
        String description,
        @JsonProperty("completion_criteria")
        String completionCriteria
) {
}
