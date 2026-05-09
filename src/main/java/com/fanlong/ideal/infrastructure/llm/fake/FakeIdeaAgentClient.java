package com.fanlong.ideal.infrastructure.llm.fake;

import com.fanlong.ideal.application.command.CreateIdeaAgentRequest;
import com.fanlong.ideal.application.result.CompletionDecisionResult;
import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.infrastructure.llm.client.IdeaAgentClient;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.application.command.UpdateIdeaAgentRequest;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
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
        boolean readyToPlan = rawInput.contains("无需澄清");
        IdeaStatus status = readyToPlan ? IdeaStatus.Defined : IdeaStatus.Clarifying;

        return new IdeaAgentResult(
                title,
                "根据用户输入整理出的结构化 idea。",
                IdeaType.project_idea,
                status,
                25,
                readyToPlan
                        ? incompleteDecision(25, List.of("完成当前推进节点"), true)
                        : incompleteDecision(25, List.of("补充关键澄清信息"), false),
                "把碎片想法整理清楚，让它更容易被推进。",
                "明确一个可以低压力尝试的当前推进节点。",
                List.of("用户输入了原始 idea：" + rawInput),
                readyToPlan ? List.of() : List.of("还需要明确期望结果、适用对象和优先级。"),
                readyToPlan ? List.of() : List.of(
                        "这个 idea 最希望产生什么具体结果？",
                        "它主要面向谁，或会被谁使用？",
                        "下一步需要参考什么时间要求或优先级？"
                ),
                nextStepFor(status),
                readyToPlan ? nodeFor(status) : null,
                readyToPlan ? tasksFor(status) : List.of(),
                List.of(),
                "已根据原始输入完成初步整理。"
        );
    }

    @Override
    public IdeaAgentResult updateIdea(UpdateIdeaAgentRequest request) {
        String feedbackText = request.feedbackText().trim();
        IdeaStatus status = IdeaStatus.Progressing;
        int completionScore = Math.min(100, request.currentCompletionScore() + 15);
        String reason = "已根据用户反馈更新。";

        if ("NODE_COMPLETED".equals(request.feedbackSource()) || feedbackText.contains("完成整个") || feedbackText.contains("结束")) {
            status = IdeaStatus.Completed;
            completionScore = 100;
            reason = "当前推进节点完成后，已达到 idea 的本轮完成标准。";
        } else if (feedbackText.contains("卡住") || feedbackText.contains("不知道")) {
            status = IdeaStatus.Blocked;
            completionScore = request.currentCompletionScore();
            reason = "用户反馈当前遇到阻碍。";
        } else if (feedbackText.contains("暂停")) {
            status = IdeaStatus.Paused;
            completionScore = request.currentCompletionScore();
            reason = "用户决定暂时暂停这个 idea。";
        } else if (feedbackText.contains("完成")) {
            status = IdeaStatus.Progressing;
            completionScore = Math.min(100, request.currentCompletionScore() + 15);
            reason = "用户完成了一个推进动作，可以继续进入下一步。";
        }

        CompletionDecisionResult completionDecision = completionDecisionFor(status, completionScore);
        CurrentNodeResult currentNode = completionDecision.isComplete() ? null : nodeFor(status);
        List<NodeTaskResult> tasks = completionDecision.isComplete() ? List.of() : tasksFor(status);

        return new IdeaAgentResult(
                request.title(),
                request.summary(),
                request.ideaType(),
                status,
                completionDecision.completionScore(),
                completionDecision,
                request.motivation(),
                request.expectedOutcome(),
                request.knownContext(),
                status == IdeaStatus.Blocked
                        ? List.of("最新反馈显示当前还有未解决的阻碍。")
                        : request.missingContext(),
                nextQuestionsFor(status),
                nextStepFor(status),
                currentNode,
                tasks,
                status == IdeaStatus.Blocked ? List.of(feedbackText) : List.of(),
                reason
        );
    }

    private CompletionDecisionResult completionDecisionFor(IdeaStatus status, int completionScore) {
        if (status == IdeaStatus.Completed) {
            return new CompletionDecisionResult(
                    true,
                    100,
                    "当前 idea 已达到本轮完成标准，剩余内容属于可选优化。",
                    List.of(),
                    List.of("整理最终成果", "记录一次简短复盘"),
                    false
            );
        }
        return incompleteDecision(
                completionScore,
                List.of("完成下一组必要推进动作"),
                status != IdeaStatus.Blocked
        );
    }

    private CompletionDecisionResult incompleteDecision(int completionScore, List<String> requiredRemainingWork, boolean shouldCreateNextNode) {
        return new CompletionDecisionResult(
                false,
                completionScore,
                "当前还有必要工作未完成。",
                requiredRemainingWork,
                List.of(),
                shouldCreateNextNode
        );
    }

    private List<String> nextQuestionsFor(IdeaStatus status) {
        if (status == IdeaStatus.Blocked) {
            return List.of(
                    "现在具体卡在哪个信息、资源或决策上？",
                    "什么帮助能让下一步重新推进起来？"
            );
        }
        return List.of();
    }

    private NextStepResult nextStepFor(IdeaStatus status) {
        if (status == IdeaStatus.Blocked) {
            return new NextStepResult(
                    "明确当前卡点",
                    "写下当前缺少的信息、决策或外部依赖。",
                    "卡点已经具体到可以安排一个后续动作。"
            );
        }
        if (status == IdeaStatus.Paused) {
            return new NextStepResult(
                    "设定恢复条件",
                    "决定这个 idea 什么时候、因为什么条件重新启动。",
                    "已经记录明确的恢复日期或触发条件。"
            );
        }
        if (status == IdeaStatus.Completed) {
            return new NextStepResult(
                    "收尾这个 idea",
                    "记录最终结果和一个可复用的经验。",
                    "最终结果已记录，并且没有剩余的主动推进动作。"
            );
        }
        return new NextStepResult(
                "继续推进当前节点",
                "根据最新反馈选择一个具体的小动作，让 idea 继续前进。",
                "下一步动作足够小、可验证，并且和期望结果有关。"
        );
    }

    private CurrentNodeResult nodeFor(IdeaStatus status) {
        NextStepResult nextStep = nextStepFor(status);
        return new CurrentNodeResult(
                nextStep.title(),
                nextStep.description(),
                nextStep.completionCriteria(),
                IdeaNodeStatus.ACTIVE
        );
    }

    private List<NodeTaskResult> tasksFor(IdeaStatus status) {
        if (status == IdeaStatus.Blocked) {
            return List.of(
                    new NodeTaskResult("写下具体卡点", "用一句话描述当前卡住的位置。", IdeaNodeTaskStatus.TODO),
                    new NodeTaskResult("列出需要的帮助", "写下一个信息、资源或决策需求。", IdeaNodeTaskStatus.TODO)
            );
        }
        if (status == IdeaStatus.Completed) {
            return List.of(
                    new NodeTaskResult("记录最终结果", "补充这个 idea 最终产出了什么。", IdeaNodeTaskStatus.TODO),
                    new NodeTaskResult("写一句复盘", "记录一个下次可复用的经验。", IdeaNodeTaskStatus.TODO)
            );
        }
        return List.of(
                new NodeTaskResult("确认当前目标", "写下这个节点完成后应该看到的结果。", IdeaNodeTaskStatus.TODO),
                new NodeTaskResult("完成一个小动作", "选择一个 10 分钟内能推进的动作并执行。", IdeaNodeTaskStatus.TODO),
                new NodeTaskResult("回传进展", "完成后告诉 ideal 发生了什么。", IdeaNodeTaskStatus.TODO)
        );
    }
}
