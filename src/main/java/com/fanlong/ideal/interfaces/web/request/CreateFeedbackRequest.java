package com.fanlong.ideal.interfaces.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record CreateFeedbackRequest(
        @JsonProperty("user_id")
        @NotBlank
        String userId,

        @JsonProperty("feedback_text")
        @NotBlank
        String feedbackText
) {
}
