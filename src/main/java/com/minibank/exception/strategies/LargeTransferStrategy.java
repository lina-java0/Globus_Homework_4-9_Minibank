package com.minibank.exception.strategies;

import com.minibank.dto.error.ErrorResponse;
import com.minibank.exception.custom_exceptions.LargeTransferException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(8)
public class LargeTransferStrategy implements ExceptionHandlerStrategy {
    @Override
    public boolean supports(Exception ex) {
        return ex instanceof LargeTransferException;
    }

    @Override
    public ErrorResponse handle(Exception ex) {
        return new ErrorResponse(
                422,
                ex.getMessage()
        );
    }
}
