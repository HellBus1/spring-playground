package com.springplayground.multithreading.check;

import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.ValidationCheckOutcome;

public interface ValidationCheck {

	String name();

	long baseLatencyMs();

	ValidationCheckOutcome evaluate(PaymentValidationRequest request);

}
