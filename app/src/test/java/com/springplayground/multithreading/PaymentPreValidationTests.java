package com.springplayground.multithreading;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

import com.springplayground.AbstractIntegrationTest;

@TestPropertySource(properties = {
	"multithreading.validation.balance-latency-ms=80",
	"multithreading.validation.daily-limit-latency-ms=80",
	"multithreading.validation.fraud-latency-ms=80",
	"multithreading.validation.jitter-ms=0"
})
class PaymentPreValidationTests extends AbstractIntegrationTest {

	@Test
	void sequentialValidationRunsAllThreeChecksOnOneRequestThread() {
		ValidationResponseView response = postValidation(
			"/api/v1/payments/validate/sequential",
			Map.of(
				"paymentId", "PAY-1001",
				"sourceAccount", "ACC-001",
				"destinationAccount", "ACC-002",
				"amount", new BigDecimal("500.00")
			)
		);

		assertThat(response.paymentId()).isEqualTo("PAY-1001");
		assertThat(response.strategy()).isEqualTo("sequential");
		assertThat(response.decision()).isEqualTo("APPROVED");
		assertThat(response.totalDurationMs()).isGreaterThanOrEqualTo(220L);
		assertThat(response.checks()).hasSize(3);
		assertThat(response.checks())
			.extracting(CheckResultView::checkName)
			.containsExactly("balance", "daily-limit", "fraud");
		assertThat(response.checks())
			.allSatisfy(check -> {
				assertThat(check.status()).isEqualTo("PASSED");
				assertThat(check.endOffsetMs()).isGreaterThanOrEqualTo(check.startOffsetMs());
			});

		List<String> distinctThreads = response.checks().stream()
			.map(CheckResultView::threadName)
			.distinct()
			.toList();
		assertThat(distinctThreads).hasSize(1);
		assertThat(response.checks().get(1).startOffsetMs())
			.isGreaterThanOrEqualTo(response.checks().get(0).endOffsetMs());
		assertThat(response.checks().get(2).startOffsetMs())
			.isGreaterThanOrEqualTo(response.checks().get(1).endOffsetMs());
	}

	@Test
	void sequentialValidationAggregatesAllBusinessRuleRejectionsForAuditTrail() {
		ValidationResponseView response = postValidation(
			"/api/v1/payments/validate/sequential",
			Map.of(
				"paymentId", "PAY-1002",
				"sourceAccount", "FRAUD-999",
				"destinationAccount", "ACC-002",
				"amount", new BigDecimal("15000.00")
			)
		);

		assertThat(response.decision()).isEqualTo("REJECTED");
		assertThat(response.checks()).hasSize(3);
		assertThat(response.checks())
			.allSatisfy(check -> {
				assertThat(check.status()).isEqualTo("FAILED");
				assertThat(check.reason()).isNotBlank();
			});
	}

	@Test
	void parallelValidationFansOutAcrossDistinctWorkerThreadsFasterThanSequential() {
		Map<String, Object> payload = Map.of(
			"paymentId", "PAY-2001",
			"sourceAccount", "ACC-001",
			"destinationAccount", "ACC-002",
			"amount", new BigDecimal("500.00")
		);

		ValidationResponseView sequential = postValidation("/api/v1/payments/validate/sequential", payload);
		ValidationResponseView parallel = postValidation("/api/v1/payments/validate/parallel", payload);

		assertThat(parallel.paymentId()).isEqualTo("PAY-2001");
		assertThat(parallel.strategy()).isEqualTo("parallel");
		assertThat(parallel.decision()).isEqualTo("APPROVED");
		assertThat(parallel.checks())
			.extracting(CheckResultView::checkName)
			.containsExactly("balance", "daily-limit", "fraud");
		assertThat(parallel.checks())
			.allSatisfy(check -> {
				assertThat(check.status()).isEqualTo("PASSED");
				assertThat(check.threadName()).doesNotContain("http-nio");
			});

		List<String> distinctThreads = parallel.checks().stream()
			.map(CheckResultView::threadName)
			.distinct()
			.toList();
		assertThat(distinctThreads).hasSize(3);
		assertThat(parallel.totalDurationMs()).isLessThan((long) (sequential.totalDurationMs() * 0.7));
	}

