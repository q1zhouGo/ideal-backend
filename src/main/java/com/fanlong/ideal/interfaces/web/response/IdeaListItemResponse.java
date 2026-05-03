package com.fanlong.ideal.interfaces.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import java.time.OffsetDateTime;

public record IdeaListItemResponse(
        Long id,
        @JsonProperty("user_id")
        String userId,
        String title,
        String description,
        String summary,
        IdeaType type,
        @JsonProperty("idea_type")
        IdeaType ideaType,
        IdeaStatus status,
        @JsonProperty("completion_score")
        Integer completionScore,
        @JsonProperty("next_step")
        NextStepResult nextStep,
        @JsonProperty("updated_at")
        OffsetDateTime updatedAt
) {
}
