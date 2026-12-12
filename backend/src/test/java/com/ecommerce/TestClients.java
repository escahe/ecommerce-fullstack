package com.ecommerce;

import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Gives each test its own client IP, so the per-IP rate limit on the auth
 * endpoints never couples tests that share an application context.
 */
public final class TestClients {

	private static final AtomicInteger NEXT = new AtomicInteger(1);

	private TestClients() {
	}

	public static RequestPostProcessor newClientIp() {
		int n = NEXT.getAndIncrement();
		String ip = "10.%d.%d.%d".formatted((n >> 16) & 0xff, (n >> 8) & 0xff, n & 0xff);
		return request -> {
			request.setRemoteAddr(ip);
			return request;
		};
	}

}
