package com.ossref.api;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestController;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

@DisplayName("ossref-api 모듈 아키텍처 규칙")
class ArchitectureTest {

    private static JavaClasses apiAndCoreClasses;

    @BeforeAll
    static void setup() {
        apiAndCoreClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.ossref.api", "com.ossref.core");
    }

    @Nested
    @DisplayName("외부 모듈 의존성 규칙")
    class CrossModuleDependencyTest {

        @Test
        @DisplayName("ossref-api의 어떤 클래스도 ossref-core.infrastructure에 직접 의존하지 않는다 (Port를 통해서만)")
        void api_should_not_depend_on_core_infrastructure() {
            noClasses()
                    .that().resideInAPackage("com.ossref.api..")
                    .should().dependOnClassesThat().resideInAPackage("com.ossref.core.infrastructure..")
                    .check(apiAndCoreClasses);
        }
    }

    @Nested
    @DisplayName("api 모듈 내부 레이어 규칙")
    class InternalLayerTest {

        @Test
        @DisplayName("계층 의존 방향: dto/config ← controller (controller만 dto/config 사용)")
        void layered_architecture_within_api() {
            layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .layer("Controller").definedBy("com.ossref.api.controller..")
                    .layer("Dto").definedBy("com.ossref.api.dto..")
                    .layer("Config").definedBy("com.ossref.api.config..")
                    .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
                    .whereLayer("Dto").mayOnlyBeAccessedByLayers("Controller", "Config")
                    .check(apiAndCoreClasses);
        }

        @Test
        @DisplayName("dto는 다른 dto를 제외한 api 패키지(controller/config)에 의존하지 않는다")
        void dto_should_not_depend_on_controller_or_config() {
            noClasses()
                    .that().resideInAPackage("com.ossref.api.dto..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.ossref.api.controller..",
                            "com.ossref.api.config..")
                    .check(apiAndCoreClasses);
        }
    }

    @Nested
    @DisplayName("어노테이션 위치 규칙")
    class AnnotationLocationTest {

        @Test
        @DisplayName("@RestController는 controller 패키지에만 위치한다")
        void rest_controllers_should_reside_in_controller_package() {
            classes()
                    .that().areAnnotatedWith(RestController.class)
                    .should().resideInAPackage("com.ossref.api.controller..")
                    .check(apiAndCoreClasses);
        }

        @Test
        @DisplayName("Controller 클래스는 controller 패키지에 위치한다")
        void controller_classes_should_reside_in_controller_package() {
            classes()
                    .that().haveSimpleNameEndingWith("Controller")
                    .should().resideInAPackage("com.ossref.api.controller..")
                    .check(apiAndCoreClasses);
        }
    }
}
