package com.fanlong.ideal.application.result;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import java.util.List;

public record IdeaAgentResult(
        String title,
        String summary,
        @JsonProperty("idea_type")
        IdeaType ideaType,
        IdeaStatus status,
        @JsonProperty("completion_score")
        int completionScore,
        @JsonProperty("completion_decision")
        CompletionDecisionResult completionDecision,
        String motivation,
        @JsonProperty("expected_outcome")
        String expectedOutcome,
        @JsonProperty("known_context")
        List<String> knownContext,
        @JsonProperty("missing_context")
        List<String> missingContext,
        @JsonProperty("clarifying_questions")
        List<String> clarifyingQuestions,
        @JsonProperty("next_step")
        NextStepResult nextStep,
        @JsonProperty("current_node")
        CurrentNodeResult currentNode,
        List<NodeTaskResult> tasks,
        List<String> blockers,
        String reason
) {
}
