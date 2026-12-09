package db.peronella.sample;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
import static com.tngtech.archunit.library.ProxyRules.no_classes_should_directly_call_other_methods_declared_in_the_same_class_that_are_annotated_with;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaParameter;
import com.tngtech.archunit.core.domain.JavaParameterizedType;
import com.tngtech.archunit.core.domain.JavaType;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import jakarta.validation.Valid;
import java.util.HashSet;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@AnalyzeClasses(packages = "db.peronella.sample", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule controllersMustNotAccessRepositoriesDirectly = noClasses()
            .that()
            .resideInAPackage("..controller..")
            .or()
            .areAnnotatedWith(RestController.class)
            .or()
            .areAnnotatedWith(Controller.class)
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(org.springframework.stereotype.Repository.class)
            .orShould()
            .dependOnClassesThat(assignableTo(Repository.class))
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllersMustNotAcceptOrReturnEntities = methods()
            .that()
            .areDeclaredInClassesThat()
            .resideInAPackage("..controller..")
            .or()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(RestController.class)
            .or()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Controller.class)
            .should(notAcceptOrReturnEntityTypes())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule servicesMustNotDependOnControllers = noClasses()
            .that()
            .resideInAPackage("..service..")
            .or()
            .areAnnotatedWith(Service.class)
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..controller..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(RestController.class)
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(Controller.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositoriesMustNotDependOnControllersOrServices = noClasses()
            .that()
            .resideInAPackage("..repository..")
            .or()
            .areAnnotatedWith(org.springframework.stereotype.Repository.class)
            .or()
            .areAssignableTo(Repository.class)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..controller..", "..service..")
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(RestController.class)
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(Controller.class)
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(Service.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule controllersMustResideInFeaturePackages = classes()
            .that()
            .resideInAPackage("..controller..")
            .or()
            .areAnnotatedWith(RestController.class)
            .should()
            .resideInAPackage("db.peronella.sample.*..")
            .andShould()
            .resideOutsideOfPackages("db.peronella.sample", "db.peronella.sample.common..");

    @ArchTest
    static final ArchRule servicesAndRepositoriesMustResideInFeaturePackages = classes()
            .that()
            .areAnnotatedWith(Service.class)
            .or()
            .areAnnotatedWith(org.springframework.stereotype.Repository.class)
            .or()
            .areAssignableTo(Repository.class)
            .should()
            .resideInAPackage("db.peronella.sample.*..")
            .andShould()
            .resideOutsideOfPackages("db.peronella.sample", "db.peronella.sample.common..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule commonMustNotDependOnFeaturePackages = noClasses()
            .that()
            .resideInAPackage("db.peronella.sample.common..")
            .should()
            .dependOnClassesThat(JavaClass.Predicates.resideInAPackage("db.peronella.sample.*..")
                    .and(JavaClass.Predicates.resideOutsideOfPackages(
                            "db.peronella.sample", "db.peronella.sample.common..")));

    @ArchTest
    static final ArchRule servicesMustNotUseLegacyRestTemplate = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.web.client.RestTemplate");

    @ArchTest
    static final ArchRule noFieldInjectionAutowired = noFields().should().beAnnotatedWith(Autowired.class);

    @ArchTest
    static final ArchRule constructorInjectionOnly = NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule noStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noJavaUtilLogging = NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;

    @ArchTest
    static final ArchRule noGenericExceptions = NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule allPackagesMustBeNullMarked = classes().should(resideInNullMarkedPackage());

    @ArchTest
    static final ArchRule restControllerAdviceMustResideInCommonException = classes()
            .that()
            .areAnnotatedWith(RestControllerAdvice.class)
            .or()
            .areAnnotatedWith(ControllerAdvice.class)
            .should()
            .resideInAPackage("db.peronella.sample.common.exception..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule exceptionHandlersMustResideInRestControllerAdvice = methods()
            .that()
            .areAnnotatedWith(ExceptionHandler.class)
            .should()
            .beDeclaredInClassesThat()
            .areAnnotatedWith(RestControllerAdvice.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule servicesAndRepositoriesMustNotDependOnAdvice = noClasses()
            .that()
            .resideInAnyPackage("..service..", "..repository..")
            .or()
            .areAnnotatedWith(Service.class)
            .or()
            .areAnnotatedWith(org.springframework.stereotype.Repository.class)
            .or()
            .areAssignableTo(Repository.class)
            .should()
            .dependOnClassesThat()
            .areAnnotatedWith(RestControllerAdvice.class)
            .orShould()
            .dependOnClassesThat()
            .areAnnotatedWith(ControllerAdvice.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactionalOnlyOnServices = methods()
            .that()
            .areAnnotatedWith(Transactional.class)
            .or()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(Transactional.class)
            .should()
            .beDeclaredInClassesThat()
            .areAnnotatedWith(Service.class)
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule transactionalMethodsMustBePublic = methods()
            .that()
            .areAnnotatedWith(Transactional.class)
            .should()
            .bePublic()
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule noJakartaTransactional =
            noClasses().should().dependOnClassesThat().haveFullyQualifiedName("jakarta.transaction.Transactional");

    @ArchTest
    static final ArchRule noTransactionalSelfInvocation =
            no_classes_should_directly_call_other_methods_declared_in_the_same_class_that_are_annotated_with(
                            Transactional.class)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule configurationsMustDisableProxyBeanMethods = classes()
            .that()
            .areAnnotatedWith(Configuration.class)
            .and()
            .areNotAnnotatedWith(SpringBootApplication.class)
            .should(disableProxyBeanMethods())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule requestBodyParametersMustBeValidated = methods()
            .that()
            .areDeclaredInClassesThat()
            .areAnnotatedWith(RestController.class)
            .should(validateRequestBodyParameters())
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule featureSlicesMustBeFreeOfCycles =
            slices().matching("db.peronella.sample.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule noLegacyDateOrCalendarTypes = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Date")
            .orShould()
            .dependOnClassesThat()
            .haveFullyQualifiedName("java.util.Calendar");

    @ArchTest
    static final ArchRule controllersMustNotCarryOpenApiAnnotations = noClasses()
            .that()
            .areAnnotatedWith(RestController.class)
            .or()
            .areAnnotatedWith(Controller.class)
            .should()
            .dependOnClassesThat()
            .resideInAPackage("io.swagger.v3.oas.annotations..");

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
                new com.tngtech.archunit.core.importer.ClassFileImporter().importPackages("db.peronella.sample");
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

    private static ArchCondition<JavaClass> disableProxyBeanMethods() {
        return new ArchCondition<>("set @Configuration(proxyBeanMethods = false)") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                Configuration configuration = javaClass.getAnnotationOfType(Configuration.class);
                if (configuration.proxyBeanMethods()) {
                    events.add(SimpleConditionEvent.violated(
                            javaClass, javaClass.getName() + " must declare @Configuration(proxyBeanMethods = false)"));
                }
            }
        };
    }

    private static ArchCondition<JavaMethod> validateRequestBodyParameters() {
        return new ArchCondition<>("annotate @RequestBody parameters with @Valid or @Validated") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                for (JavaParameter parameter : method.getParameters()) {
                    if (parameter.isAnnotatedWith(RequestBody.class)
                            && !parameter.isAnnotatedWith(Valid.class)
                            && !parameter.isAnnotatedWith(Validated.class)) {
                        events.add(SimpleConditionEvent.violated(
                                method,
                                method.getFullName() + " has @RequestBody parameter without @Valid or @Validated"));
                    }
                }
            }
        };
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

    private static ArchCondition<JavaMethod> notAcceptOrReturnEntityTypes() {
        return new ArchCondition<>("not accept or return @Entity types") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                if (containsEntity(method.getReturnType(), new HashSet<>())) {
                    events.add(SimpleConditionEvent.violated(
                            method,
                            method.getFullName() + " returns an @Entity type: "
                                    + method.getReturnType().getName()));
                }
                for (JavaType paramType : method.getParameterTypes()) {
                    if (containsEntity(paramType, new HashSet<>())) {
                        events.add(SimpleConditionEvent.violated(
                                method,
                                method.getFullName() + " accepts an @Entity parameter: " + paramType.getName()));
                    }
                }
            }
        };
    }

    private static boolean containsEntity(JavaType type, Set<JavaType> visited) {
        if (!visited.add(type)) {
            return false;
        }
        JavaClass rawType = type.toErasure();
        if (rawType.isAnnotatedWith(Entity.class)) {
            return true;
        }
        if (type instanceof JavaParameterizedType parameterizedType) {
            for (JavaType typeArgument : parameterizedType.getActualTypeArguments()) {
                if (containsEntity(typeArgument, visited)) {
                    return true;
                }
            }
        }
        return false;
    }
}
