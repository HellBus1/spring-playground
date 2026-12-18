package com.springplayground.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.springplayground.database.model.CreateAccountRequest;
import com.springplayground.database.model.TransferRequest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DatabaseExplorationTests {

	@LocalServerPort
	private int port;

	private RestTestClient client;

	@BeforeEach
	void setUp() {
		client = RestTestClient.bindToServer()
			.baseUrl("http://localhost:" + port)
			.build();
	}

	@Test
	void createsAccountsExecutesRegularTransferAndQueriesIsolationEndpoint() {
		CreateAccountRequest source = new CreateAccountRequest();
		source.setAccountNumber("ACC-1001");
		source.setCustomerName("Alice");
		source.setInitialBalance(new BigDecimal("1000.00"));

		CreateAccountRequest destination = new CreateAccountRequest();
		destination.setAccountNumber("ACC-1002");
		destination.setCustomerName("Bob");
		destination.setInitialBalance(new BigDecimal("250.00"));

		client.post().uri("/api/accounts")
			.contentType(MediaType.APPLICATION_JSON)
			.body(source)
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.accountNumber").isEqualTo("ACC-1001");

		client.post().uri("/api/accounts")
			.contentType(MediaType.APPLICATION_JSON)
			.body(destination)
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.accountNumber").isEqualTo("ACC-1002");

		TransferRequest transfer = new TransferRequest();
		transfer.setSourceAccountNumber("ACC-1001");
		transfer.setDestinationAccountNumber("ACC-1002");
		transfer.setAmount(new BigDecimal("300.00"));

		client.post().uri("/api/transfers/regular")
			.contentType(MediaType.APPLICATION_JSON)
			.body(transfer)
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("COMPLETED");

		client.get().uri("/api/accounts/ACC-1001")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.balance").isEqualTo(700.0);

		client.get().uri("/api/accounts/ACC-1002")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.balance").isEqualTo(550.0);

		client.get().uri("/api/isolation/phantom-read?threshold=600")
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class)
			.value(body -> assertThat(body).contains("ACC-1001"));
	}

}