	@Test
	void parallelValidationAggregatesAllBusinessRuleRejectionsForAuditTrail() {
		ValidationResponseView response = postValidation(
			"/api/v1/payments/validate/parallel",
			Map.of(
				"paymentId", "PAY-2002",
				"sourceAccount", "FRAUD-999",
				"destinationAccount", "ACC-002",
				"amount", new BigDecimal("15000.00")
			)
		);

		assertThat(response.strategy()).isEqualTo("parallel");
		assertThat(response.decision()).isEqualTo("REJECTED");
		assertThat(response.checks()).hasSize(3);
		assertThat(response.checks())
			.allSatisfy(check -> {
				assertThat(check.status()).isEqualTo("FAILED");
				assertThat(check.reason()).isNotBlank();
			});
	}

	@Test
	void validationRejectsPaymentWhenOnlyOneCheckFailsWhilePreservingPassingChecks() {
		ValidationResponseView response = postValidation(
			"/api/v1/payments/validate/parallel",
			Map.of(
				"paymentId", "PAY-2003",
				"sourceAccount", "ACC-001",
				"destinationAccount", "ACC-002",
				"amount", new BigDecimal("7000.00")
			)
		);

		assertThat(response.decision()).isEqualTo("REJECTED");
		assertThat(response.checks())
			.extracting(CheckResultView::checkName, CheckResultView::status)
			.containsExactly(
				org.assertj.core.groups.Tuple.tuple("balance", "PASSED"),
				org.assertj.core.groups.Tuple.tuple("daily-limit", "FAILED"),
				org.assertj.core.groups.Tuple.tuple("fraud", "PASSED")
			);
	}

	@Test
	void recordsPerStrategyValidationLatencyAndExposesResourceMetrics() {
		Map<String, Object> payload = Map.of(
			"paymentId", "PAY-3001",
			"sourceAccount", "ACC-001",
			"destinationAccount", "ACC-002",
			"amount", new BigDecimal("250.00")
		);

		postValidation("/api/v1/payments/validate/sequential", payload);
		postValidation("/api/v1/payments/validate/parallel", payload);

		client.get().uri("/actuator/metrics/payment.validation.duration?tag=strategy:sequential")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.name").isEqualTo("payment.validation.duration")
			.jsonPath("$.measurements[?(@.statistic=='COUNT')].value").isNotEmpty();

		client.get().uri("/actuator/metrics/payment.validation.duration?tag=strategy:parallel")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.name").isEqualTo("payment.validation.duration")
			.jsonPath("$.measurements[?(@.statistic=='COUNT')].value").isNotEmpty();

		client.get().uri("/actuator/metrics/jvm.threads.live").exchange().expectStatus().isOk();
		client.get().uri("/actuator/metrics/jvm.memory.used").exchange().expectStatus().isOk();
		client.get().uri("/actuator/metrics/tomcat.threads.current").exchange().expectStatus().isOk();

		client.get().uri("/actuator/prometheus")
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class)
			.value(body -> {
				assertThat(body).contains("payment_validation_duration_seconds_bucket");
				assertThat(body).contains("strategy=\"sequential\"");
				assertThat(body).contains("strategy=\"parallel\"");
			});
	}

	private ValidationResponseView postValidation(String path, Map<String, Object> payload) {
		ValidationResponseView body = client.post().uri(path)
			.contentType(MediaType.APPLICATION_JSON)
			.body(payload)
			.exchange()
			.expectStatus().isOk()
			.expectBody(ValidationResponseView.class)
			.returnResult()
			.getResponseBody();
		assertThat(body).isNotNull();
		return body;
	}

	private record ValidationResponseView(
		String paymentId,
		String strategy,
		String decision,
		long totalDurationMs,
		List<CheckResultView> checks
	) {}

	private record CheckResultView(
		String checkName,
		String status,
		String reason,
		String threadName,
		long startOffsetMs,
		long endOffsetMs
	) {}

}
