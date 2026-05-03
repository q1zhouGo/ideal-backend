package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import java.time.OffsetDateTime;
import java.util.List;

public record IdeaNodeResponse(
        Long id,
        String title,
        String description,
        IdeaNodeStatus status,
        @JsonProperty("completion_criteria")
        String completionCriteria,
        @JsonProperty("order_index")
        Integer orderIndex,
        List<IdeaNodeTaskResponse> tasks,
        @JsonProperty("completed_at")
        OffsetDateTime completedAt
) {
}
