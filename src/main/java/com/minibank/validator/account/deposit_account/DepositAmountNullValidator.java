package com.minibank.validator.account.deposit_account;

import com.minibank.dto.account.request.DepositAccountRequest;
import com.minibank.exception.custom_exceptions.InvalidRequestException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class DepositAmountNullValidator implements DepositAccountValidator {

    @Override
    public void validateRequest(DepositAccountRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        if (request.amount() == null) {
            throw new InvalidRequestException("Deposit amount is required");
        }
    }
}
