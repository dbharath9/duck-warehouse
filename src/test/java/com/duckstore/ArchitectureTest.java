package com.duckstore;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Module boundaries of the modular monolith. The build fails if one is crossed. */
@AnalyzeClasses(packages = "com.duckstore", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule storeUsesOnlyTheWarehousePublicApi = noClasses()
            .that().resideInAPackage("com.duckstore.store..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.duckstore.warehouse.domain..", "com.duckstore.warehouse.application..",
                    "com.duckstore.warehouse.persistence..", "com.duckstore.warehouse.web..")
            .because("the store module may only use com.duckstore.warehouse.api");

    @ArchTest
    static final ArchRule warehouseDoesNotKnowTheStore = noClasses()
            .that().resideInAPackage("com.duckstore.warehouse..")
            .should().dependOnClassesThat().resideInAPackage("com.duckstore.store..");

    @ArchTest
    static final ArchRule storeDomainIsFrameworkFree = noClasses()
            .that().resideInAPackage("com.duckstore.store.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "org.apache.ibatis..", "jakarta.servlet..");

    @ArchTest
    static final ArchRule onlyPersistenceUsesMyBatis = noClasses()
            .that().resideOutsideOfPackage("com.duckstore.warehouse.persistence..")
            .should().dependOnClassesThat().resideInAPackage("org.apache.ibatis..");

    @ArchTest
    static final ArchRule sharedKernelDependsOnNoModule = noClasses()
            .that().resideInAPackage("com.duckstore.shared..")
            .should().dependOnClassesThat().resideInAnyPackage("com.duckstore.warehouse..", "com.duckstore.store..");

    @ArchTest
    static final ArchRule webLayersDoNotTouchPersistence = noClasses()
            .that().resideInAnyPackage("com.duckstore.warehouse.web..", "com.duckstore.store.web..")
            .should().dependOnClassesThat().resideInAPackage("com.duckstore.warehouse.persistence..");
}
