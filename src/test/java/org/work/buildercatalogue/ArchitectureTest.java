package org.work.buildercatalogue;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Enforces the hexagonal (ports and adapters) boundaries described in
 * {@code .claude/docs/builder-catalogue.md}, so they can't erode unnoticed.
 */
@AnalyzeClasses(packages = "org.work.buildercatalogue", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String[] FRAMEWORKS = {
            "org.springframework..", "com.fasterxml.jackson..", "tools.jackson..", "jakarta.."};

    /** Dependencies point inwards only: adapters → application → domain. Only config sees everything. */
    @ArchTest
    static final ArchRule layersDependInwardsOnly = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Domain").definedBy("..domain..")
            .layer("Application").definedBy("..application..")
            .layer("Adapters").definedBy("..adapter..")
            .layer("Config").definedBy("..config..")
            .whereLayer("Config").mayNotBeAccessedByAnyLayer()
            .whereLayer("Adapters").mayOnlyBeAccessedByLayers("Config")
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Adapters", "Config")
            .whereLayer("Domain").mayOnlyBeAccessedByLayers("Application", "Adapters", "Config");

    /** The domain is plain Java: no framework types or annotations, so it is testable on its own. */
    @ArchTest
    static final ArchRule domainIsFrameworkFree = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
            .because("the domain must stay plain Java, wired in config/BeanConfig");

    /** The application layer is plain Java too: use cases and ports, no Spring annotations. */
    @ArchTest
    static final ArchRule applicationIsFrameworkFree = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS)
            .because("services are wired in config/BeanConfig, not by annotations");

    /** The inbound adapter talks to use-case interfaces, never to service implementations or outbound ports. */
    @ArchTest
    static final ArchRule webAdapterUsesOnlyInboundPorts = noClasses()
            .that().resideInAPackage("..adapter.in..")
            .should().dependOnClassesThat().resideInAnyPackage("..application.service..", "..application.port.out..");

    /** The outbound adapter implements outbound ports only; it never calls use cases. */
    @ArchTest
    static final ArchRule apiAdapterUsesOnlyOutboundPorts = noClasses()
            .that().resideInAPackage("..adapter.out..")
            .should().dependOnClassesThat().resideInAnyPackage("..application.service..", "..application.port.in..");

    /** Inbound and outbound adapters don't know about each other. */
    @ArchTest
    static final ArchRule adaptersAreIndependent = slices()
            .matching("org.work.buildercatalogue.adapter.(*)..")
            .should().notDependOnEachOther();

    /** Ports are contracts. */
    @ArchTest
    static final ArchRule portsAreInterfaces = classes()
            .that().resideInAPackage("..application.port..")
            .should().beInterfaces();

    @ArchTest
    static final ArchRule noPackageCycles = slices()
            .matching("org.work.buildercatalogue.(*)..")
            .should().beFreeOfCycles();
}
