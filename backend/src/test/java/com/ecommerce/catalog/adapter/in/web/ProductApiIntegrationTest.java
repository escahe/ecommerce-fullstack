package com.ecommerce.catalog.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.ecommerce.IntegrationTest;
import com.ecommerce.TestJwt;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.interceptor.SimpleKey;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * The catalog API through the real filter chain: public reads with caching headers,
 * admin-only writes, validation and error bodies. Each test works in its own
 * category, because integration tests share one database.
 */
@IntegrationTest
class ProductApiIntegrationTest {

	private static final String ADMIN = "Bearer " + TestJwt.admin(UUID.randomUUID());

	private static final String CUSTOMER = "Bearer " + TestJwt.customer(UUID.randomUUID());

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private CacheManager cacheManager;

	private long categoryId;

	private String categoryName;

	@BeforeEach
	void setUp() {
		categoryName = "Category " + UUID.randomUUID();
		categoryId = jdbc.queryForObject(
				"insert into categories (name, created_at, updated_at) values (?, now(), now()) returning id",
				Long.class, categoryName);
	}

	// ---- Public reads --------------------------------------------------------------

	@Test
	void anyoneCanSearchTheCatalog() throws Exception {
		long book = insertProduct("Clean Code", "32.99");
		insertProduct("Refactoring", "45.00");

		mockMvc.perform(get("/api/products").param("categoryId", Long.toString(categoryId)).param("name", "clean"))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=30, public"))
			.andExpect(header().exists(HttpHeaders.ETAG))
			.andExpect(jsonPath("$.totalElements").value(1))
			.andExpect(jsonPath("$.totalPages").value(1))
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.content[0].id").value(book))
			.andExpect(jsonPath("$.content[0].name").value("Clean Code"))
			.andExpect(jsonPath("$.content[0].price").value(32.99))
			.andExpect(jsonPath("$.content[0].stock").value(10))
			.andExpect(jsonPath("$.content[0].active").value(true))
			.andExpect(jsonPath("$.content[0].category.id").value(categoryId))
			.andExpect(jsonPath("$.content[0].category.name").value(categoryName))
			.andExpect(jsonPath("$.content[0].version").value(0));
	}

	@Test
	void searchCombinesFiltersSortsAndPages() throws Exception {
		insertProduct("A", "10.00");
		insertProduct("B", "20.00");
		insertProduct("C", "30.00");
		insertProduct("D", "40.00");

		mockMvc
			.perform(get("/api/products").param("categoryId", Long.toString(categoryId))
				.param("minPrice", "15")
				.param("maxPrice", "40.00")
				.param("sort", "price,desc")
				.param("page", "0")
				.param("size", "2"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.content[*].name").value(contains("D", "C")))
			.andExpect(jsonPath("$.totalElements").value(3))
			.andExpect(jsonPath("$.totalPages").value(2));
	}

	@Test
	void anUnchangedResultIsAnEmpty304() throws Exception {
		insertProduct("Clean Code", "32.99");
		MockHttpServletRequestBuilder search = get("/api/products").param("categoryId", Long.toString(categoryId));
		String etag = mockMvc.perform(search).andReturn().getResponse().getHeader(HttpHeaders.ETAG);

		mockMvc.perform(get("/api/products").param("categoryId", Long.toString(categoryId))
			.header(HttpHeaders.IF_NONE_MATCH, etag)).andExpect(status().isNotModified())
			.andExpect(content().string(""));

		insertProduct("Refactoring", "45.00");
		mockMvc.perform(get("/api/products").param("categoryId", Long.toString(categoryId))
			.header(HttpHeaders.IF_NONE_MATCH, etag)).andExpect(status().isOk());
	}

	@Test
	void theDetailIsPublicAndAlwaysRevalidated() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(get("/api/products/{id}", id))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-cache, public"))
			.andExpect(header().exists(HttpHeaders.ETAG))
			.andExpect(jsonPath("$.name").value("Clean Code"))
			.andExpect(jsonPath("$.category.name").value(categoryName));
	}

	@Test
	void anUnknownProductIs404() throws Exception {
		mockMvc.perform(get("/api/products/{id}", Long.MAX_VALUE))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("Product " + Long.MAX_VALUE + " was not found."))
			.andExpect(header().doesNotExist(HttpHeaders.ETAG));
	}

	@Test
	void categoriesArePublicCachedAndOrderedByName() throws Exception {
		cacheManager.getCache("categories").clear();

		mockMvc.perform(get("/api/categories"))
			.andExpect(status().isOk())
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=300, public"))
			.andExpect(jsonPath("$[*].name").value(hasItem(categoryName)));

		assertThat(cacheManager.getCache("categories").get(SimpleKey.EMPTY)).isNotNull();
	}

