package com.minibank.dto.kafka;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionEvent(
        UUID eventId,
        TransactionEventType type,
        Long fromAccountId,
        Long toAccountId,
        BigDecimal amount,
        LocalDateTime timestamp
) {
}