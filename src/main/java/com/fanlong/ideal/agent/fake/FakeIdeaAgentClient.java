package com.fanlong.ideal.agent.fake;

import com.fanlong.ideal.agent.core.CreateIdeaAgentRequest;
import com.fanlong.ideal.agent.core.IdeaAgentClient;
import com.fanlong.ideal.agent.core.IdeaAgentResult;
import com.fanlong.ideal.agent.core.NextStepResult;
import com.fanlong.ideal.agent.core.UpdateIdeaAgentRequest;
import com.fanlong.ideal.idea.IdeaStatus;
import com.fanlong.ideal.idea.IdeaType;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "ideal.agent", name = "provider", havingValue = "fake", matchIfMissing = true)
public class FakeIdeaAgentClient implements IdeaAgentClient {

    @Override
    public IdeaAgentResult createIdea(CreateIdeaAgentRequest request) {
        String rawInput = request.rawInput().trim();
        String title = rawInput.length() > 40 ? rawInput.substring(0, 40) : rawInput;

        return new IdeaAgentResult(
                title,
                "A structured idea drafted from the user's raw input.",
                IdeaType.project_idea,
                IdeaStatus.Clarifying,
                25,
                "Make the idea easier to understand and move forward.",
                "A concrete next step is clear enough to try.",
                List.of("The user shared the raw idea: " + rawInput),
                List.of("The desired outcome, audience, and priority are not clear yet."),
                List.of(
                        "What concrete outcome should this idea produce?",
                        "Who is the intended user or audience?",
                        "What deadline or priority should guide the next step?"
                ),
                new NextStepResult(
                        "Clarify the first milestone",
                        "Define the smallest useful result that would make this idea actionable.",
                        "A clear milestone, owner, and acceptance criteria are written down."
                ),
                List.of(),
                "Created from raw input using fake agent."
        );
    }

    @Override
    public IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request) {
        String feedbackText = request.feedbackText().trim();
        IdeaStatus status = IdeaStatus.Progressing;
        int completionScore = Math.min(100, request.currentCompletionScore() + 15);
        String reason = "Updated from user feedback.";

        if (feedbackText.contains("完成整个") || feedbackText.contains("结束")) {
            status = IdeaStatus.Completed;
            completionScore = Math.max(90, completionScore);
            reason = "User indicated the whole idea is complete.";
        } else if (feedbackText.contains("卡住") || feedbackText.contains("不知道")) {
            status = IdeaStatus.Blocked;
            completionScore = request.currentCompletionScore();
            reason = "User reported a blocker.";
        } else if (feedbackText.contains("暂停")) {
            status = IdeaStatus.Paused;
            completionScore = request.currentCompletionScore();
            reason = "User paused the idea.";
        } else if (feedbackText.contains("完成")) {
            status = IdeaStatus.Progressing;
            completionScore = Math.min(100, request.currentCompletionScore() + 15);
            reason = "User completed a step and can continue progressing.";
        }

        return new IdeaAgentResult(
                request.title(),
                request.summary(),
                request.ideaType(),
                status,
                completionScore,
                request.motivation(),
                request.expectedOutcome(),
                request.knownContext(),
                status == IdeaStatus.Blocked
                        ? List.of("The latest feedback indicates an unresolved blocker.")
                        : request.missingContext(),
                nextQuestionsFor(status),
                nextStepFor(status),
                status == IdeaStatus.Blocked ? List.of(feedbackText) : List.of(),
                reason
        );
    }

    private List<String> nextQuestionsFor(IdeaStatus status) {
        if (status == IdeaStatus.Blocked) {
            return List.of(
                    "What specific obstacle is preventing progress?",
                    "What information or resource would unblock the next step?"
            );
        }
        if (status == IdeaStatus.Paused || status == IdeaStatus.Completed) {
            return List.of();
        }
        return List.of(
                "What result should be finished next?",
                "What risk should be checked before continuing?"
        );
    }

    private NextStepResult nextStepFor(IdeaStatus status) {
        if (status == IdeaStatus.Blocked) {
            return new NextStepResult(
                    "Identify the blocker",
                    "Write down the exact missing information, decision, or dependency.",
                    "The blocker is specific enough that a follow-up action can be assigned."
            );
        }
        if (status == IdeaStatus.Paused) {
            return new NextStepResult(
                    "Set a resume condition",
                    "Decide when or why this idea should become active again.",
                    "A clear resume date or trigger is recorded."
            );
        }
        if (status == IdeaStatus.Completed) {
            return new NextStepResult(
                    "Close out the idea",
                    "Record the final outcome and any lessons learned.",
                    "The final result is documented and no active next action remains."
            );
        }
        return new NextStepResult(
                "Continue the next milestone",
                "Use the latest feedback to pick one concrete action that advances the idea.",
                "The next action is small, testable, and tied to the desired outcome."
        );
    }
}
