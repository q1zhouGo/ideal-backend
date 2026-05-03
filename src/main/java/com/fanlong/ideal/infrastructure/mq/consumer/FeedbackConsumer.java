package com.fanlong.ideal.infrastructure.mq.consumer;

import com.fanlong.ideal.application.service.FeedbackProcessor;
import com.fanlong.ideal.application.service.FeedbackProcessor.ProcessingResult;
import com.fanlong.ideal.infrastructure.mq.message.FeedbackMessage;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class FeedbackConsumer {

    private final ObjectMapper objectMapper;
    private final FeedbackProcessor feedbackProcessor;
    private final boolean enabled;
    private final String nameServer;
    private final String topic;
    private final String consumerGroup;
    private final int maxRetryCount;
    private DefaultMQPushConsumer consumer;

    public FeedbackConsumer(
            ObjectMapper objectMapper,
            FeedbackProcessor feedbackProcessor,
            @Value("${ideal.feedback.rocketmq.enabled:true}") boolean enabled,
            @Value("${ideal.feedback.rocketmq.name-server:localhost:9876}") String nameServer,
            @Value("${ideal.feedback.rocketmq.topic:ideal-feedbacks}") String topic,
            @Value("${ideal.feedback.rocketmq.consumer-group:ideal-feedback-consumer}") String consumerGroup,
            @Value("${ideal.feedback.rocketmq.max-retry-count:3}") int maxRetryCount
    ) {
        this.objectMapper = objectMapper;
        this.feedbackProcessor = feedbackProcessor;
        this.enabled = enabled;
        this.nameServer = nameServer;
        this.topic = topic;
        this.consumerGroup = consumerGroup;
        this.maxRetryCount = maxRetryCount;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) {
            return;
        }
        try {
            consumer = new DefaultMQPushConsumer(consumerGroup);
            consumer.setNamesrvAddr(nameServer);
            consumer.setMaxReconsumeTimes(maxRetryCount);
            consumer.subscribe(topic, "*");
            consumer.registerMessageListener(new Listener());
            consumer.start();
        } catch (Exception ex) {
            // Keep the application usable if local RocketMQ is not running yet.
            consumer = null;
        }
    }

    @PreDestroy
    public void shutdown() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }

    private class Listener implements MessageListenerConcurrently {

        @Override
        public ConsumeConcurrentlyStatus consumeMessage(
                List<MessageExt> messages,
                ConsumeConcurrentlyContext context
        ) {
            for (MessageExt message : messages) {
                try {
                    String body = new String(message.getBody(), StandardCharsets.UTF_8);
                    FeedbackMessage feedbackMessage = objectMapper.readValue(body, FeedbackMessage.class);
                    ProcessingResult result = feedbackProcessor.processFeedback(feedbackMessage.feedbackId());
                    if (result.shouldRetry()) {
                        return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                    }
                } catch (Exception ex) {
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        }
    }
}
