package com.fanlong.ideal.application.service;

import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.domain.enums.FeedbackSource;
import com.fanlong.ideal.domain.enums.FeedbackType;
import com.fanlong.ideal.infrastructure.mq.message.FeedbackMessage;
import com.fanlong.ideal.infrastructure.mq.producer.FeedbackProducer;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaFeedbackEntity;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaFeedbackRepository;
import com.fanlong.ideal.infrastructure.persistence.repository.IdeaRepository;
import com.fanlong.ideal.interfaces.web.request.CreateFeedbackRequest;
import com.fanlong.ideal.interfaces.web.response.FeedbackResponse;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class FeedbackService {

    private final IdeaRepository ideaRepository;
    private final IdeaFeedbackRepository ideaFeedbackRepository;
    private final FeedbackProducer feedbackProducer;
    private final ObjectMapper objectMapper;

    public FeedbackService(
            IdeaRepository ideaRepository,
            IdeaFeedbackRepository ideaFeedbackRepository,
            FeedbackProducer feedbackProducer,
            ObjectMapper objectMapper
    ) {
        this.ideaRepository = ideaRepository;
        this.ideaFeedbackRepository = ideaFeedbackRepository;
        this.feedbackProducer = feedbackProducer;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public FeedbackResponse createFeedback(Long ideaId, CreateFeedbackRequest request) {
        IdeaEntity idea = ideaRepository.findById(ideaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "idea 不存在"));

        IdeaFeedbackEntity feedback = new IdeaFeedbackEntity();
        feedback.setIdea(idea);
        feedback.setUserId(request.userId());
        feedback.setType(resolveFeedbackType(request.feedbackText()));
        feedback.setContent(request.feedbackText());
        feedback.setPayloadJson(toJson(Map.of("feedback_text", request.feedbackText())));
        feedback.setProcessingStatus(FeedbackProcessingStatus.PENDING);
        feedback.setRetryCount(0);
        feedback.setSource(FeedbackSource.NATURAL_FEEDBACK);
        IdeaFeedbackEntity savedFeedback = ideaFeedbackRepository.saveAndFlush(feedback);

        enqueue(savedFeedback, idea.getId());

        return new FeedbackResponse(savedFeedback.getId(), idea.getId(), savedFeedback.getProcessingStatus());
    }

    public void enqueue(IdeaFeedbackEntity feedback, Long ideaId) {
        try {
            feedbackProducer.send(new FeedbackMessage(feedback.getId(), ideaId, feedback.getSource().name()));
        } catch (RuntimeException ex) {
            feedback.setProcessingStatus(FeedbackProcessingStatus.FAILED);
            feedback.setLastError(ex.getMessage() == null ? "反馈入队失败" : ex.getMessage());
            feedback.setProcessedAt(OffsetDateTime.now());
            ideaFeedbackRepository.save(feedback);
        }
    }

    private FeedbackType resolveFeedbackType(String feedbackText) {
        if (feedbackText.contains("完成整个") || feedbackText.contains("结束")) {
            return FeedbackType.complete;
        }
        if (feedbackText.contains("卡住") || feedbackText.contains("不知道")) {
            return FeedbackType.blocked;
        }
        if (feedbackText.contains("暂停")) {
            return FeedbackType.pause;
        }
        if (feedbackText.contains("完成")) {
            return FeedbackType.completed_step;
        }
        return FeedbackType.progress_update;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("反馈数据序列化失败", ex);
        }
    }
}
