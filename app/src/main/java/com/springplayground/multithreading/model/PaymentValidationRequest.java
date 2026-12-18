package com.springplayground.multithreading.model;

import java.math.BigDecimal;

public record PaymentValidationRequest(
	String paymentId,
	String sourceAccount,
	String destinationAccount,
	BigDecimal amount
) {}
