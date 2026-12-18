package com.springplayground.multithreading.model;

import java.util.List;

public record PaymentValidationResponse(
	String paymentId,
	String strategy,
	ValidationDecision decision,
	long totalDurationMs,
	List<ValidationCheckResult> checks
) {}
