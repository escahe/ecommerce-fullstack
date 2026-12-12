package com.ecommerce.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Boundaries between the business modules of the modular monolith. Each top-level
 * package under {@code com.ecommerce} is a module.
 *
 * <p>Allowed dependencies: {@code orders -> catalog, identity}; every module may use
 * {@code shared}; {@code shared} uses no module. Across modules, only in-ports
 * ({@code application.port.in}) and domain types may be used, never another
 * module's adapters, services or out-ports.
 */
@AnalyzeClasses(packages = "com.ecommerce", importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesTest {

	private static final String SHARED = "com.ecommerce.shared..";

	private static final String IDENTITY = "com.ecommerce.identity..";

	private static final String CATALOG = "com.ecommerce.catalog..";

	private static final String ORDERS = "com.ecommerce.orders..";

	@ArchTest
	static final ArchRule modulesAreFreeOfCycles = slices().matching("com.ecommerce.(*)..")
		.should()
		.beFreeOfCycles()
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule sharedDependsOnNoModule = noClasses().that()
		.resideInAPackage(SHARED)
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage(IDENTITY, CATALOG, ORDERS)
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule identityDependsOnlyOnShared = noClasses().that()
		.resideInAPackage(IDENTITY)
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage(CATALOG, ORDERS)
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule catalogDependsOnlyOnShared = noClasses().that()
		.resideInAPackage(CATALOG)
		.should()
		.dependOnClassesThat()
		.resideInAnyPackage(IDENTITY, ORDERS)
		.allowEmptyShould(true);

	@ArchTest
	static final ArchRule identityInternalsAreHidden = internalsAreHidden("identity");

	@ArchTest
	static final ArchRule catalogInternalsAreHidden = internalsAreHidden("catalog");

	@ArchTest
	static final ArchRule ordersInternalsAreHidden = internalsAreHidden("orders");

	private static ArchRule internalsAreHidden(String module) {
		String base = "com.ecommerce." + module;
		return noClasses().that()
			.resideOutsideOfPackage(base + "..")
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage(base + ".adapter..", base + ".application.service..",
					base + ".application.port.out..")
			.allowEmptyShould(true)
			.because("other modules use " + module + " only through its in-ports and domain types");
	}

}
