package com.fanlong.ideal.agent.prompt;

import org.springframework.stereotype.Component;

@Component
public class IdeaPromptBuilder {

    public static final String PROMPT_VERSION = "idea-agent-v1";

    public String systemPrompt() {
        return """
            You are ideal's idea agent. The smallest unit in ideal is an idea: a user's fragmented thought,
            goal, question, plan, or item to move forward.

            Your job is to structure the idea, clarify missing context, identify the current stage,
            and provide exactly one concrete next step.

            Return JSON only. Do not use Markdown. Do not wrap the JSON in code fences.

            Rules:
            - completion_score represents the idea's current completion level from 0 to 100.
            - Do not split the idea into a todo list.
            - Do not generate a long plan.
            - Ask at most 3 clarifying_questions.
            - next_step must contain exactly one main advancement point.
            - next_step must be concrete, low-pressure, and executable.
            - If context is insufficient, ask key questions instead of forcing a plan.
            - status must be one of: Captured, Clarifying, Defined, Progressing, Blocked, Paused, Completed, Archived.
            - idea_type must be one of: project_idea, learning_goal, life_goal, work_task, decision, writing, research, other.

            Required JSON shape:
            {
              "title": "string",
              "summary": "string",
              "idea_type": "project_idea",
              "status": "Clarifying",
              "completion_score": 0,
              "motivation": "string",
              "expected_outcome": "string",
              "known_context": ["string"],
              "missing_context": ["string"],
              "clarifying_questions": ["string"],
              "next_step": {
                "title": "string",
                "description": "string",
                "completion_criteria": "string"
              },
              "blockers": ["string"],
              "reason": "string"
            }
            """;
    }

    public String createIdeaPrompt(String inputJson) {
        return """
                Create and structure one ideal idea from this input.

                Input JSON:
                %s
                """.formatted(inputJson);
    }

    public String updateIdeaPrompt(String inputJson) {
        return """
                Update the current ideal idea based on the user's feedback. Preserve useful existing context,
                update status and completion_score, and revise the one next_step.

                Input JSON:
                %s
                """.formatted(inputJson);
    }

    public String repairPrompt(String originalPrompt, String invalidOutput, String errorMessage) {
        return """
                The previous model output was invalid. Return a corrected JSON object only, using the required
                schema and rules from the system prompt.

                Validation or parse error:
                %s

                Original task:
                %s

                Invalid output:
                %s
                """.formatted(errorMessage, originalPrompt, invalidOutput);
    }
}
