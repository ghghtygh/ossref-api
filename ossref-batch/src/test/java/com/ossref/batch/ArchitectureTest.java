package com.ossref.batch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

@DisplayName("ossref-batch 모듈 아키텍처 규칙")
class ArchitectureTest {

    private static JavaClasses batchAndCoreClasses;

    @BeforeAll
    static void setup() {
        batchAndCoreClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.ossref.batch", "com.ossref.core");
    }

    @Nested
    @DisplayName("외부 모듈 의존성 규칙")
    class CrossModuleDependencyTest {

        @Test
        @DisplayName("ossref-batch의 어떤 클래스도 ossref-core.infrastructure에 직접 의존하지 않는다")
        void batch_should_not_depend_on_core_infrastructure() {
            noClasses()
                    .that().resideInAPackage("com.ossref.batch..")
                    .should().dependOnClassesThat().resideInAPackage("com.ossref.core.infrastructure..")
                    .check(batchAndCoreClasses);
        }
    }

    @Nested
    @DisplayName("batch 모듈 내부 레이어 규칙")
    class InternalLayerTest {

        @Test
        @DisplayName("계층 의존 방향: job/config ← runner (runner는 job/config을 사용, 역방향 금지)")
        void layered_architecture_within_batch() {
            layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .layer("Runner").definedBy("com.ossref.batch.runner..")
                    .layer("Job").definedBy("com.ossref.batch.job..")
                    .layer("Config").definedBy("com.ossref.batch.config..")
                    .whereLayer("Runner").mayNotBeAccessedByAnyLayer()
                    .whereLayer("Job").mayOnlyBeAccessedByLayers("Runner")
                    .whereLayer("Config").mayOnlyBeAccessedByLayers("Runner", "Job")
                    .check(batchAndCoreClasses);
        }

        @Test
        @DisplayName("job 패키지는 runner 패키지를 의존하지 않는다")
        void job_should_not_depend_on_runner() {
            noClasses()
                    .that().resideInAPackage("com.ossref.batch.job..")
                    .should().dependOnClassesThat().resideInAPackage("com.ossref.batch.runner..")
                    .check(batchAndCoreClasses);
        }
    }

    @Nested
    @DisplayName("Job 빈은 job 패키지에 위치한다")
    class JobLocationTest {

        @Test
        @DisplayName("Job 또는 JobConfig 클래스는 job 패키지에만 위치한다")
        void job_classes_should_reside_in_job_package() {
            classes()
                    .that().haveSimpleNameEndingWith("JobConfig")
                    .should().resideInAPackage("com.ossref.batch.job..")
                    .check(batchAndCoreClasses);
        }
    }
}
