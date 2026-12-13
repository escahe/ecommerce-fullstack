package com.ecommerce;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * The demo data that dev and Docker load on top of the schema. The passwords
 * checked here are the ones documented in the README.
 */
@DataJpaTest(showSql = false, properties = "spring.flyway.locations=classpath:db/migration,classpath:db/demo")
@Import(TestcontainersConfiguration.class)
class DemoDataMigrationTest {

	private static final ClassPathResource[] DEMO_SCRIPTS = { new ClassPathResource("db/demo/R__demo_catalog.sql"),
			new ClassPathResource("db/demo/R__demo_users.sql") };

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private DataSource dataSource;

	@Test
	void loadsTheDemoCatalog() {
		assertThat(count("categories")).isEqualTo(5);
		assertThat(count("products")).isEqualTo(20);
		assertThat(jdbc.queryForObject("select count(*) from products where stock = 0", Long.class))
			.as("one product is out of stock, for the demo")
			.isEqualTo(1);
	}

	@Test
	void everyDemoProductHasItsOwnUnsplashPhoto() {
		assertThat(jdbc.queryForList("select image_url from products", String.class)).hasSize(20)
			.allSatisfy(url -> assertThat(url).matches(
					"https://images\\.unsplash\\.com/photo-[0-9a-f-]+\\?w=900&h=600&fit=crop&auto=format&q=80"))
			.doesNotHaveDuplicates();
	}

	@Test
	void runningTheDemoScriptsAgainReplacesOldPicsumImagesButKeepsEditedOnes() {
		jdbc.update("update products set image_url = 'https://picsum.photos/seed/headphones/600/400' "
				+ "where name = 'Wireless Headphones'");
		jdbc.update("update products set image_url = 'https://cdn.example.com/my-tent.jpg' where name = 'Camping Tent'");
		long versionBefore = version("Wireless Headphones");

		new ResourceDatabasePopulator(DEMO_SCRIPTS).execute(dataSource);

		assertThat(imageUrl("Wireless Headphones")).startsWith("https://images.unsplash.com/photo-");
		assertThat(version("Wireless Headphones")).as("a stale admin edit must fail").isEqualTo(versionBefore + 1);
		assertThat(imageUrl("Camping Tent")).isEqualTo("https://cdn.example.com/my-tent.jpg");
		assertThat(jdbc.queryForObject("select count(*) from products where image_url like '%picsum%'", Long.class))
			.isZero();
	}

	@Test
	void demoUsersHaveTheDocumentedRolesAndPasswords() {
		BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
		Map<String, Object> admin = user("admin@ecommerce.local");
		Map<String, Object> customer = user("customer@ecommerce.local");

		assertThat(admin.get("role")).isEqualTo("ADMIN");
		assertThat(encoder.matches("Admin123!demo", (String) admin.get("password_hash"))).isTrue();
		assertThat(customer.get("role")).isEqualTo("CUSTOMER");
		assertThat(encoder.matches("Customer123!demo", (String) customer.get("password_hash"))).isTrue();
	}

	@Test
	void runningTheDemoScriptsAgainAddsNothing() {
		new ResourceDatabasePopulator(DEMO_SCRIPTS).execute(dataSource);

		assertThat(count("categories")).isEqualTo(5);
		assertThat(count("products")).isEqualTo(20);
		assertThat(count("users")).isEqualTo(2);
	}

	private long count(String table) {
		return jdbc.queryForObject("select count(*) from " + table, Long.class);
	}

	private String imageUrl(String productName) {
		return jdbc.queryForObject("select image_url from products where name = ?", String.class, productName);
	}

	private long version(String productName) {
		return jdbc.queryForObject("select version from products where name = ?", Long.class, productName);
	}

	private Map<String, Object> user(String email) {
		return jdbc.queryForMap("select role, password_hash from users where email = ?", email);
	}

}
