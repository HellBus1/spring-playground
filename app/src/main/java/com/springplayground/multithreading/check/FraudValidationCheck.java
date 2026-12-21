package com.springplayground.multithreading.check;

import java.math.BigDecimal;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.springplayground.multithreading.config.MultithreadingProperties;
import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.ValidationCheckOutcome;

@Component
@Order(3)
public class FraudValidationCheck implements ValidationCheck {

	private static final String FLAGGED_ACCOUNT_PREFIX = "FRAUD-";

	private final MultithreadingProperties properties;

	public FraudValidationCheck(MultithreadingProperties properties) {
		this.properties = properties;
	}

	@Override
	public String name() {
		return "fraud";
	}

	@Override
	public long baseLatencyMs() {
		return properties.fraudLatencyMs();
	}

	@Override
	public ValidationCheckOutcome evaluate(PaymentValidationRequest request) {
		if (isFlagged(request.sourceAccount()) || isFlagged(request.destinationAccount())) {
			return ValidationCheckOutcome.failed("Account flagged by fraud screening");
		}
		BigDecimal threshold = properties.fraudAmountThreshold();
		if (request.amount().compareTo(threshold) > 0) {
			return ValidationCheckOutcome.failed(
				"Amount " + request.amount() + " exceeds fraud review threshold of " + threshold
			);
		}
		return ValidationCheckOutcome.passed("Low fraud risk score");
	}

	private boolean isFlagged(String accountNumber) {
		return accountNumber != null && accountNumber.startsWith(FLAGGED_ACCOUNT_PREFIX);
	}

}