	// ---- Search validation ------------------------------------------------------------

	@Test
	void anInvertedPriceRangeIsReportedOnMinPrice() throws Exception {
		mockMvc.perform(get("/api/products").param("minPrice", "50").param("maxPrice", "10"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("minPrice"))
			.andExpect(jsonPath("$.errors[0].message").value("must not be greater than maxPrice"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "stock", "passwordHash", "name,sideways", "price;drop table products" })
	void sortingOutsideTheAllowListIs400(String sort) throws Exception {
		mockMvc.perform(get("/api/products").param("sort", sort))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("sort"));
	}

	@Test
	void pageSizeIsCappedAt100() throws Exception {
		mockMvc.perform(get("/api/products").param("size", "100")).andExpect(status().isOk());
		mockMvc.perform(get("/api/products").param("size", "101").param("page", "-1"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("page", "size")));
	}

	@Test
	void unparsableFiltersAre400WithoutJavaTypesInTheBody() throws Exception {
		mockMvc.perform(get("/api/products").param("minPrice", "cheap").param("categoryId", "books"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("categoryId", "minPrice")))
			.andExpect(jsonPath("$.errors[*].message").value(contains("Invalid value.", "Invalid value.")))
			.andExpect(content().string(not(containsString("java"))))
			.andExpect(content().string(not(containsString("BigDecimal"))));
	}

	@Test
	void anInvalidPathIdIs400() throws Exception {
		mockMvc.perform(get("/api/products/{id}", "abc")).andExpect(status().isBadRequest());
		mockMvc.perform(get("/api/products/{id}", 0)).andExpect(status().isBadRequest());
	}

	@Test
	void sqlInTheNameFilterIsJustText() throws Exception {
		insertProduct("Clean Code", "32.99");

		mockMvc
			.perform(get("/api/products").param("categoryId", Long.toString(categoryId))
				.param("name", "' or '1'='1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.totalElements").value(0));
		assertThat(jdbc.queryForObject("select count(*) from products where category_id = ?", Long.class,
				categoryId)).isEqualTo(1);
	}

	// ---- Writes: authorization ---------------------------------------------------------

	@Test
	void writesNeedAToken() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(json(post("/api/products"), validBody())).andExpect(status().isUnauthorized());
		mockMvc.perform(json(put("/api/products/{id}", id), updateBody(0))).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/products/{id}", id)).andExpect(status().isUnauthorized());
	}

