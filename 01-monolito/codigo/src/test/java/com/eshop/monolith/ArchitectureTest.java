package com.eshop.monolith;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.enofex.taikai.Taikai;
import com.enofex.taikai.java.ImportsConfigurer;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaPackage;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import java.util.List;
import org.junit.jupiter.api.Test;

@AnalyzeClasses(packages = "com.eshop.monolith", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsIsolated = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat(JavaClass.Predicates.resideInAnyPackage(
                            "..application..",
                            "..infrastructure..",
                            "..api..",
                            "org.springframework..",
                            "jakarta.persistence..",
                            "lombok..")
                    .and(DescribedPredicate.not(JavaClass.Predicates.resideInAPackage("org.springframework.modulith.."))))
            .because("el dominio solo conoce las anotaciones de limites de Modulith (@NamedInterface)");

    @ArchTest
    static final ArchRule applicationOnlyDependsOnDomain = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..api..");

    @ArchTest
    static final ArchRule viewsDoNotReceiveDomainModel = noClasses()
            .that()
            .resideInAPackage("..api.web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..domain.model..")
            .because("las vistas reciben DTOs de api.response, no objetos de dominio");

    @ArchTest
    static final ArchRule entitiesLiveInInfrastructure = noClasses()
            .that()
            .areAnnotatedWith("jakarta.persistence.Entity")
            .should()
            .resideOutsideOfPackage("..infrastructure.persistence..");

    @ArchTest
    static final ArchRule restControllersLiveInApi = classes()
            .that()
            .areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .should()
            .resideInAPackage("..api..");

    // RestTemplate quedo deprecado en Spring Framework 7.1: los clientes HTTP salientes usan interfaces
    // @HttpExchange sobre el RestClient del httpclient-spring-boot-starter. Ver ADR-006.
    @ArchTest
    static final ArchRule noRestTemplate = noClasses()
            .should()
            .dependOnClassesThat()
            .haveNameMatching("org\\.springframework\\..*RestTemplate(Builder|Customizer)?")
            .because("RestTemplate esta deprecado: usar @HttpExchange sobre RestClient (ADR-006)");

    @ArchTest
    static final ArchRule noFieldInjection = GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule noStandardStreams = GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule noGenericExceptions = GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @Test
    void nullMarked_whenInspectingDomainAndApplication_thenEveryPackageIsMarked() {
        List<String> unmarked = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.eshop.monolith")
                .stream()
                .filter(type -> type.getPackageName().matches(".*\\.(domain|application)(\\..*)?"))
                .map(JavaClass::getPackage)
                .distinct()
                .filter(pkg -> pkg.tryGetPackageInfo()
                        .map(info -> !info.isAnnotatedWith("org.jspecify.annotations.NullMarked"))
                        .orElse(true))
                .map(JavaPackage::getName)
                .sorted()
                .toList();
        org.assertj.core.api.Assertions.assertThat(unmarked)
                .as("paquetes sin @NullMarked en package-info.java")
                .isEmpty();
    }

    /** Un modulo solo se usa desde afuera por su modelo de dominio y sus puertos de entrada (las interfaces con nombre). */
    @Test
    void modules_whenUsingEachOther_thenOnlyThroughDomainModelAndInboundPorts() {
        var classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.eshop.monolith");
        var modules = classes.stream()
                .map(JavaClass::getPackageName)
                .filter(name -> name.startsWith("com.eshop.monolith."))
                .map(name -> name.substring("com.eshop.monolith.".length()).split("\\.")[0])
                .filter(name -> !name.equals("shared"))
                .distinct()
                .toList();
        org.assertj.core.api.Assertions.assertThat(modules).isNotEmpty();
        for (String module : modules) {
            var prefix = "com.eshop.monolith." + module;
            noClasses()
                    .that()
                    .resideOutsideOfPackage(prefix + "..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            prefix + ".infrastructure..",
                            prefix + ".api..",
                            prefix + ".application..",
                            prefix + ".domain.port.out..",
                            prefix + ".domain.exception..")
                    .because("el modulo '" + module + "' solo expone domain.model y domain.port.in")
                    .check(classes);
        }
    }

    @Test
    void taikai_whenCheckingConventions_thenAllPass() {
        Taikai.builder()
                .namespace("com.eshop.monolith")
                // HttpSecurity.build() declara throws Exception: no se puede evitar en la config de seguridad.
                .excludeClasses("com.eshop.monolith.identity.infrastructure.config.JwtSecurityConfig")
                // HttpSecurity.build() declara throws Exception: no se puede evitar en la config de seguridad.
                .excludeClasses("com.eshop.monolith.identity.infrastructure.config.OpenSecurityConfig")
                .java(java -> java.noUsageOfDeprecatedAPIs()
                        .methodsShouldNotDeclareGenericExceptions()
                        .utilityClassesShouldBeFinalAndHavePrivateConstructor()
                        .imports(ImportsConfigurer::shouldHaveNoCycles)
                        .naming(naming -> naming.constantsShouldFollowConventions()
                                .interfacesShouldNotHavePrefixI()))
                .test(test -> test.junit(junit -> junit.classesShouldBePackagePrivate(
                        JavaClass.Predicates.simpleNameEndingWith("Test")
                                .or(JavaClass.Predicates.simpleNameEndingWith("Tests")))
                        .classesShouldNotBeAnnotatedWithDisabled()
                        .methodsShouldNotBeAnnotatedWithDisabled()))
                .spring(spring -> spring.noAutowiredFields()
                        .boot(boot -> boot.applicationClassShouldResideInPackage("com.eshop.monolith"))
                        .configurations(config -> config.namesShouldMatch(".+(Config|Guard)"))
                        .controllers(controllers -> controllers.namesShouldEndWithController()
                                .shouldNotDependOnOtherControllers())
                        .repositories(repositories -> repositories.shouldNotDependOnServices()))
                .build()
                .checkAll();
    }
}
