package com.fanlong.ideal.infrastructure.mq.producer;

import com.fanlong.ideal.infrastructure.mq.message.FeedbackMessage;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class FeedbackProducer {

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String nameServer;
    private final String topic;
    private final String producerGroup;
    private DefaultMQProducer producer;

    public FeedbackProducer(
            ObjectMapper objectMapper,
            @Value("${ideal.feedback.rocketmq.enabled:true}") boolean enabled,
            @Value("${ideal.feedback.rocketmq.name-server:localhost:9876}") String nameServer,
            @Value("${ideal.feedback.rocketmq.topic:ideal-feedbacks}") String topic,
            @Value("${ideal.feedback.rocketmq.producer-group:ideal-feedback-producer}") String producerGroup
    ) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.nameServer = nameServer;
        this.topic = topic;
        this.producerGroup = producerGroup;
    }

    public void send(FeedbackMessage feedbackMessage) {
        if (!enabled) {
            return;
        }
        try {
            byte[] body = objectMapper.writeValueAsString(feedbackMessage).getBytes(StandardCharsets.UTF_8);
            Message message = new Message(topic, "feedback", feedbackMessage.feedbackId().toString(), body);
            producer().send(message);
        } catch (Exception ex) {
            throw new IllegalStateException("反馈消息发送失败", ex);
        }
    }

    private synchronized DefaultMQProducer producer() throws Exception {
        if (producer == null) {
            producer = new DefaultMQProducer(producerGroup);
            producer.setNamesrvAddr(nameServer);
            producer.start();
        }
        return producer;
    }

    @PreDestroy
    public void shutdown() {
        if (producer != null) {
            producer.shutdown();
        }
    }
}
