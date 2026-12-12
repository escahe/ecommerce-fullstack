package com.ecommerce.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import org.springframework.web.bind.annotation.RestController;

/**
 * Layer rules inside every module (ports and adapters). The rules allow empty
 * matches so they already hold while a module has no code in a layer yet.
 */
@AnalyzeClasses(packages = "com.ecommerce", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

	@ArchTest
	static final ArchRule domainIsFrameworkFree = noClasses().that()
		.resideInAPackage("..domain..")
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage("..application..", "..adapter..", "org.springframework.web..",
				"org.springframework.security..", "org.springframework.data..", "jakarta.servlet..", "tools.jackson..",
				"com.fasterxml.jackson..")
		.allowEmptyShould(true)
		.because("the domain holds business rules only; JPA and validation annotations are the accepted exception");

	@ArchTest
	static final ArchRule applicationDoesNotDependOnAdapters = noClasses().that()
		.resideInAPackage("..application..")
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage("..adapter..", "org.springframework.web..", "jakarta.servlet..")
		.allowEmptyShould(true)
		.because("use cases are reached through ports, not through HTTP or persistence details");

	@ArchTest
	static final ArchRule inboundAdaptersDoNotUseOutboundAdapters = noClasses().that()
		.resideInAPackage("..adapter.in..")
		.should()
		.dependOnClassesThat()
		.resideInAPackage("..adapter.out..")
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule controllersCallInboundPortsOnly = noClasses().that()
		.resideInAPackage("..adapter.in..")
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage("..application.service..", "..application.port.out..")
		.allowEmptyShould(true)
		.because("controllers depend on use-case interfaces, not on their implementations");

	@ArchTest
	static final ArchRule controllersLiveInWebAdapters = classes().that()
		.areAnnotatedWith(RestController.class)
		.should()
		.resideInAPackage("..adapter.in.web..")
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule springDataRepositoriesLiveInPersistenceAdapters = classes().that()
		.areAssignableTo(org.springframework.data.repository.Repository.class)
		.should()
		.resideInAPackage("..adapter.out.persistence..")
		.allowEmptyShould(true)
		.because("services see repository ports, never Spring Data directly");

}
