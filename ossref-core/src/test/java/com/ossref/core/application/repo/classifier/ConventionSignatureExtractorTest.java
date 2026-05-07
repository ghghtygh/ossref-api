package com.ossref.core.application.repo.classifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ConventionSignatureExtractor 단위 테스트")
class ConventionSignatureExtractorTest {

    private final ConventionSignatureExtractor extractor = new ConventionSignatureExtractor();

    @Nested
    @DisplayName("BuildTool 감지")
    class BuildToolTest {

        @Test
        @DisplayName("build.gradle 또는 settings.gradle이 있으면 GRADLE")
        void detect_gradle() {
            assertThat(extractor.extract(List.of("build.gradle", "src/main/")).buildTool())
                    .isEqualTo(ConventionSignature.BuildTool.GRADLE);
        }

        @Test
        @DisplayName("pom.xml이 있으면 MAVEN")
        void detect_maven() {
            assertThat(extractor.extract(List.of("pom.xml", "src/")).buildTool())
                    .isEqualTo(ConventionSignature.BuildTool.MAVEN);
        }

        @Test
        @DisplayName("pnpm-lock.yaml이 있으면 PNPM")
        void detect_pnpm() {
            assertThat(extractor.extract(List.of("pnpm-lock.yaml", "package.json")).buildTool())
                    .isEqualTo(ConventionSignature.BuildTool.PNPM);
        }

        @Test
        @DisplayName("go.mod이 있으면 GO_MODULES")
        void detect_go() {
            assertThat(extractor.extract(List.of("go.mod", "main.go")).buildTool())
                    .isEqualTo(ConventionSignature.BuildTool.GO_MODULES);
        }
    }

    @Nested
    @DisplayName("TestConvention 감지")
    class TestConventionTest {

        @Test
        @DisplayName("__tests__/ 디렉토리는 TESTS_FOLDER")
        void tests_folder() {
            assertThat(extractor.extract(List.of("src/__tests__/foo.test.ts")).testConvention())
                    .isEqualTo(ConventionSignature.TestConvention.TESTS_FOLDER);
        }

        @Test
        @DisplayName("src/test/ 디렉토리는 TEST_DIRECTORY")
        void test_directory() {
            assertThat(extractor.extract(List.of("src/test/java/FooTest.java")).testConvention())
                    .isEqualTo(ConventionSignature.TestConvention.TEST_DIRECTORY);
        }

        @Test
        @DisplayName("*_test.go는 SAME_DIRECTORY")
        void same_directory_go() {
            assertThat(extractor.extract(List.of("foo_test.go")).testConvention())
                    .isEqualTo(ConventionSignature.TestConvention.SAME_DIRECTORY);
        }

        @Test
        @DisplayName("*.spec.ts는 SPEC_SUFFIX")
        void spec_suffix() {
            assertThat(extractor.extract(List.of("src/foo.spec.ts")).testConvention())
                    .isEqualTo(ConventionSignature.TestConvention.SPEC_SUFFIX);
        }
    }

    @Test
    @DisplayName("CI 도구와 스타일 도구를 모두 식별한다")
    void ci_and_style_tools() {
        ConventionSignature sig = extractor.extract(List.of(
                ".github/workflows/ci.yml",
                ".eslintrc.json",
                ".prettierrc",
                "src/index.ts"
        ));

        assertThat(sig.ciTools()).containsExactly("github-actions");
        assertThat(sig.styleTools()).contains("eslint", "prettier");
    }

    @Test
    @DisplayName("CONTRIBUTING.md와 ADR 폴더 존재 여부 식별")
    void contributing_and_adr() {
        ConventionSignature sig = extractor.extract(List.of(
                "CONTRIBUTING.md",
                "docs/adr/0001-record-decisions.md",
                "src/main.kt"
        ));

        assertThat(sig.hasContributingDoc()).isTrue();
        assertThat(sig.hasAdrFolder()).isTrue();
    }

    @Test
    @DisplayName("빈 트리는 모두 UNKNOWN/빈 값을 반환한다")
    void empty_tree() {
        ConventionSignature sig = extractor.extract(List.of());

        assertThat(sig.buildTool()).isEqualTo(ConventionSignature.BuildTool.UNKNOWN);
        assertThat(sig.testConvention()).isEqualTo(ConventionSignature.TestConvention.UNKNOWN);
        assertThat(sig.ciTools()).isEmpty();
        assertThat(sig.styleTools()).isEmpty();
    }
}
