package com.minibank.dto.account.response;

import java.math.BigDecimal;

public record AccountResponse(
        Long id,
        Long clientId,
        String accountNumber,
        BigDecimal balance
) {
}
