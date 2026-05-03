package com.fanlong.ideal.interfaces.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

public record CreateIdeaRequest(
        @JsonProperty("user_id")
        @NotBlank
        String userId,

        @JsonProperty("raw_input")
        @NotBlank
        String rawInput
) {
}
