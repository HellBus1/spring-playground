package com.springplayground.multithreading.check;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

import com.springplayground.multithreading.config.MultithreadingProperties;
import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.ValidationCheckOutcome;
import com.springplayground.multithreading.model.ValidationCheckResult;

@Component
public class ValidationCheckRunner {

	private final MultithreadingProperties properties;

	public ValidationCheckRunner(MultithreadingProperties properties) {
		this.properties = properties;
	}

	public ValidationCheckResult run(
		ValidationCheck check,
		PaymentValidationRequest request,
		long requestStartNanos
	) {
		long startOffsetMs = elapsedMs(requestStartNanos);
		simulateBlockingIo(check.baseLatencyMs());
		ValidationCheckOutcome outcome = check.evaluate(request);
		long endOffsetMs = elapsedMs(requestStartNanos);

		return new ValidationCheckResult(
			check.name(),
			outcome.status(),
			outcome.reason(),
			Thread.currentThread().getName(),
			startOffsetMs,
			endOffsetMs
		);
	}

	private void simulateBlockingIo(long baseLatencyMs) {
		long jitter = properties.jitterMs() > 0
			? ThreadLocalRandom.current().nextLong(0, properties.jitterMs() + 1)
			: 0;
		long delayMs = baseLatencyMs + jitter;
		if (delayMs <= 0) {
			return;
		}
		try {
			Thread.sleep(delayMs);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Validation check interrupted", e);
		}
	}

	private long elapsedMs(long startNanos) {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
	}

}
