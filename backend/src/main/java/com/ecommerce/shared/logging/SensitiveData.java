package com.ecommerce.shared.logging;

/** Helpers to log identifiers without logging personal data in full. */
public final class SensitiveData {

	private SensitiveData() {
	}

	/** {@code jane.doe@example.com} becomes {@code j***@example.com}. */
	public static String maskEmail(String email) {
		if (email == null || email.isBlank()) {
			return "***";
		}
		int at = email.indexOf('@');
		if (at <= 0) {
			return "***";
		}
		return email.charAt(0) + "***" + email.substring(at);
	}

}
