package com.springplayground.multithreading.model;

public record ValidationCheckResult(
	String checkName,
	CheckStatus status,
	String reason,
	String threadName,
	long startOffsetMs,
	long endOffsetMs
) {}
