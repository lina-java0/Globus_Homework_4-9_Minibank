package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.exception.custom_exceptions.TransactionEventSerializationException;
import com.minibank.service.TransactionNotificationService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
public class TransactionEventConsumer {

    private final KafkaConsumer<String, String> kafkaConsumer;
    private final ObjectMapper objectMapper;
    private final TransactionNotificationService notificationService;
    private final String topic;

    private volatile boolean running = true;
    private Thread consumerThread;

    public TransactionEventConsumer(
            KafkaConsumer<String, String> kafkaConsumer,
            ObjectMapper objectMapper,
            TransactionNotificationService notificationService,
            @Value("${kafka.topic.transaction-events}") String topic
    ) {
        this.kafkaConsumer = kafkaConsumer;
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
        this.topic = topic;
    }

    @PostConstruct
    public void start() {
        consumerThread = new Thread(this::consume, "transaction-event-consumer");
        consumerThread.start();
    }

    private void consume() {
        try (kafkaConsumer) {

            kafkaConsumer.subscribe(List.of(topic));

            while (running) {
                ConsumerRecords<String, String> records = kafkaConsumer.poll(Duration.ofSeconds(1));

                for (ConsumerRecord<String, String> record : records) {
                    TransactionEvent event = deserialize(record.value());
                    notificationService.sendNotification(event);
                }
            }
        } catch (WakeupException ex) {
            if (running) throw ex;
        }
    }

    private TransactionEvent deserialize(String value) {
        try {
            return objectMapper.readValue(value, TransactionEvent.class);
        } catch (JsonProcessingException ex) {
            throw new TransactionEventSerializationException("Failed to deserialize transaction event", ex);
        }
    }

    @PreDestroy
    public void stop(){
        running = false;
        kafkaConsumer.wakeup();
    }
}
