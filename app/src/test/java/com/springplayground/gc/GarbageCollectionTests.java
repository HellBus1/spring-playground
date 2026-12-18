package com.springplayground.gc;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.springplayground.AbstractIntegrationTest;

class GarbageCollectionTests extends AbstractIntegrationTest {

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
