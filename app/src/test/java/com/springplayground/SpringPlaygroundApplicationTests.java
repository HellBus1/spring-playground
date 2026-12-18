package com.springplayground;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SpringPlaygroundApplicationTests extends AbstractIntegrationTest {

	@Test
	void exposesActuatorHealthMetricsAndPrometheusOnTomcat() {
		client.get().uri("/actuator/health")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("UP");

		client.get().uri("/actuator/metrics/tomcat.threads.current")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.name").isEqualTo("tomcat.threads.current");

		client.get().uri("/actuator/prometheus")
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class)
			.value(body -> assertThat(body).contains("tomcat_threads_current_threads"));
	}

}
