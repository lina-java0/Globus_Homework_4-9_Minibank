package com.minibank.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.exception.custom_exceptions.TransactionEventSerializationException;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TransactionEventProducer {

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

    public void send(TransactionEvent event) {
        String key = event.eventId().toString();
        String value = serialize(event);

        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, value);

        kafkaProducer.send(record, (recordMetadata, e) -> {
            // Обработку ошибки добавим на следующем этапе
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