	@Test
	void customersCannotWriteEvenWithAnInvalidBody() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(json(post("/api/products"), validBody()).header(HttpHeaders.AUTHORIZATION, CUSTOMER))
			.andExpect(status().isForbidden());
		// The role is checked before the body is read, so validation reveals nothing.
		mockMvc.perform(json(post("/api/products"), "{}").header(HttpHeaders.AUTHORIZATION, CUSTOMER))
			.andExpect(status().isForbidden());
		mockMvc.perform(json(put("/api/products/{id}", id), updateBody(0)).header(HttpHeaders.AUTHORIZATION, CUSTOMER))
			.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, CUSTOMER))
			.andExpect(status().isForbidden());

		assertThat(jdbc.queryForObject("select active from products where id = ?", Boolean.class, id)).isTrue();
	}

	// ---- Writes: admin ------------------------------------------------------------------

	@Test
	void anAdminCreatesAProduct() throws Exception {
		MvcResult result = mockMvc.perform(json(post("/api/products"), """
				{"name":"  Domain-Driven Design ","description":"Tackling complexity","price":54.2,"stock":7,
				 "imageUrl":"https://example.com/ddd.png","categoryId":%d}""".formatted(categoryId))
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.name").value("Domain-Driven Design"))
			.andExpect(jsonPath("$.price").value(54.2))
			.andExpect(jsonPath("$.active").value(true))
			.andExpect(jsonPath("$.version").value(0))
			.andExpect(jsonPath("$.category.name").value(categoryName))
			.andReturn();

		long id = ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
		assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/products/" + id);
		assertThat(jdbc.queryForObject("select price::text from products where id = ?", String.class, id))
			.isEqualTo("54.20");
	}

	@Test
	void anAdminEditsAProductWithItsCurrentVersion() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(json(put("/api/products/{id}", id), updateBody(0)).header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Clean Code, 2nd edition"))
			.andExpect(jsonPath("$.price").value(39.9))
			.andExpect(jsonPath("$.stock").value(4))
			.andExpect(jsonPath("$.version").value(1));
	}

	@Test
	void anEditBasedOnAnOldVersionIs409() throws Exception {
		long id = insertProduct("Clean Code", "32.99");
		// An order sells one unit after the admin loaded the product: the version moves on.
		jdbc.update("update products set stock = stock - 1, version = version + 1 where id = ?", id);

		mockMvc.perform(json(put("/api/products/{id}", id), updateBody(0)).header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("The product was changed by another request. Reload it and try again."));
		assertThat(jdbc.queryForObject("select stock from products where id = ?", Integer.class, id)).isEqualTo(9);
	}

	@Test
	void anAdminRemovesAProductFromTheCatalog() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(delete("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isNoContent());
		mockMvc.perform(delete("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/products").param("categoryId", Long.toString(categoryId)))
			.andExpect(jsonPath("$.totalElements").value(0));
		mockMvc.perform(get("/api/products/{id}", id))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.active").value(false));
	}

	@Test
	void writingAnUnknownProductIs404() throws Exception {
		mockMvc
			.perform(json(put("/api/products/{id}", Long.MAX_VALUE), updateBody(0)).header(HttpHeaders.AUTHORIZATION,
					ADMIN))
			.andExpect(status().isNotFound());
		mockMvc.perform(delete("/api/products/{id}", Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isNotFound());
	}

	@Test
	void anUnknownCategoryIs422() throws Exception {
		mockMvc.perform(json(post("/api/products"), """
				{"name":"Book","price":1,"stock":1,"categoryId":%d}""".formatted(Long.MAX_VALUE))
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.detail").value("Category " + Long.MAX_VALUE + " does not exist."));
	}

	@Test
	void everyInvalidFieldIsListed() throws Exception {
		mockMvc.perform(json(post("/api/products"), """
				{"name":" ","price":-1,"stock":-1,"imageUrl":"javascript:alert(1)","categoryId":0}""")
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("categoryId", "imageUrl", "name", "price", "stock")))
			.andExpect(content().string(not(containsString("javascript"))));
	}

	@Test
	void pricesWithMoreThanTwoDecimalsAreRejected() throws Exception {
		mockMvc.perform(json(post("/api/products"), """
				{"name":"Book","price":1.999,"stock":1,"categoryId":%d}""".formatted(categoryId))
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("price"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"id\":1", "\"active\":false", "\"version\":5", "\"createdAt\":\"2020-01-01T00:00:00Z\"" })
	void fieldsTheClientMayNotSetAreRejected(String extraField) throws Exception {
		mockMvc.perform(json(post("/api/products"), """
				{"name":"Book","price":1,"stock":1,"categoryId":%d,%s}""".formatted(categoryId, extraField))
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Unknown field."));
		assertThat(jdbc.queryForObject("select count(*) from products where category_id = ?", Long.class,
				categoryId)).isZero();
	}

	@Test
	void anEditMustSayWhichVersionItIsBasedOn() throws Exception {
		long id = insertProduct("Clean Code", "32.99");

		mockMvc.perform(json(put("/api/products/{id}", id), """
				{"name":"Book","price":1,"stock":1,"categoryId":%d}""".formatted(categoryId))
			.header(HttpHeaders.AUTHORIZATION, ADMIN))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("version"));
	}

	@Test
	void theOpenApiDescriptionShowsThePublicSearchAndItsParameters() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/api/products'].get.parameters[*].name")
				.value(contains("name", "categoryId", "minPrice", "maxPrice", "page", "size", "sort")))
			.andExpect(jsonPath("$.paths['/api/products'].get.security").isEmpty())
			.andExpect(jsonPath("$.paths['/api/products'].post.security").doesNotExist());
	}

	// ---- Helpers ------------------------------------------------------------------------

	private long insertProduct(String name, String price) {
		return jdbc.queryForObject("""
				insert into products (name, price, stock, category_id, created_at, updated_at)
				values (?, ?::numeric, 10, ?, now(), now()) returning id""", Long.class, name, price, categoryId);
	}

	private String validBody() {
		return """
				{"name":"Book","price":10,"stock":1,"categoryId":%d}""".formatted(categoryId);
	}

	private String updateBody(long version) {
		return """
				{"name":"Clean Code, 2nd edition","price":39.9,"stock":4,"categoryId":%d,"version":%d}"""
			.formatted(categoryId, version);
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
		return request.contentType(MediaType.APPLICATION_JSON).content(body);
	}

}
