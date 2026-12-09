package db.peronella.contracts;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.jspecify.annotations.NullMarked;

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

    @ArchTest
    static final ArchRule noStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule noGenericExceptions = NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule noLegacyDateOrCalendarTypes = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Date")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Calendar");

    @ArchTest
    static final ArchRule allPackagesMustBeNullMarked = classes().should(resideInNullMarkedPackage());

    @ArchTest
    static final ArchRule noDeprecatedSpringNullabilityAnnotations =
            noClasses().should().dependOnClassesThat().resideInAPackage("org.springframework.lang..");

    @ArchTest
    static final ArchRule noLegacyJackson2Databind = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "com.fasterxml.jackson.databind..",
                    "com.fasterxml.jackson.core..",
                    "com.fasterxml.jackson.datatype..");

    @ArchTest
    static final ArchRule noLegacyJavaxEePackages = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "javax.persistence..",
                    "javax.validation..",
                    "javax.servlet..",
                    "javax.annotation..",
                    "javax.transaction..");

    @org.junit.jupiter.api.Test
    void testClassesMustNotUseDeprecatedOrRemovedApis() {
        var allClasses =
                new com.tngtech.archunit.core.importer.ClassFileImporter().importPackages("db.peronella.contracts");
        noClasses()
                .should()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.web.client.RestTemplate")
                .orShould()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.boot.test.web.client.TestRestTemplate")
                .orShould()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.boot.resttestclient.TestRestTemplate")
                .orShould()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.boot.test.mock.mockito.MockBean")
                .orShould()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.boot.test.mock.mockito.SpyBean")
                .orShould()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework.lang..",
                        "com.fasterxml.jackson.databind..",
                        "com.fasterxml.jackson.core..",
                        "com.fasterxml.jackson.datatype..",
                        "javax.persistence..",
                        "javax.validation..",
                        "javax.servlet..",
                        "javax.annotation..",
                        "javax.transaction..")
                .check(allClasses);
    }

    private static ArchCondition<JavaClass> resideInNullMarkedPackage() {
        return new ArchCondition<>("reside in a @NullMarked package") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                if ("package-info".equals(javaClass.getSimpleName())) {
                    return;
                }
                if (!javaClass.getPackage().isAnnotatedWith(NullMarked.class)) {
                    events.add(SimpleConditionEvent.violated(
                            javaClass,
                            javaClass.getName()
                                    + " resides in package "
                                    + javaClass.getPackageName()
                                    + " without @NullMarked package-info.java"));
                }
            }
        };
    }
}
