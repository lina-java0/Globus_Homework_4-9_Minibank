package com.minibank.kafka.transaction_events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.exception.custom_exceptions.TransactionEventSerializationException;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Future;

@Component
public class TransactionEventProducer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventProducer.class);

    private final KafkaProducer<String, String> kafkaProducer;
    private final ObjectMapper objectMapper;
    private final String topic;

    public TransactionEventProducer(
            KafkaProducer<String, String> kafkaProducer,
            ObjectMapper objectMapper,
            @Value("${kafka.topic.transaction-events}") String topic
    ) {
        this.kafkaProducer = kafkaProducer;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public Future<RecordMetadata> send(TransactionEvent event) {
        String key = event.eventId().toString();
        String value = serialize(event);

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, value);

        return kafkaProducer.send(record, (recordMetadata, ex) -> {
            if (ex != null) {
                log.error(
                        "Failed to send transaction event. eventId={}",
                        event.eventId(),
                        ex
                );
                return;
            }
            log.info(
                    "Transaction event sent. eventId={}, topic={}, partition={}, offset={}",
                    event.eventId(),
                    recordMetadata.topic(),
                    recordMetadata.partition(),
                    recordMetadata.offset()
            );
        });
    }

    private String serialize(TransactionEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            throw new TransactionEventSerializationException("Failed to serialize transaction event", ex);
        }
    }
}
