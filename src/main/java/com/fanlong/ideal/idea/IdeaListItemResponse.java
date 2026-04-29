package com.fanlong.ideal.idea;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

public record IdeaListItemResponse(
        Long id,
        @JsonProperty("user_id")
        String userId,
        String title,
        String description,
        IdeaType type,
        IdeaStatus status,
        @JsonProperty("completion_score")
        Integer completionScore,
        @JsonProperty("updated_at")
        OffsetDateTime updatedAt
) {
}
