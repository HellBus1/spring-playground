package com.springplayground.multithreading.check;

import java.math.BigDecimal;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.springplayground.multithreading.config.MultithreadingProperties;
import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.ValidationCheckOutcome;

@Component
@Order(2)
public class DailyLimitValidationCheck implements ValidationCheck {

	private final MultithreadingProperties properties;

	public DailyLimitValidationCheck(MultithreadingProperties properties) {
		this.properties = properties;
	}

	@Override
	public String name() {
		return "daily-limit";
	}

	@Override
	public long baseLatencyMs() {
		return properties.dailyLimitLatencyMs();
	}

	@Override
	public ValidationCheckOutcome evaluate(PaymentValidationRequest request) {
		BigDecimal limit = properties.dailyLimit();
		if (request.amount().compareTo(limit) > 0) {
			return ValidationCheckOutcome.failed(
				"Amount " + request.amount() + " exceeds daily transfer limit of " + limit
			);
		}
		return ValidationCheckOutcome.passed("Within daily transfer limit");
	}

}
