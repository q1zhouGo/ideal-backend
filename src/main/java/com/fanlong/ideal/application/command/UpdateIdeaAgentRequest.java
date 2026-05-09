package com.fanlong.ideal.application.command;

import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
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
        List<NodeTaskResult> completedTasks,
        List<String> blockers,
        String feedbackSource,
        String feedbackText
) {
}
