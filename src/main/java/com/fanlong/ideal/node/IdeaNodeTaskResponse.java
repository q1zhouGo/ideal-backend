package com.fanlong.ideal.node;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

public record IdeaNodeTaskResponse(
        Long id,
        String title,
        String description,
        IdeaNodeTaskStatus status,
        @JsonProperty("order_index")
        Integer orderIndex,
        @JsonProperty("completed_at")
        OffsetDateTime completedAt
) {
}
