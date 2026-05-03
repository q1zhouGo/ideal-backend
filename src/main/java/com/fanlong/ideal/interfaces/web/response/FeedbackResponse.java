package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;

public record FeedbackResponse(
        @JsonProperty("feedback_id")
        Long feedbackId,
        @JsonProperty("idea_id")
        Long ideaId,
        @JsonProperty("processing_status")
        FeedbackProcessingStatus processingStatus
) {
}
