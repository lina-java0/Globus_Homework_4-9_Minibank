package com.minibank.service;

import com.minibank.dto.kafka.TransactionEvent;
import com.minibank.dto.kafka.TransactionEventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TransactionNotificationService {

    private static final Logger log = LoggerFactory.getLogger(TransactionNotificationService.class);

    public void sendNotification(TransactionEvent event) {

        if (event.type() == TransactionEventType.TRANSFER) {
            log.info("Уведомление отправлено: Со счёта №{} списано {}",
                    event.fromAccountId(),
                    event.amount());
            log.info(
                    "Уведомление отправлено: На счёт №{} зачислено {}",
                    event.toAccountId(),
                    event.amount()
            );
        }
    }
}
