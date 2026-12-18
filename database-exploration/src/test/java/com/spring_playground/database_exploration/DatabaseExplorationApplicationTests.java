package com.spring_playground.database_exploration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DatabaseExplorationApplicationTests {

	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();

	@Test
	void exposesActuatorHealthMetricsAndPrometheusOnTomcat() throws Exception {
		HttpResponse<String> healthResponse = get("/actuator/health");
		assertThat(healthResponse.statusCode()).isEqualTo(200);
		assertThat(healthResponse.body()).contains("\"status\":\"UP\"");

		HttpResponse<String> tomcatMetricResponse = get("/actuator/metrics/tomcat.threads.current");
		assertThat(tomcatMetricResponse.statusCode()).isEqualTo(200);
		assertThat(tomcatMetricResponse.body()).contains("\"name\":\"tomcat.threads.current\"");

		HttpResponse<String> prometheusResponse = get("/actuator/prometheus");
		assertThat(prometheusResponse.statusCode()).isEqualTo(200);
		assertThat(prometheusResponse.body()).contains("tomcat_threads_current_threads");
	}

	@Test
	void createsAccountsExecutesTransferAndQueriesIsolationEndpoint() throws Exception {
		HttpResponse<String> sourceCreate = postJson("/api/accounts", """
			{"accountNumber":"ACC-1001","customerName":"Alice","initialBalance":1000.00}
			""");
		assertThat(sourceCreate.statusCode()).isEqualTo(200);

		HttpResponse<String> destinationCreate = postJson("/api/accounts", """
			{"accountNumber":"ACC-1002","customerName":"Bob","initialBalance":250.00}
			""");
		assertThat(destinationCreate.statusCode()).isEqualTo(200);

		HttpResponse<String> transferResponse = postJson("/api/transfers/regular", """
			{"sourceAccountNumber":"ACC-1001","destinationAccountNumber":"ACC-1002","amount":300.00}
			""");
		assertThat(transferResponse.statusCode()).isEqualTo(200);
		assertThat(transferResponse.body()).contains("\"status\":\"COMPLETED\"");

		HttpResponse<String> sourceAccount = get("/api/accounts/ACC-1001");
		assertThat(sourceAccount.statusCode()).isEqualTo(200);
		assertThat(sourceAccount.body()).contains("\"balance\":700.00");

		HttpResponse<String> destinationAccount = get("/api/accounts/ACC-1002");
		assertThat(destinationAccount.statusCode()).isEqualTo(200);
		assertThat(destinationAccount.body()).contains("\"balance\":550.00");

		HttpResponse<String> highBalanceAccounts = get("/api/isolation/phantom-read?threshold=600");
		assertThat(highBalanceAccounts.statusCode()).isEqualTo(200);
		assertThat(highBalanceAccounts.body()).contains("ACC-1001");
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create("http://localhost:" + port + path))
			.GET()
			.build();
		return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> postJson(String path, String jsonBody) throws Exception {
		HttpRequest request = HttpRequest.newBuilder()
			.uri(URI.create("http://localhost:" + port + path))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(jsonBody))
			.build();
		return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
	}

}
