package com.springplayground.multithreading.service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.springplayground.multithreading.check.ValidationCheck;
import com.springplayground.multithreading.check.ValidationCheckRunner;
import com.springplayground.multithreading.model.CheckStatus;
import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.PaymentValidationResponse;
import com.springplayground.multithreading.model.ValidationCheckResult;
import com.springplayground.multithreading.model.ValidationDecision;
import com.springplayground.multithreading.model.ValidationStrategy;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Service
public class PaymentPreValidationService {

	private static final String VALIDATION_TIMER_NAME = "payment.validation.duration";

	private final List<ValidationCheck> checks;
	private final ValidationCheckRunner runner;
	private final MeterRegistry meterRegistry;

	public PaymentPreValidationService(
		List<ValidationCheck> checks,
		ValidationCheckRunner runner,
		MeterRegistry meterRegistry
	) {
		this.checks = checks;
		this.runner = runner;
		this.meterRegistry = meterRegistry;
	}

	public PaymentValidationResponse validateSequential(PaymentValidationRequest request) {
		long startNanos = System.nanoTime();
		List<ValidationCheckResult> results = checks.stream()
			.map(check -> runner.run(check, request, startNanos))
			.toList();
		return buildAndRecordResponse(request.paymentId(), ValidationStrategy.SEQUENTIAL, startNanos, results);
	}

	public PaymentValidationResponse validateParallel(PaymentValidationRequest request) {
		long startNanos = System.nanoTime();
		List<CompletableFuture<ValidationCheckResult>> futures = checks.stream()
			.map(check -> CompletableFuture.supplyAsync(() -> runner.run(check, request, startNanos)))
			.toList();
		List<ValidationCheckResult> results = futures.stream()
			.map(CompletableFuture::join)
			.toList();
		return buildAndRecordResponse(request.paymentId(), ValidationStrategy.PARALLEL, startNanos, results);
	}

	private PaymentValidationResponse buildAndRecordResponse(
		String paymentId,
		ValidationStrategy strategy,
		long startNanos,
		List<ValidationCheckResult> results
	) {
		boolean allPassed = results.stream().allMatch(result -> result.status() == CheckStatus.PASSED);
		ValidationDecision decision = allPassed ? ValidationDecision.APPROVED : ValidationDecision.REJECTED;
		long elapsedNanos = System.nanoTime() - startNanos;

		Timer.builder(VALIDATION_TIMER_NAME)
			.description("End-to-end duration of Payment Pre-Validation by concurrency strategy")
			.tag("strategy", strategy.value())
			.tag("decision", decision.name())
			.register(meterRegistry)
			.record(elapsedNanos, TimeUnit.NANOSECONDS);

		return new PaymentValidationResponse(
			paymentId,
			strategy.value(),
			decision,
			TimeUnit.NANOSECONDS.toMillis(elapsedNanos),
			results
		);
	}

}
