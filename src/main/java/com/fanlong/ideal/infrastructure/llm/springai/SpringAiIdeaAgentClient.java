package com.fanlong.ideal.infrastructure.llm.springai;

import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.application.result.CompletionDecisionResult;
import com.fanlong.ideal.infrastructure.llm.client.AgentRunRecorder;
import com.fanlong.ideal.infrastructure.llm.client.AgentRunRecorder.AgentRunRecord;
import com.fanlong.ideal.application.command.CreateIdeaAgentRequest;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentClient;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentException;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.application.command.UpdateIdeaAgentRequest;
import com.fanlong.ideal.infrastructure.llm.prompt.IdeaPromptBuilder;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import com.fanlong.ideal.domain.rules.ClarifyingQuestionRules;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.openai.api.ResponseFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(prefix = "ideal.agent", name = "provider", havingValue = "springai")
public class SpringAiIdeaAgentClient implements IdeaAgentClient {

    private final ChatClient chatClient;
    private final AgentRunRecorder agentRunRecorder;
    private final IdeaPromptBuilder promptBuilder;
    private final ObjectMapper objectMapper;
    private final String model;

    public SpringAiIdeaAgentClient(
            AgentRunRecorder agentRunRecorder,
            IdeaPromptBuilder promptBuilder,
            ObjectMapper objectMapper,
            @Value("${spring.ai.openai.api-key:}") String apiKey,
            @Value("${spring.ai.openai.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${spring.ai.openai.chat.options.model:deepseek-v4-flash}") String model
    ) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IdeaAgentException("DEEPSEEK_API_KEY is required when ideal.agent.provider=springai");
        }
        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .build();
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(0.2)
                .responseFormat(ResponseFormat.builder().type(ResponseFormat.Type.JSON_OBJECT).build())
                .build();
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(options)
                .build();
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(promptBuilder.systemPrompt())
                .build();
        this.agentRunRecorder = agentRunRecorder;
        this.promptBuilder = promptBuilder;
        this.objectMapper = objectMapper;
        this.model = model;
    }

    @Override
    public IdeaAgentResult createIdea(CreateIdeaAgentRequest request) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("idea_id", request.ideaId());
        input.put("user_id", request.userId());
        input.put("raw_input", request.rawInput());
        return execute("CREATE_IDEA", request.ideaId(), input, promptBuilder.createIdeaPrompt(toJson(input)));
    }

    @Override
    public IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request) {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("idea_id", request.ideaId());
        input.put("user_id", request.userId());
        input.put("raw_input", request.rawInput());
        input.put("title", request.title());
        input.put("summary", request.summary());
        input.put("idea_type", request.ideaType());
        input.put("status", request.currentStatus());
        input.put("completion_score", request.currentCompletionScore());
        input.put("motivation", request.motivation());
        input.put("expected_outcome", request.expectedOutcome());
        input.put("known_context", request.knownContext());
        input.put("missing_context", request.missingContext());
        input.put("clarifying_questions", request.clarifyingQuestions());
        input.put("next_step", request.nextStep());
        input.put("current_node", request.currentNode());
        input.put("tasks", request.tasks());
        input.put("completed_tasks", request.completedTasks());
        input.put("blockers", request.blockers());
        input.put("feedback_source", request.feedbackSource());
        input.put("feedback_text", request.feedbackText());
        return execute("UPDATE_IDEA", request.ideaId(), input, promptBuilder.updateIdeaPrompt(toJson(input)));
    }

    private IdeaAgentResult execute(String runType, Long ideaId, Map<String, Object> input, String userPrompt) {
        OffsetDateTime startedAt = OffsetDateTime.now();
        long startNanos = System.nanoTime();
        String inputJson = toJson(input);
        String outputJson = "{}";
        Integer inputTokens = null;
        Integer outputTokens = null;

        try {
            ChatCall firstCall = callModel(userPrompt);
            outputJson = firstCall.content();
            inputTokens = firstCall.inputTokens();
            outputTokens = firstCall.outputTokens();

            IdeaAgentResult result;
            try {
                result = parseAndValidate(outputJson);
            } catch (RuntimeException parseError) {
                ChatCall retryCall = callModel(promptBuilder.repairPrompt(userPrompt, outputJson, parseError.getMessage()));
                outputJson = retryCall.content();
                inputTokens = retryCall.inputTokens() == null ? inputTokens : retryCall.inputTokens();
                outputTokens = retryCall.outputTokens() == null ? outputTokens : retryCall.outputTokens();
                result = parseAndValidate(outputJson);
            }

            record(ideaId, runType, "SUCCESS", inputJson, toJson(result), null, inputTokens, outputTokens, startedAt, startNanos);
            return result;
        } catch (Exception ex) {
            String message = ex.getMessage() == null ? "Unknown Spring AI agent error" : ex.getMessage();
            record(ideaId, runType, "FAILED", inputJson, toJson(Map.of("raw_output", outputJson)), message,
                    inputTokens, outputTokens, startedAt, startNanos);
            throw new IdeaAgentException("Spring AI idea agent failed: " + message, ex);
        }
    }

    private ChatCall callModel(String userPrompt) {
        ChatResponse response = chatClient.prompt()
                .user(userPrompt)
                .call()
                .chatResponse();
        String content = response.getResult().getOutput().getText();
        Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
        return new ChatCall(
                content == null ? "" : content,
                usage == null ? null : usage.getPromptTokens(),
                usage == null ? null : usage.getCompletionTokens()
        );
    }

    private IdeaAgentResult parseAndValidate(String content) {
        String json = extractJson(content);
        IdeaAgentResult result;
        try {
            result = objectMapper.readValue(json, IdeaAgentResult.class);
        } catch (JacksonException ex) {
            throw new IdeaAgentException("Failed to parse model JSON output", ex);
        }
        validate(result);
        return result;
    }

    private String extractJson(String content) {
        String trimmed = content == null ? "" : content.trim();
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            return trimmed;
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        throw new IdeaAgentException("Model output is not a JSON object");
    }

    private void validate(IdeaAgentResult result) {
        if (result == null) {
            throw new IdeaAgentException("Model returned an empty result");
        }
        requireText(result.title(), "title");
        requireText(result.summary(), "summary");
        if (result.status() == null) {
            throw new IdeaAgentException("status is required");
        }
        if (result.ideaType() == null) {
            throw new IdeaAgentException("idea_type is required");
        }
        if (result.completionScore() < 0 || result.completionScore() > 100) {
            throw new IdeaAgentException("completion_score must be between 0 and 100");
        }
        CompletionDecisionResult decision = result.completionDecision();
        if (decision == null) {
            throw new IdeaAgentException("completion_decision is required");
        }
        if (decision.completionScore() < 0 || decision.completionScore() > 100) {
            throw new IdeaAgentException("completion_decision.completion_score must be between 0 and 100");
        }
        List<String> questions = result.clarifyingQuestions() == null ? List.of() : result.clarifyingQuestions();
        if (questions.size() > 3) {
            throw new IdeaAgentException("clarifying_questions must contain at most 3 items");
        }
        if (ClarifyingQuestionRules.hasOpenQuestions(questions)) {
            return;
        }
        if (isCompleted(result, decision)) {
            return;
        }

        CurrentNodeResult currentNode = result.currentNode();
        if (currentNode == null) {
            throw new IdeaAgentException("current_node is required when clarifying_questions is empty");
        }
        requireText(currentNode.title(), "current_node.title");
        requireText(currentNode.completionCriteria(), "current_node.completion_criteria");

        List<NodeTaskResult> tasks = result.tasks() == null ? List.of() : result.tasks();
        if (tasks.size() > 5) {
            throw new IdeaAgentException("tasks must contain at most 5 items");
        }
        for (NodeTaskResult task : tasks) {
            requireText(task.title(), "tasks.title");
        }

        IdeaStatus.valueOf(result.status().name());
        IdeaType.valueOf(result.ideaType().name());
    }

    private boolean isCompleted(IdeaAgentResult result, CompletionDecisionResult decision) {
        if (decision == null) {
            return result.status() == IdeaStatus.Completed || result.completionScore() >= 100;
        }
        if (decision.isComplete()) {
            return true;
        }
        List<String> requiredWork = decision.requiredRemainingWork() == null ? List.of() : decision.requiredRemainingWork();
        return requiredWork.isEmpty();
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IdeaAgentException(fieldName + " is required");
        }
    }

    private void record(
            Long ideaId,
            String runType,
            String status,
            String inputJson,
            String outputJson,
            String errorMessage,
            Integer inputTokens,
            Integer outputTokens,
            OffsetDateTime startedAt,
            long startNanos
    ) {
        OffsetDateTime finishedAt = OffsetDateTime.now();
        long latencyMs = Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
        agentRunRecorder.record(new AgentRunRecord(
                ideaId,
                runType,
                status,
                inputJson,
                outputJson,
                errorMessage,
                model,
                IdeaPromptBuilder.PROMPT_VERSION,
                inputTokens,
                outputTokens,
                latencyMs,
                startedAt,
                finishedAt
        ));
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IdeaAgentException("Failed to serialize agent data", ex);
        }
    }

    private record ChatCall(String content, Integer inputTokens, Integer outputTokens) {
    }
}
