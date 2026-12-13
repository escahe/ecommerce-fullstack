package com.ecommerce.catalog.adapter.in.web;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * ETags for the public catalog: a hash of the response body, so a client that sends
 * {@code If-None-Match} with an unchanged result gets an empty 304. The query still
 * runs; what is saved is the transfer and the client's rendering work.
 */
@Configuration(proxyBeanMethods = false)
class CatalogWebConfig {

	@Bean
	FilterRegistrationBean<ShallowEtagHeaderFilter> catalogEtagFilter() {
		FilterRegistrationBean<ShallowEtagHeaderFilter> registration = new FilterRegistrationBean<>(
				new ShallowEtagHeaderFilter());
		registration.addUrlPatterns("/api/products", "/api/products/*", "/api/categories");
		registration.setName("catalogEtagFilter");
		return registration;
	}

}
