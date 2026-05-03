package com.fanlong.ideal.application.service;

import com.fanlong.ideal.application.result.CurrentNodeResult;
import com.fanlong.ideal.application.result.IdeaAgentResult;
import com.fanlong.ideal.application.result.NextStepResult;
import com.fanlong.ideal.application.result.NodeTaskResult;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
import com.fanlong.ideal.domain.rules.ClarifyingQuestionRules;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeTaskEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeTaskRepository;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeResponse;
import com.fanlong.ideal.interfaces.web.response.IdeaNodeTaskResponse;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class IdeaNodeLifecycleService {

    private final IdeaNodeRepository ideaNodeRepository;
    private final IdeaNodeTaskRepository ideaNodeTaskRepository;

    public IdeaNodeLifecycleService(
            IdeaNodeRepository ideaNodeRepository,
            IdeaNodeTaskRepository ideaNodeTaskRepository
    ) {
        this.ideaNodeRepository = ideaNodeRepository;
        this.ideaNodeTaskRepository = ideaNodeTaskRepository;
    }

    public void replaceActiveNode(IdeaEntity idea, IdeaAgentResult result) {
        if (ClarifyingQuestionRules.hasOpenQuestions(result.clarifyingQuestions())) {
            ideaNodeRepository.findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(idea.getId(), IdeaNodeStatus.ACTIVE)
                    .ifPresent(this::retireActiveNode);
            return;
        }

        CurrentNodeResult currentNode = currentNodeOrFallback(result);
        if (currentNode == null || isBlank(currentNode.title())) {
            return;
        }

        ideaNodeRepository.findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(idea.getId(), IdeaNodeStatus.ACTIVE)
                .ifPresent(this::retireActiveNode);

        IdeaNodeEntity node = new IdeaNodeEntity();
        node.setIdea(idea);
        node.setTitle(currentNode.title());
        node.setDescription(safe(currentNode.description()));
        node.setCompletionCriteria(safe(currentNode.completionCriteria()));
        node.setStatus(IdeaNodeStatus.ACTIVE);
        node.setOrderIndex((int) ideaNodeRepository.countByIdeaId(idea.getId()));
        IdeaNodeEntity savedNode = ideaNodeRepository.save(node);

        List<NodeTaskResult> tasks = normalizedTasks(currentNode, result.tasks());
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

    private List<NodeTaskResult> normalizedTasks(CurrentNodeResult currentNode, List<NodeTaskResult> tasks) {
        List<NodeTaskResult> usefulTasks = tasks == null ? List.of() : tasks.stream()
                .filter(task -> task != null && !isBlank(task.title()))
                .toList();
        if (!usefulTasks.isEmpty()) {
            return usefulTasks;
        }
        return List.of(new NodeTaskResult(
                currentNode.title(),
                currentNode.description(),
                IdeaNodeTaskStatus.TODO
        ));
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
