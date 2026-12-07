package com.minibank.dto.account.request;

import java.math.BigDecimal;

public record DepositAccountRequest(BigDecimal amount) {
}
