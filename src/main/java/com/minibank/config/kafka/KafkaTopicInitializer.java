package com.minibank.config.kafka;

import jakarta.annotation.PostConstruct;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.NewTopic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class KafkaTopicInitializer {

    // Add to logger file
    private static final Logger log = LoggerFactory.getLogger(KafkaTopicInitializer.class);

    private final AdminClient adminClient;
    private final String transactionEventsTopic;
    private final String transactionEventsDlqTopic;
    private final int partitions;
    private final short replicationFactor;

    public KafkaTopicInitializer(
            AdminClient adminClient,
            @Value("${kafka.topic.transaction-events}") String transactionEventsTopic,
            @Value("${kafka.topic.transaction-events-dlq}") String transactionEventsDlqTopic,
            @Value("${kafka.topic.partitions}") int partitions,
            @Value("${kafka.topic.replication-factor}") short replicationFactor
    ) {
        this.adminClient = adminClient;
        this.transactionEventsTopic = transactionEventsTopic;
        this.transactionEventsDlqTopic = transactionEventsDlqTopic;
        this.partitions = partitions;
        this.replicationFactor = replicationFactor;
    }

    @PostConstruct
    public void initializeTopics() {
        try {
            Set<String> existingTopics = adminClient.listTopics().names().get();
            List<NewTopic> topicsToCreate = new ArrayList<>();

            addTopicIfMissing(topicsToCreate, existingTopics, transactionEventsTopic);
            addTopicIfMissing(topicsToCreate, existingTopics, transactionEventsDlqTopic);

            if (topicsToCreate.isEmpty()) {
                log.info("All required Kafka topics already exist");
                return;
            }

            adminClient.createTopics(topicsToCreate).all().get();
            log.info("Kafka topics created: {}", topicsToCreate.stream().map(NewTopic::name).toList());
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize Kafka topics", ex
            );
        }
    }

    private void addTopicIfMissing(
            List<NewTopic> topicsToCreate,
            Set<String> existingTopics,
            String topicName
    ) {
        if (existingTopics.contains(topicName)) {
            log.info("Kafka topic already exists: {}", topicName);
            return;
        }

        topicsToCreate.add(new NewTopic(topicName, partitions, replicationFactor));
    }
}
