package com.ecommerce.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

	private final RequestIdFilter filter = new RequestIdFilter();

	@Test
	void keepsAValidIncomingIdAndExposesItDuringTheRequestOnly() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "abc-123_XYZ");
		MockHttpServletResponse response = new MockHttpServletResponse();
		AtomicReference<String> seenInChain = new AtomicReference<>();

		filter.doFilter(request, response, (req, res) -> seenInChain.set(MDC.get(RequestIdFilter.MDC_KEY)));

		assertThat(seenInChain.get()).isEqualTo("abc-123_XYZ");
		assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("abc-123_XYZ");
		assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "with space", "line\nbreak", "quote\"", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" })
	void replacesUnsafeIds(String incoming) {
		assertThat(RequestIdFilter.resolveRequestId(incoming)).isNotEqualTo(incoming).hasSize(36);
	}

	@Test
	void generatesAnIdWhenNoneIsSent() {
		assertThat(RequestIdFilter.resolveRequestId(null)).hasSize(36);
	}

}
