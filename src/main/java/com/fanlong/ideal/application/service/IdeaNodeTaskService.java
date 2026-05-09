package com.fanlong.ideal.application.service;

import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.FeedbackSource;
import com.fanlong.ideal.domain.enums.FeedbackType;
import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaFeedbackEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeTaskEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeTaskRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.response.FeedbackResponse;
import com.fanlong.ideal.interfaces.web.response.TaskCompleteResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdeaNodeTaskService {

    private final IdeaRepository ideaRepository;
    private final IdeaNodeRepository ideaNodeRepository;
    private final IdeaNodeTaskRepository ideaNodeTaskRepository;
    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final FeedbackService feedbackService;
    private final ObjectMapper objectMapper;

    public IdeaNodeTaskService(
            IdeaRepository ideaRepository,
            IdeaNodeRepository ideaNodeRepository,
            IdeaNodeTaskRepository ideaNodeTaskRepository,
            IdeaFeedbackRepository ideaFeedbackRepository,
            FeedbackService feedbackService,
            ObjectMapper objectMapper
    ) {
        this.ideaRepository = ideaRepository;
        this.ideaNodeRepository = ideaNodeRepository;
        this.ideaNodeTaskRepository = ideaNodeTaskRepository;
        this.ideaFeedbackRepository = ideaFeedbackRepository;
        this.feedbackService = feedbackService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public TaskCompleteResponse completeTask(Long ideaId, Long taskId) {
        var idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "idea 不存在"));
        IdeaNodeTaskEntity task = ideaNodeTaskRepository.findByIdAndIdeaId(taskId, ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "任务不存在"));

        if (task.getStatus() == IdeaNodeTaskStatus.DONE) {
            return new TaskCompleteResponse(ideaId, taskId, task.getStatus(), null, FeedbackProcessingStatus.SUCCESS);
        }

        task.setStatus(IdeaNodeTaskStatus.DONE);
        task.setCompletedAt(OffsetDateTime.now());
        ideaNodeTaskRepository.save(task);

        List<IdeaNodeTaskEntity> tasks = ideaNodeTaskRepository.findByNodeIdOrderByOrderIndexAscIdAsc(task.getNode().getId());
        boolean allDone = !tasks.isEmpty() && tasks.stream()
                .allMatch(item -> item.getStatus() == IdeaNodeTaskStatus.DONE);
        if (!allDone) {
            return new TaskCompleteResponse(ideaId, taskId, task.getStatus(), null, FeedbackProcessingStatus.SUCCESS);
        }

        IdeaFeedbackEntity feedback = createNodeCompletedFeedback(idea, task.getNode());
        feedbackService.enqueue(feedback, ideaId);

        return new TaskCompleteResponse(
                ideaId,
                taskId,
                task.getStatus(),
                feedback.getId(),
                feedback.getProcessingStatus()
        );
    }

    @Transactional
    public FeedbackResponse requestNextNode(Long ideaId, Long nodeId) {
        var idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "idea 不存在"));
        IdeaNodeEntity node = ideaNodeRepository.findByIdAndIdeaId(nodeId, ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "节点不存在"));
        if (node.getStatus() != IdeaNodeStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "只能为当前推进节点生成下一节点");
        }
        List<IdeaNodeTaskEntity> tasks = ideaNodeTaskRepository.findByNodeIdOrderByOrderIndexAscIdAsc(node.getId());
        if (tasks.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前节点没有待办事项，无法确认完成");
        }
        boolean allDone = tasks.stream()
                .allMatch(task -> task.getStatus() == IdeaNodeTaskStatus.DONE);
        if (!allDone) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "当前节点仍有未完成任务");
        }

        IdeaFeedbackEntity savedFeedback = createNodeCompletedFeedback(idea, node);

        feedbackService.enqueue(savedFeedback, ideaId);

        return new FeedbackResponse(savedFeedback.getId(), ideaId, savedFeedback.getProcessingStatus());
    }

    private IdeaFeedbackEntity createNodeCompletedFeedback(
            com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity idea,
            IdeaNodeEntity node
    ) {
        IdeaFeedbackEntity feedback = new IdeaFeedbackEntity();
        feedback.setIdea(idea);
        feedback.setUserId(idea.getUserId());
        feedback.setType(FeedbackType.completed_step);
        feedback.setSource(FeedbackSource.NODE_COMPLETED);
        feedback.setContent("当前推进节点的所有待办事项已完成，请先判断 idea 是否已经达到完成标准；如果仍有必要工作，再生成下一推进节点。");
        feedback.setPayloadJson(toJson(Map.of(
                "feedback_text", feedback.getContent(),
                "source", FeedbackSource.NODE_COMPLETED.name(),
                "node_id", node.getId()
        )));
        feedback.setProcessingStatus(FeedbackProcessingStatus.PENDING);
        feedback.setRetryCount(0);
        return ideaFeedbackRepository.saveAndFlush(feedback);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("任务反馈数据序列化失败", ex);
        }
    }
}
