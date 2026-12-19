package com.minibank.config.minibank_properties;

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
