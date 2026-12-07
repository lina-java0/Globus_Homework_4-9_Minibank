package com.minibank.validator.account.deposit_account;

import com.minibank.dto.account.request.DepositAccountRequest;

public interface DepositAccountValidator {

    void validateRequest(DepositAccountRequest request);
}
