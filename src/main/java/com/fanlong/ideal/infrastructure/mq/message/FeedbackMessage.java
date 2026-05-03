package com.fanlong.ideal.infrastructure.mq.message;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FeedbackMessage(
        @JsonProperty("feedback_id")
        Long feedbackId,
        @JsonProperty("idea_id")
        Long ideaId,
        @JsonProperty("source")
        String source
) {
}
