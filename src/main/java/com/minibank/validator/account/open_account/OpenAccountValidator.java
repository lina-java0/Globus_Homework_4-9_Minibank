package com.minibank.validator.account.open_account;

import com.minibank.dto.account.request.OpenAccountRequest;

public interface OpenAccountValidator {

    void validateRequest(OpenAccountRequest request);
}
