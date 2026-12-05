package db.peronella.contracts;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "db.peronella.contracts", importOptions = ImportOption.DoNotIncludeTests.class)
class PlatformContractsArchitectureTest {

    @ArchTest
    static final ArchRule mustNotDependOnPersistence = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("jakarta.persistence..", "org.springframework.data..");

    @ArchTest
    static final ArchRule mustNotDependOnSpringStereotypesOrWebControllers = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.stereotype..", "org.springframework.web.bind.annotation..");

    @ArchTest
    static final ArchRule noFieldInjection = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
}
