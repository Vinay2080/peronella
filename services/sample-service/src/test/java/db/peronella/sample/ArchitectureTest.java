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

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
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
import java.util.HashSet;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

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
