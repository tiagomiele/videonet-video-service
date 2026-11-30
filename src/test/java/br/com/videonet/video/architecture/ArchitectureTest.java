package br.com.videonet.video.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.library.Architectures;
import org.junit.jupiter.api.Test;

/**
 * Valida a Clean Architecture (4 anéis):
 *
 * <pre>
 *   infrastructure (config, composition root)
 *       → adapter (web, persistence, messaging, integrações)
 *       → usecase (casos de uso + gateways)
 *       → domain (entidades, value objects, enums)
 *   domain e usecase são puros (sem Spring/JPA/Servlet)
 * </pre>
 */
class ArchitectureTest {

  private static final String BASE = "br.com.videonet.video";
  private static final JavaClasses CLASSES =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages(BASE);

  @Test
  void cleanArchitecture4CamadasRespeitaDependencias() {
    Architectures.layeredArchitecture()
        .consideringOnlyDependenciesInLayers()
        .layer("infrastructure")
        .definedBy(BASE + ".infrastructure..")
        .layer("adapter")
        .definedBy(BASE + ".adapter..")
        .layer("usecase")
        .definedBy(BASE + ".usecase..")
        .layer("domain")
        .definedBy(BASE + ".domain..")
        .whereLayer("infrastructure")
        .mayNotBeAccessedByAnyLayer()
        .whereLayer("adapter")
        .mayOnlyBeAccessedByLayers("infrastructure")
        .whereLayer("usecase")
        .mayOnlyBeAccessedByLayers("adapter", "infrastructure")
        .whereLayer("domain")
        .mayOnlyBeAccessedByLayers("usecase", "adapter", "infrastructure")
        .allowEmptyShould(true)
        .check(CLASSES);
  }

  @Test
  void dominioEUsecaseNaoDependemDeFrameworks() {
    noClasses()
        .that()
        .resideInAnyPackage(BASE + ".domain..", BASE + ".usecase..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(
            "org.springframework..",
            "jakarta.persistence..",
            "org.hibernate..",
            "jakarta.servlet..")
        .allowEmptyShould(true)
        .check(CLASSES);
  }

  @Test
  void dominioNaoDependeDosOutrosAneis() {
    noClasses()
        .that()
        .resideInAPackage(BASE + ".domain..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(BASE + ".usecase..", BASE + ".adapter..", BASE + ".infrastructure..")
        .allowEmptyShould(true)
        .check(CLASSES);
  }

  @Test
  void adapterNaoDependeDeInfrastructure() {
    noClasses()
        .that()
        .resideInAPackage(BASE + ".adapter..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage(BASE + ".infrastructure..")
        .allowEmptyShould(true)
        .check(CLASSES);
  }
}
