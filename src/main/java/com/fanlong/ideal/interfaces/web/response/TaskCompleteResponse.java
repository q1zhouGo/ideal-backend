package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;

public record TaskCompleteResponse(
        @JsonProperty("idea_id")
        Long ideaId,
        @JsonProperty("task_id")
        Long taskId,
        @JsonProperty("task_status")
        IdeaNodeTaskStatus taskStatus,
        @JsonProperty("feedback_id")
        Long feedbackId,
        @JsonProperty("processing_status")
        FeedbackProcessingStatus processingStatus
) {
}
