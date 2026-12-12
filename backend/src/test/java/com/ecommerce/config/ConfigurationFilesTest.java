package com.ecommerce.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fails the build when a configuration file uses a property that Spring Boot has
 * deprecated. Properties deprecated at "error" level are no longer bound at all, so
 * the setting would be silently ignored.
 */
class ConfigurationFilesTest {

	/** Deprecated property name to its replacement (or "no replacement"). */
	private static final Map<String, String> DEPRECATED = new HashMap<>();

	@BeforeAll
	static void loadSpringBootMetadata() throws IOException {
		JsonMapper mapper = JsonMapper.builder().build();
		Resource[] metadata = new PathMatchingResourcePatternResolver()
			.getResources("classpath*:META-INF/spring-configuration-metadata.json");
		assertThat(metadata).as("Spring Boot configuration metadata on the classpath").isNotEmpty();
		for (Resource resource : metadata) {
			try (InputStream in = resource.getInputStream()) {
				for (JsonNode property : mapper.readTree(in).path("properties")) {
					JsonNode deprecation = property.path("deprecation");
					if (!deprecation.isMissingNode() && !deprecation.isNull()) {
						String replacement = deprecation.path("replacement").asString("no replacement");
						DEPRECATED.put(property.path("name").asString(), replacement);
					}
				}
			}
		}
	}

	@ParameterizedTest
	@ValueSource(strings = { "application.yml", "application-dev.yml", "application-prod.yml" })
	void usesNoDeprecatedSpringBootProperty(String file) throws IOException {
		Map<String, String> used = new TreeMap<>();
		List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
		for (PropertySource<?> source : sources) {
			for (String name : ((EnumerablePropertySource<?>) source).getPropertyNames()) {
				String key = name.replaceAll("\\[\\d+]$", "");
				if (DEPRECATED.containsKey(key)) {
					used.put(key, DEPRECATED.get(key));
				}
			}
		}

		assertThat(used).as("deprecated properties in %s (name=replacement)", file).isEmpty();
	}

}
