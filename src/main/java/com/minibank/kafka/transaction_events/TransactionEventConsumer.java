package com.minibank.kafka.transaction_events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.exception.custom_exceptions.TransactionEventSerializationException;
import com.minibank.kafka.dlq.DLQProducer;
import com.minibank.service.TransactionNotificationService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.WakeupException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@DependsOn("kafkaTopicInitializer")
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final KafkaConsumer<String, String> kafkaConsumer;
    private final DLQProducer dlqProducer;
    private final ObjectMapper objectMapper;
    private final TransactionNotificationService notificationService;
    private final String topic;

    private final Set<String> processedEventIds = new HashSet<>();

    private volatile boolean running = true;
    private Thread consumerThread;

    public TransactionEventConsumer(
            KafkaConsumer<String, String> kafkaConsumer,
            DLQProducer dlqProducer,
            ObjectMapper objectMapper,
            TransactionNotificationService notificationService,
            @Value("${kafka.topic.transaction-events}") String topic
    ) {
        this.kafkaConsumer = kafkaConsumer;
        this.dlqProducer = dlqProducer;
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
                    try {
                        processRecord(record);
                    } catch (Exception ex) {
                        log.error(
                                "Failed to process transaction event: offset={}",
                                record.offset(),
                                ex
                        );
                        dlqProducer.sendToDlq(record);
                    }
                    commitRecord(record);
                }
            }
        } catch (WakeupException ex) {
            if (running) throw ex;
        }
    }

    private void commitRecord(ConsumerRecord<String, String> record) {
        kafkaConsumer.commitSync(Map.of(
                new TopicPartition(record.topic(), record.partition()),
                new OffsetAndMetadata(record.offset() + 1)
        ));
    }

    private void processRecord(ConsumerRecord<String, String> record) {
        TransactionEvent event = deserialize(record.value());

        String eventId = event.eventId().toString();
        if (processedEventIds.contains(eventId)) {
            log.info("Duplicate transaction event skipped. eventId={}", eventId);
            return;
        }
        notificationService.sendNotification(event);
        processedEventIds.add(eventId);

        log.info("Transaction event processed. eventId={}", eventId);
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
