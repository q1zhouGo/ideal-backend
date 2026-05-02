package com.fanlong.ideal.agent.core;

import com.fanlong.ideal.idea.IdeaStatus;
import com.fanlong.ideal.idea.IdeaType;
import java.util.List;

public record UpdateIdeaAgentRequest(
        Long ideaId,
        String userId,
        String rawInput,
        String title,
        String summary,
        IdeaType ideaType,
        IdeaStatus currentStatus,
        int currentCompletionScore,
        String motivation,
        String expectedOutcome,
        List<String> knownContext,
        List<String> missingContext,
        List<String> clarifyingQuestions,
        NextStepResult nextStep,
        CurrentNodeResult currentNode,
        List<NodeTaskResult> tasks,
        List<String> blockers,
        String feedbackSource,
        String feedbackText
) {
}
