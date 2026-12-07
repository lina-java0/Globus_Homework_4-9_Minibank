package com.minibank.validator.account.deposit_account;

import com.minibank.dto.account.request.DepositAccountRequest;
import com.minibank.exception.custom_exceptions.InvalidRequestException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@Order(2)
public class PositiveDepositAmountValidator  implements DepositAccountValidator {

    @Override
    public void validateRequest(DepositAccountRequest request) {

        if (request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Deposit amount must be positive");
        }
    }
}
