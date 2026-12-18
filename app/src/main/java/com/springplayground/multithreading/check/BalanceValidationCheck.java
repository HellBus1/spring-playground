package com.springplayground.multithreading.check;

import java.math.BigDecimal;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.springplayground.multithreading.config.MultithreadingProperties;
import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.ValidationCheckOutcome;

@Component
@Order(1)
public class BalanceValidationCheck implements ValidationCheck {

	private final MultithreadingProperties properties;

	public BalanceValidationCheck(MultithreadingProperties properties) {
		this.properties = properties;
	}

	@Override
	public String name() {
		return "balance";
	}

	@Override
	public long baseLatencyMs() {
		return properties.balanceLatencyMs();
	}

	@Override
	public ValidationCheckOutcome evaluate(PaymentValidationRequest request) {
		BigDecimal available = properties.availableBalance();
		if (request.amount().compareTo(available) > 0) {
			return ValidationCheckOutcome.failed(
				"Insufficient balance: requested " + request.amount() + " exceeds available " + available
			);
		}
		return ValidationCheckOutcome.passed("Sufficient balance available");
	}

}
