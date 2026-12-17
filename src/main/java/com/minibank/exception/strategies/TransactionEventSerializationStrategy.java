package com.minibank.exception.strategies;

import com.minibank.dto.error.ErrorResponse;
import com.minibank.exception.custom_exceptions.TransactionEventSerializationException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(9)
public class TransactionEventSerializationStrategy implements ExceptionHandlerStrategy {

    @Override
    public boolean supports(Exception ex) {
        return ex instanceof TransactionEventSerializationException;
    }

    @Override
    public ErrorResponse handle(Exception ex) {
        return new ErrorResponse(
                500,
                "Failed to process transaction event"
        );
    }
}