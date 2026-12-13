package com.ecommerce.orders.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestData;
import com.ecommerce.TestJwt;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The order flow through the real filter chain and PostgreSQL. */
@IntegrationTest
class OrderApiIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	private TestData data;

	private UUID jane;

	private String janeToken;

	private long keyboard;

	private long mouse;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc);
		jane = data.customer();
		janeToken = bearer(jane);
		long category = data.category();
		keyboard = data.product(category, "Keyboard", "49.90", 10);
		mouse = data.product(category, "Mouse", "19.99", 3);
	}

	// ---- Placing an order --------------------------------------------------------------

	@Test
	void aCustomerPlacesAnOrderAndTheServerComputesTheTotal() throws Exception {
		String body = place(janeToken, null, items(keyboard, 2, mouse, 1)).andExpect(status().isCreated())
			.andExpect(header().doesNotExist(OrderController.REPLAYED))
			.andExpect(jsonPath("$.status").value("PLACED"))
			.andExpect(jsonPath("$.total").value(119.79))
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.items[*].productName").value(contains("Keyboard", "Mouse")))
			.andExpect(jsonPath("$.items[0].productId").value(keyboard))
			.andExpect(jsonPath("$.items[0].unitPrice").value(49.9))
			.andExpect(jsonPath("$.items[0].quantity").value(2))
			.andExpect(jsonPath("$.items[0].subtotal").value(99.8))
			.andReturn()
			.getResponse()
			.getContentAsString();

		String id = JsonPath.read(body, "$.id");
		assertThat(UUID.fromString(id)).isNotNull();
		assertThat(data.stock(keyboard)).isEqualTo(8);
		assertThat(data.stock(mouse)).isEqualTo(2);
	}

	@Test
	void theLocationPointsToTheOrderByItsPublicId() throws Exception {
		var response = place(janeToken, null, items(keyboard, 1)).andReturn().getResponse();
		String id = JsonPath.read(response.getContentAsString(), "$.id");

		assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/orders/" + id);
		mockMvc.perform(get(response.getHeader(HttpHeaders.LOCATION)).header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id));
	}

	@Test
	void linesOfTheSameProductAreMerged() throws Exception {
		place(janeToken, null, items(keyboard, 1, mouse, 1, keyboard, 2)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.items", hasSize(2)))
			.andExpect(jsonPath("$.items[0].quantity").value(3));
		assertThat(data.stock(keyboard)).isEqualTo(7);
	}

	@Test
	void aLaterPriceChangeDoesNotRewriteThePastOrder() throws Exception {
		String id = JsonPath.read(place(janeToken, null, items(keyboard, 1)).andReturn().getResponse()
			.getContentAsString(), "$.id");
		jdbc.update("update products set price = 99.00, name = 'Keyboard v2' where id = ?", keyboard);

		mockMvc.perform(get("/api/orders/{id}", id).header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(jsonPath("$.items[0].productName").value("Keyboard"))
			.andExpect(jsonPath("$.items[0].unitPrice").value(49.9))
			.andExpect(jsonPath("$.total").value(49.9));
	}

	@Test
	void notEnoughStockIs409AndNothingIsTaken() throws Exception {
		place(janeToken, null, items(keyboard, 2, mouse, 4)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("Not enough stock for product " + mouse + "."));

		// The keyboard line was reserved first and rolled back with the rest.
		assertThat(data.stock(keyboard)).isEqualTo(10);
		assertThat(data.stock(mouse)).isEqualTo(3);
		assertThat(data.ordersOf(jane)).isZero();
	}

	@Test
	void anInactiveProductIs422() throws Exception {
		jdbc.update("update products set active = false where id = ?", mouse);

		place(janeToken, null, items(keyboard, 1, mouse, 1)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value("Product " + mouse + " is no longer available."));
		assertThat(data.stock(keyboard)).isEqualTo(10);
	}

	@Test
	void anUnknownProductIs422() throws Exception {
		place(janeToken, null, items(Long.MAX_VALUE, 1)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value("Product " + Long.MAX_VALUE + " does not exist."));
	}

	@Test
	void moreThan100UnitsOfOneProductAcrossLinesIs422() throws Exception {
		place(janeToken, null, items(keyboard, 60, keyboard, 41)).andExpect(status().isUnprocessableContent());
	}

	@Test
	void aTokenForACustomerThatNoLongerExistsIs404() throws Exception {
		place(bearer(UUID.randomUUID()), null, items(keyboard, 1)).andExpect(status().isNotFound());
		assertThat(data.stock(keyboard)).isEqualTo(10);
	}

	// ---- Validation ---------------------------------------------------------------------

	@Test
	void everyInvalidLineIsListed() throws Exception {
		place(janeToken, null, """
				{"items":[{"productId":0,"quantity":0},{"quantity":101}]}""").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("items[0].productId", "items[0].quantity", "items[1].productId", "items[1].quantity")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"items\":[]}", "{\"items\":null}", "{\"items\":[null]}" })
	void anOrderNeedsItems(String body) throws Exception {
		place(janeToken, null, body).andExpect(status().isBadRequest());
	}

	@Test
	void atMost50Lines() throws Exception {
		String lines = IntStream.rangeClosed(1, 51)
			.mapToObj(i -> "{\"productId\":%d,\"quantity\":1}".formatted(keyboard))
			.collect(Collectors.joining(","));

		place(janeToken, null, "{\"items\":[" + lines + "]}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("items"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"items\":[{\"productId\":%d,\"quantity\":1,\"unitPrice\":0.01}]}",
			"{\"items\":[{\"productId\":%d,\"quantity\":1}],\"total\":0}",
			"{\"items\":[{\"productId\":%d,\"quantity\":1}],\"customerId\":\"00000000-0000-0000-0000-000000000000\"}" })
	void pricesTotalsAndTheCustomerCannotComeFromTheClient(String template) throws Exception {
		place(janeToken, null, template.formatted(keyboard)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Unknown field."));
		assertThat(data.stock(keyboard)).isEqualTo(10);
	}

	// ---- Authorization ----------------------------------------------------------------

	@Test
	void ordersNeedACustomerToken() throws Exception {
		place(null, null, items(keyboard, 1)).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
	}

	@Test
	void anAdminCannotPlaceOrListOrdersEvenWithAnInvalidBody() throws Exception {
		String admin = "Bearer " + TestJwt.admin(UUID.randomUUID());

		place(admin, null, items(keyboard, 1)).andExpect(status().isForbidden());
		place(admin, null, "{}").andExpect(status().isForbidden());
		mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, admin)).andExpect(status().isForbidden());
		assertThat(data.stock(keyboard)).isEqualTo(10);
	}

	@Test
	void anotherCustomersOrderIs404() throws Exception {
		String id = JsonPath.read(place(janeToken, null, items(keyboard, 1)).andReturn().getResponse()
			.getContentAsString(), "$.id");
		String john = bearer(data.customer());

		mockMvc.perform(get("/api/orders/{id}", id).header(HttpHeaders.AUTHORIZATION, john))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Order " + id + " was not found."));
		mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, john))
			.andExpect(jsonPath("$.totalElements").value(0));
	}

	@Test
	void anUnknownOrMalformedOrderIdIsRejected() throws Exception {
		mockMvc.perform(get("/api/orders/{id}", UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(status().isNotFound());
		mockMvc.perform(get("/api/orders/{id}", "42").header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(status().isBadRequest());
	}

	// ---- Idempotency ------------------------------------------------------------------

	@Test
	void aRetryWithTheSameKeyReturnsTheFirstOrderAndTakesStockOnce() throws Exception {
		String key = UUID.randomUUID().toString();
		String first = place(janeToken, key, items(keyboard, 2)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();

		place(janeToken, key, items(keyboard, 2)).andExpect(status().isOk())
			.andExpect(header().string(OrderController.REPLAYED, "true"))
			.andExpect(header().doesNotExist(HttpHeaders.LOCATION))
			.andExpect(jsonPath("$.id").value((String) JsonPath.read(first, "$.id")));

		assertThat(data.stock(keyboard)).isEqualTo(8);
		assertThat(data.ordersOf(jane)).isEqualTo(1);
	}

	@Test
	void theSameKeyWithOtherItemsIs409() throws Exception {
		String key = UUID.randomUUID().toString();
		place(janeToken, key, items(keyboard, 2)).andExpect(status().isCreated());

		place(janeToken, key, items(keyboard, 3)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value(
					"This Idempotency-Key was already used for a different order. Use a new key for a new order."));
		assertThat(data.stock(keyboard)).isEqualTo(8);
	}

	@Test
	void keysAreScopedToTheCustomer() throws Exception {
		String key = UUID.randomUUID().toString();
		place(janeToken, key, items(keyboard, 1)).andExpect(status().isCreated());

		place(bearer(data.customer()), key, items(keyboard, 1)).andExpect(status().isCreated());
		assertThat(data.stock(keyboard)).isEqualTo(8);
	}

	@ParameterizedTest
	@ValueSource(strings = { "has space", "semi;colon", "0123456789012345678901234567890123456789012345678901234567890123x" })
	void aMalformedKeyIs400(String key) throws Exception {
		place(janeToken, key, items(keyboard, 1)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("idempotencyKey"));
		assertThat(data.stock(keyboard)).isEqualTo(10);
	}

	// ---- History ----------------------------------------------------------------------

	@Test
	void historyIsTheCustomersOwnOrdersNewestFirstAndPaginated() throws Exception {
		place(janeToken, null, items(keyboard, 1)).andExpect(status().isCreated());
		place(janeToken, null, items(mouse, 1)).andExpect(status().isCreated());
		place(janeToken, null, items(keyboard, 1, mouse, 1)).andExpect(status().isCreated());
		place(bearer(data.customer()), null, items(keyboard, 1)).andExpect(status().isCreated());

		mockMvc.perform(get("/api/orders").param("size", "2").header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
			.andExpect(jsonPath("$.totalElements").value(3))
			.andExpect(jsonPath("$.totalPages").value(2))
			.andExpect(jsonPath("$.content", hasSize(2)))
			.andExpect(jsonPath("$.content[0].items", hasSize(2)))
			.andExpect(jsonPath("$.content[1].items[0].productName").value("Mouse"));
		mockMvc.perform(get("/api/orders").param("page", "1").param("size", "2")
			.header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(jsonPath("$.content[0].items[0].productName").value("Keyboard"));
	}

	@Test
	void historyPagesAreCapped() throws Exception {
		mockMvc.perform(get("/api/orders").param("size", "101").header(HttpHeaders.AUTHORIZATION, janeToken))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("size"));
	}

	// ---- Helpers ------------------------------------------------------------------------

	private ResultActions place(String token, String key, String body) throws Exception {
		MockHttpServletRequestBuilder request = post("/api/orders").contentType(MediaType.APPLICATION_JSON)
			.content(body);
		if (token != null) {
			request.header(HttpHeaders.AUTHORIZATION, token);
		}
		if (key != null) {
			request.header(OrderController.IDEMPOTENCY_KEY, key);
		}
		return mockMvc.perform(request);
	}

	private static String items(Object... productAndQuantity) {
		StringBuilder lines = new StringBuilder();
		for (int i = 0; i < productAndQuantity.length; i += 2) {
			if (i > 0) {
				lines.append(',');
			}
			lines.append("{\"productId\":%s,\"quantity\":%s}".formatted(productAndQuantity[i], productAndQuantity[i + 1]));
		}
		return "{\"items\":[" + lines + "]}";
	}

	private static String bearer(UUID customer) {
		return "Bearer " + TestJwt.customer(customer);
	}

}
