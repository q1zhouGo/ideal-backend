package com.fanlong.ideal.agent;

import com.fanlong.ideal.idea.IdeaStatus;
import com.fanlong.ideal.idea.IdeaType;
import java.util.List;

public record IdeaAgentResult(
        String title,
        String description,
        IdeaType type,
        IdeaStatus status,
        int completionScore,
        List<String> clarifyingQuestions,
        NextStepResult nextStep,
        String reason
) {
}
