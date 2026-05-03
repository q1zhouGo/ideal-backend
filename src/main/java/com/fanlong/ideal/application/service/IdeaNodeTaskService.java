package com.fanlong.ideal.application.service;

import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.FeedbackSource;
import com.fanlong.ideal.domain.enums.FeedbackType;
import com.fanlong.ideal.domain.enums.IdeaNodeTaskStatus;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaFeedbackEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeTaskEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaNodeTaskRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.response.TaskCompleteResponse;
import java.time.OffsetDateTime;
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
    private final IdeaNodeTaskRepository ideaNodeTaskRepository;
    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final FeedbackService feedbackService;
    private final ObjectMapper objectMapper;

    public IdeaNodeTaskService(
            IdeaRepository ideaRepository,
            IdeaNodeTaskRepository ideaNodeTaskRepository,
            IdeaFeedbackRepository ideaFeedbackRepository,
            FeedbackService feedbackService,
            ObjectMapper objectMapper
    ) {
        this.ideaRepository = ideaRepository;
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

        IdeaFeedbackEntity feedback = new IdeaFeedbackEntity();
        feedback.setIdea(idea);
        feedback.setUserId(idea.getUserId());
        feedback.setType(FeedbackType.completed_step);
        feedback.setSource(FeedbackSource.TASK_COMPLETED);
        feedback.setContent("我完成了节点任务：" + task.getTitle());
        feedback.setPayloadJson(toJson(Map.of(
                "feedback_text", feedback.getContent(),
                "source", FeedbackSource.TASK_COMPLETED.name(),
                "task_id", task.getId(),
                "node_id", task.getNode().getId()
        )));
        feedback.setProcessingStatus(FeedbackProcessingStatus.PENDING);
        feedback.setRetryCount(0);
        IdeaFeedbackEntity savedFeedback = ideaFeedbackRepository.saveAndFlush(feedback);

        feedbackService.enqueue(savedFeedback, ideaId);

        return new TaskCompleteResponse(
                ideaId,
                taskId,
                task.getStatus(),
                savedFeedback.getId(),
                savedFeedback.getProcessingStatus()
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("任务反馈数据序列化失败", ex);
        }
    }
}
