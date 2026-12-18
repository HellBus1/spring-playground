package com.springplayground.multithreading.model;

public enum ValidationStrategy {
	SEQUENTIAL("sequential"),
	PARALLEL("parallel");

	private final String value;

	ValidationStrategy(String value) {
		this.value = value;
	}

	public String value() {
		return value;
	}
}
