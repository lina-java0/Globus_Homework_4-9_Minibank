package com.minibank.kafka.dlq;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Headers;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;

@Component
public class DLQProducer {

    private static final Logger log = LoggerFactory.getLogger(DLQProducer.class);

    private final KafkaProducer<String, String> kafkaProducer;
    private final String dlqTopic;

    public DLQProducer(
            KafkaProducer<String, String> kafkaProducer,
            @Value("${kafka.topic.transaction-events-dlq}") String dlqTopic) {
        this.kafkaProducer = kafkaProducer;
        this.dlqTopic = dlqTopic;
    }

    public void sendToDlq(ConsumerRecord<String, String> record) {
        Headers headers = addHeaders(record);
        ProducerRecord<String, String> dlqRecord  = new ProducerRecord<>(
                dlqTopic,
                null,
                null,
                record.key(),
                record.value(),
                headers);

        try {
            var metadata = kafkaProducer.send(dlqRecord).get();
            log.warn(
                    "Invalid message sent to DLQ. sourceTopic={}, sourcePartition={}, sourceOffset={}, dlqOffset={}",
                    record.topic(),
                    record.partition(),
                    record.offset(),
                    metadata.offset()
            );
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("DLQ sending was interrupted", ex);

        } catch (ExecutionException ex) {
            throw new IllegalStateException("Failed to send message to DLQ", ex);
        }
    }

    private Headers addHeaders(ConsumerRecord<String, String> record) {
        Headers headers = new RecordHeaders();

        headers.add("original-topic", record.topic().getBytes(StandardCharsets.UTF_8));
        headers.add("original-partition", String.valueOf(record.partition()).getBytes(StandardCharsets.UTF_8));
        headers.add("original-offset", String.valueOf(record.offset()).getBytes(StandardCharsets.UTF_8));

        return headers;
    }
}
