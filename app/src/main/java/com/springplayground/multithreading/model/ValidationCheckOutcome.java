package com.springplayground.multithreading.model;

public record ValidationCheckOutcome(
	CheckStatus status,
	String reason
) {
	public static ValidationCheckOutcome passed(String reason) {
		return new ValidationCheckOutcome(CheckStatus.PASSED, reason);
	}

	public static ValidationCheckOutcome failed(String reason) {
		return new ValidationCheckOutcome(CheckStatus.FAILED, reason);
	}
}
