package com.springplayground.multithreading.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.springplayground.multithreading.model.PaymentValidationRequest;
import com.springplayground.multithreading.model.PaymentValidationResponse;
import com.springplayground.multithreading.service.PaymentPreValidationService;

@RestController
@RequestMapping("/api/v1/payments/validate")
public class PaymentPreValidationController {

	private final PaymentPreValidationService validationService;

	public PaymentPreValidationController(PaymentPreValidationService validationService) {
		this.validationService = validationService;
	}

	@PostMapping("/sequential")
	public PaymentValidationResponse validateSequential(@RequestBody PaymentValidationRequest request) {
		return validationService.validateSequential(request);
	}

	@PostMapping("/parallel")
	public PaymentValidationResponse validateParallel(@RequestBody PaymentValidationRequest request) {
		return validationService.validateParallel(request);
	}

}
