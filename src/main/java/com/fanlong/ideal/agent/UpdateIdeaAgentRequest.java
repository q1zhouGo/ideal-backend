package com.fanlong.ideal.agent;

import com.fanlong.ideal.idea.IdeaStatus;

public record UpdateIdeaAgentRequest(
        Long ideaId,
        String userId,
        String title,
        String description,
        IdeaStatus currentStatus,
        int currentCompletionScore,
        String feedbackText
) {
}
