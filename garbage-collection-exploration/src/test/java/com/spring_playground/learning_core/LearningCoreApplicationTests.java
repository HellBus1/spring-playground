package com.spring_playground.learning_core;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LearningCoreApplicationTests {

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();

	@Test
	void exposesActuatorHealthMetricsAndPrometheusOnTomcat() throws Exception {
		HttpResponse<String> healthResponse = getString("/actuator/health");
		assertThat(healthResponse.statusCode()).isEqualTo(200);
		assertThat(healthResponse.body()).contains("\"status\":\"UP\"");

		HttpResponse<String> tomcatMetricResponse = getString("/actuator/metrics/tomcat.threads.current");
		assertThat(tomcatMetricResponse.statusCode()).isEqualTo(200);
		assertThat(tomcatMetricResponse.body()).contains("\"name\":\"tomcat.threads.current\"");

		HttpResponse<String> prometheusResponse = getString("/actuator/prometheus");
		assertThat(prometheusResponse.statusCode()).isEqualTo(200);
		assertThat(prometheusResponse.body()).contains("tomcat_threads_current_threads");
	}

	@Test
	void exposesProcessEndpoint() throws Exception {
		HttpResponse<String> response = getString("/small-process");
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).isEqualTo("Small process completed 499500");
	}

	@Test
	void generatesPdfReport() throws Exception {
		HttpResponse<byte[]> response = get("/generate-pdf", HttpResponse.BodyHandlers.ofByteArray());

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
			contentType -> assertThat(contentType).contains("application/pdf")
		);
		assertThat(new String(response.body(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
	}

	private HttpResponse<String> getString(String path) throws Exception {
		return get(path, HttpResponse.BodyHandlers.ofString());
	}

	private <T> HttpResponse<T> get(String path, HttpResponse.BodyHandler<T> bodyHandler) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create("http://localhost:" + port + path))
			.GET()
			.build();
		return httpClient.send(request, bodyHandler);
	}

}
