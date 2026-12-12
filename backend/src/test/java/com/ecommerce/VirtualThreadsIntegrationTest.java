package com.ecommerce;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.tomcat.util.threads.VirtualThreadExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Starts the real embedded Tomcat and checks that requests run on virtual threads,
 * so a request blocked on I/O does not hold a platform thread.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = TestJwt.SECRET_PROPERTY)
@Import(TestcontainersConfiguration.class)
class VirtualThreadsIntegrationTest {

	@Autowired
	private ServletWebServerApplicationContext context;

	@Test
	void tomcatServesRequestsOnVirtualThreads() {
		TomcatWebServer webServer = (TomcatWebServer) context.getWebServer();
		Object executor = webServer.getTomcat().getConnector().getProtocolHandler().getExecutor();
		assertThat(executor).isInstanceOf(VirtualThreadExecutor.class);
	}

}
