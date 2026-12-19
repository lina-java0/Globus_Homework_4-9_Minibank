package com.minibank.kafka;

import com.minibank.config.PostgresTestContainerConfig;
import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.dto.kafka.TransactionEventType;
import com.minibank.kafka.transaction_events.TransactionEventProducer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("test")
public class TransactionEventProducerDuplicateTest extends PostgresTestContainerConfig {

    @Autowired
    private TransactionEventProducer eventProducer;

    @Test
    void shouldPublishSameEventTwice() throws Exception {
        UUID eventId = UUID.randomUUID();

        TransactionEvent event = new TransactionEvent(
                eventId,
                TransactionEventType.TRANSFER,
                1L,
                2L,
                new BigDecimal("300"),
                LocalDateTime.now()
        );

        var firstResult = eventProducer.send(event);
        var secondResult = eventProducer.send(event);

        var firstMetadata = firstResult.get(10, TimeUnit.SECONDS);
        var secondMetadata = secondResult.get(10, TimeUnit.SECONDS);

        assertNotNull(firstMetadata);
        assertNotNull(secondMetadata);

        System.out.println("First message offset: " + firstMetadata.offset());
        System.out.println("Second message offset: " + secondMetadata.offset());
    }
}
