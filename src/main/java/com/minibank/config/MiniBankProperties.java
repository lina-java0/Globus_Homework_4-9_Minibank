package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "minibank")
public class MiniBankProperties {

    private BigDecimal largeTransferAmountThreshold;

    public BigDecimal getLargeTransferAmountThreshold() {
        return largeTransferAmountThreshold;
    }

    public void setLargeTransferAmountThreshold(BigDecimal largeTransferAmountThreshold) {
        this.largeTransferAmountThreshold = largeTransferAmountThreshold;
    }
}
