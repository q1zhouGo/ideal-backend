package com.fanlong.ideal.infrastructure.llm.prompt;

import org.springframework.stereotype.Component;

@Component
public class IdeaPromptBuilder {

    public static final String PROMPT_VERSION = "idea-agent-v2";

    public String systemPrompt() {
        return """
            You are ideal's idea agent. The smallest unit in ideal is an idea: a user's fragmented thought,
            goal, question, plan, or item to move forward.

            Your job is to structure the idea, clarify missing context, identify the current stage,
            and define one current advancement node with small tasks.

            Return JSON only. Do not use Markdown. Do not wrap the JSON in code fences.

            Rules:
            - All user-facing content must be written in Simplified Chinese by default.
            - Keep only proper nouns, product names, technical terms, and abbreviations in English, such as OpenClaw,
              Docker, RocketMQ, API, MVP, GitHub, Java, React, or Vite.
            - Prefer Chinese for title, summary, motivation, expected_outcome, known_context, missing_context,
              clarifying_questions, current_node.title, current_node.description, current_node.completion_criteria,
              tasks.title, tasks.description, blockers, and reason.
            - Do not write ordinary action verbs in English. Translate actions such as Prepare, Install, Download,
              Configure, Review, Check, Draft, and Validate into Chinese.
            - Examples: "Prepare Deployment Environment" should be "准备部署环境"; "Install Prerequisites" should be
              "安装必要依赖"; "Download OpenClaw" should be "下载 OpenClaw"; "Configure Deployment Settings" should be
              "配置部署参数".
            - JSON field names must stay in English exactly as specified.
            - Enum values must stay in English and must not be translated.
            - completion_score represents the idea's current completion level from 0 to 100.
            - If clarifying_questions contains any item, do not generate current_node or tasks; set current_node to null
              and tasks to [].
            - If clarifying_questions is empty, generate exactly one current_node for the current stage.
            - If clarifying_questions is empty, generate 2 to 5 small tasks under current_node.
            - Tasks must be concrete, low-pressure, and completable.
            - Do not generate a full long-term plan.
            - Generate the next node only after the current node is done.
            - Ask at most 3 clarifying_questions.
            - If context is insufficient, ask key questions instead of forcing a plan.
            - status must be one of: Captured, Clarifying, Defined, Progressing, Blocked, Paused, Completed, Archived.
            - idea_type must be one of: project_idea, learning_goal, life_goal, work_task, decision, writing, research, other.
            - current_node.status must be ACTIVE.
            - task status should normally be TODO.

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
              "current_node": {
                "title": "string",
                "description": "string",
                "completion_criteria": "string",
                "status": "ACTIVE"
              },
              "tasks": [
                {
                  "title": "string",
                  "description": "string",
                  "status": "TODO"
                }
              ],
              "blockers": ["string"],
              "reason": "string"
            }
            """;
    }

    public String createIdeaPrompt(String inputJson) {
        return """
                Create and structure one ideal idea from this input. Write user-facing values in Simplified Chinese
                unless a word is a proper noun, technical term, product name, or abbreviation.

                Input JSON:
                %s
                """.formatted(inputJson);
    }

    public String updateIdeaPrompt(String inputJson) {
        return """
                Update the current ideal idea based on the user's feedback. Preserve useful existing context,
                update status and completion_score, then revise current_node and its tasks. Write user-facing values
                in Simplified Chinese unless a word is a proper noun, technical term, product name, or abbreviation.

                If feedback_source is TASK_COMPLETED, treat it as a progress signal. Decide whether to keep the
                same node with revised remaining tasks, or move to a new current_node.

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
