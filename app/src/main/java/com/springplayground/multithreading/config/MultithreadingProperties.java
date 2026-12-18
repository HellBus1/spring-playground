package com.springplayground.multithreading.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "multithreading.validation")
public record MultithreadingProperties(
	long balanceLatencyMs,
	long dailyLimitLatencyMs,
	long fraudLatencyMs,
	long jitterMs,
	BigDecimal availableBalance,
	BigDecimal dailyLimit,
	BigDecimal fraudAmountThreshold
) {
	public MultithreadingProperties {
		if (balanceLatencyMs < 0 || dailyLimitLatencyMs < 0 || fraudLatencyMs < 0 || jitterMs < 0) {
			throw new IllegalArgumentException("Latency and jitter values must be non-negative");
		}
		availableBalance = availableBalance != null ? availableBalance : new BigDecimal("10000.00");
		dailyLimit = dailyLimit != null ? dailyLimit : new BigDecimal("5000.00");
		fraudAmountThreshold = fraudAmountThreshold != null ? fraudAmountThreshold : new BigDecimal("20000.00");
	}
}
