package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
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
