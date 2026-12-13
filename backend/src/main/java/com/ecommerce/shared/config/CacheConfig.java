package com.ecommerce.shared.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Enables {@code @Cacheable}. The caches are Caffeine caches local to each instance
 * (names and limits in application.yml); a shared cache such as Redis would replace
 * them when data written through the API needs to be invalidated on every instance.
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class CacheConfig {

}
