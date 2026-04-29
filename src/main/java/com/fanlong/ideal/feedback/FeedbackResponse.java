package com.fanlong.ideal.feedback;

import com.fasterxml.jackson.annotation.JsonProperty;

public record FeedbackResponse(
        @JsonProperty("feedback_id")
        Long feedbackId,
        @JsonProperty("idea_id")
        Long ideaId,
        @JsonProperty("processing_status")
        FeedbackProcessingStatus processingStatus
) {
}
