package com.springplayground.gc;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GarbageCollectionTests {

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
	void exposesProcessEndpoint() {
		client.get().uri("/small-process")
			.exchange()
			.expectStatus().isOk()
			.expectBody(String.class)
			.isEqualTo("Small process completed 499500");
	}

	@Test
	void generatesPdfReport() {
		client.get().uri("/generate-pdf")
			.exchange()
			.expectStatus().isOk()
			.expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PDF)
			.expectBody(byte[].class)
			.value(body -> {
				assertThat(body).hasSizeGreaterThan(5);
				assertThat(new String(body, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
			});
	}

}
