package com.fanlong.ideal.application.service;

import com.fanlong.ideal.application.result.CompletionDecisionResult;
import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.rules.ClarifyingQuestionRules;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeTaskEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeTaskRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeResponse;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeTaskResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class IdeaNodeLifecycleService {

    private final IdeaNodeRepository ideaNodeRepository;
    private final IdeaNodeTaskRepository ideaNodeTaskRepository;
    private final IdeaRepository ideaRepository;

    public IdeaNodeLifecycleService(
            IdeaNodeRepository ideaNodeRepository,
            IdeaNodeTaskRepository ideaNodeTaskRepository,
            IdeaRepository ideaRepository
    ) {
        this.ideaNodeRepository = ideaNodeRepository;
        this.ideaNodeTaskRepository = ideaNodeTaskRepository;
        this.ideaRepository = ideaRepository;
    }

    public void replaceActiveNode(IdeaEntity idea, IdeaAgentResult result) {
        if (shouldFinishIdea(result)) {
            retireCurrentActiveNode(idea);
            markIdeaCompleted(idea);
            return;
        }

        if (ClarifyingQuestionRules.hasOpenQuestions(result.clarifyingQuestions())) {
            retireCurrentActiveNode(idea);
            return;
        }

        CompletionDecisionResult decision = result.completionDecision();
        if (decision != null && !decision.shouldCreateNextNode()) {
            return;
        }

        CurrentNodeResult currentNode = currentNodeOrFallback(result);
        if (currentNode == null || isBlank(currentNode.title())) {
            return;
        }

        List<NodeTaskResult> tasks = withoutDuplicateTasks(idea.getId(), normalizedTasks(result.tasks()));
        if (tasks.isEmpty()) {
            retireCurrentActiveNode(idea);
            markIdeaCompleted(idea);
            return;
        }

        retireCurrentActiveNode(idea);

        IdeaNodeEntity node = new IdeaNodeEntity();
        node.setIdea(idea);
        node.setTitle(currentNode.title());
        node.setDescription(safe(currentNode.description()));
        node.setCompletionCriteria(safe(currentNode.completionCriteria()));
        node.setStatus(IdeaNodeStatus.ACTIVE);
        node.setOrderIndex((int) ideaNodeRepository.countByIdeaId(idea.getId()));
        IdeaNodeEntity savedNode = ideaNodeRepository.save(node);

        for (int index = 0; index < tasks.size(); index += 1) {
            NodeTaskResult task = tasks.get(index);
            IdeaNodeTaskEntity entity = new IdeaNodeTaskEntity();
            entity.setIdea(idea);
            entity.setNode(savedNode);
            entity.setTitle(task.title());
            entity.setDescription(safe(task.description()));
            entity.setStatus(task.status() == null ? IdeaNodeTaskStatus.TODO : task.status());
            entity.setOrderIndex(index);
            ideaNodeTaskRepository.save(entity);
        }
    }

    public List<IdeaNodeTaskResponse> recentCompletedTasks(Long ideaId) {
        return ideaNodeTaskRepository.findByIdeaIdOrderByCreatedAtDescIdDesc(ideaId).stream()
                .filter(task -> task.getStatus() == IdeaNodeTaskStatus.DONE)
                .limit(20)
                .map(this::toTaskResponse)
                .toList();
    }

    public IdeaNodeResponse toActiveNodeResponse(Long ideaId) {
        return ideaNodeRepository.findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(ideaId, IdeaNodeStatus.ACTIVE)
                .map(this::toResponse)
                .orElse(null);
    }

    public IdeaNodeResponse toResponse(IdeaNodeEntity node) {
        List<IdeaNodeTaskResponse> tasks = ideaNodeTaskRepository.findByNodeIdOrderByOrderIndexAscIdAsc(node.getId())
                .stream()
                .map(this::toTaskResponse)
                .toList();
        return new IdeaNodeResponse(
                node.getId(),
                node.getTitle(),
                node.getDescription(),
                node.getStatus(),
                node.getCompletionCriteria(),
                node.getOrderIndex(),
                tasks,
                node.getCompletedAt()
        );
    }

    public IdeaNodeTaskResponse toTaskResponse(IdeaNodeTaskEntity task) {
        return new IdeaNodeTaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getOrderIndex(),
                task.getCompletedAt()
        );
    }

    private void retireActiveNode(IdeaNodeEntity node) {
        List<IdeaNodeTaskEntity> tasks = ideaNodeTaskRepository.findByNodeIdOrderByOrderIndexAscIdAsc(node.getId());
        boolean allDone = !tasks.isEmpty() && tasks.stream()
                .allMatch(task -> task.getStatus() == IdeaNodeTaskStatus.DONE);
        node.setStatus(allDone ? IdeaNodeStatus.COMPLETED : IdeaNodeStatus.REBUILT);
        if (allDone) {
            node.setCompletedAt(OffsetDateTime.now());
        }
        ideaNodeRepository.save(node);

        for (IdeaNodeTaskEntity task : tasks) {
            if (task.getStatus() == IdeaNodeTaskStatus.TODO) {
                task.setStatus(IdeaNodeTaskStatus.REBUILT);
                ideaNodeTaskRepository.save(task);
            }
        }
    }

    private void retireCurrentActiveNode(IdeaEntity idea) {
        ideaNodeRepository.findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(idea.getId(), IdeaNodeStatus.ACTIVE)
                .ifPresent(this::retireActiveNode);
    }

    private List<NodeTaskResult> normalizedTasks(List<NodeTaskResult> tasks) {
        return tasks == null ? List.of() : tasks.stream()
                .filter(task -> task != null && !isBlank(task.title()))
                .toList();
    }

    private List<NodeTaskResult> withoutDuplicateTasks(Long ideaId, List<NodeTaskResult> tasks) {
        Set<String> existingTitles = ideaNodeTaskRepository.findByIdeaIdOrderByCreatedAtDescIdDesc(ideaId).stream()
                .map(task -> normalizedTitle(task.getTitle()))
                .filter(title -> !title.isBlank())
                .collect(Collectors.toSet());
        return tasks.stream()
                .filter(task -> existingTitles.add(normalizedTitle(task.title())))
                .toList();
    }

    private boolean shouldFinishIdea(IdeaAgentResult result) {
        CompletionDecisionResult decision = result.completionDecision();
        if (decision == null) {
            return result.status() == IdeaStatus.Completed || result.completionScore() >= 100;
        }
        if (decision.isComplete()) {
            return true;
        }
        return safeList(decision.requiredRemainingWork()).isEmpty();
    }

    private void markIdeaCompleted(IdeaEntity idea) {
        idea.setStatus(IdeaStatus.Completed);
        idea.setCompletionScore(100);
        ideaRepository.save(idea);
    }

    private List<String> safeList(List<String> value) {
        return value == null ? List.of() : value;
    }

    private String normalizedTitle(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    private CurrentNodeResult currentNodeOrFallback(IdeaAgentResult result) {
        if (result.currentNode() != null) {
            return result.currentNode();
        }
        NextStepResult nextStep = result.nextStep();
        if (nextStep == null) {
            return null;
        }
        return new CurrentNodeResult(
                nextStep.title(),
                nextStep.description(),
                nextStep.completionCriteria(),
                IdeaNodeStatus.ACTIVE
        );
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
