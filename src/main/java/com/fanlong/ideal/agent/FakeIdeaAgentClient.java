package com.fanlong.ideal.agent;

import com.fanlong.ideal.idea.IdeaStatus;
import com.fanlong.ideal.idea.IdeaType;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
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
                List.of(
                        "What concrete outcome should this idea produce?",
                        "Who is the intended user or audience?",
                        "What deadline or priority should guide the next step?"
                ),
                new NextStepResult(
                        "Clarify the first milestone",
                        "Define the smallest useful result that would make this idea actionable.",
                        "A clear milestone, owner, and acceptance criteria are written down."
                )
        );
    }

    @Override
    public IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request) {
        return createIdea(new CreateIdeaAgentRequest(request.userId(), request.rawInput()));
    }
}
