package com.ossref.core.application.repo.classifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("FrameworkClassifier 단위 테스트")
class FrameworkClassifierTest {

    private final FrameworkClassifier classifier = new FrameworkClassifier();

    @Test
    @DisplayName("build.gradle에 spring-boot-starter가 있으면 spring")
    void detect_spring() {
        String gradle = """
                dependencies {
                    implementation 'org.springframework.boot:spring-boot-starter-web'
                }
                """;
        assertThat(classifier.classify(List.of(gradle))).isEqualTo("spring");
    }

    @Test
    @DisplayName("package.json에 @nestjs/core가 있으면 nestjs")
    void detect_nestjs() {
        String pkg = """
                { "dependencies": { "@nestjs/core": "^10.0.0" } }
                """;
        assertThat(classifier.classify(List.of(pkg))).isEqualTo("nestjs");
    }

    @Test
    @DisplayName("package.json에 next가 있으면 nextjs")
    void detect_nextjs() {
        String pkg = """
                { "dependencies": { "next": "^14.0.0", "react": "^18" } }
                """;
        assertThat(classifier.classify(List.of(pkg))).isEqualTo("nextjs");
    }

    @Test
    @DisplayName("requirements.txt에 fastapi가 있으면 fastapi")
    void detect_fastapi() {
        assertThat(classifier.classify(List.of("fastapi==0.100.0\nuvicorn"))).isEqualTo("fastapi");
    }

    @Test
    @DisplayName("go.mod에 gin이 있으면 gin")
    void detect_gin() {
        String gomod = """
                module example
                go 1.21
                require github.com/gin-gonic/gin v1.9.0
                """;
        assertThat(classifier.classify(List.of(gomod))).isEqualTo("gin");
    }

    @Test
    @DisplayName("매칭되지 않으면 unknown")
    void unknown() {
        assertThat(classifier.classify(List.of("그냥 텍스트"))).isEqualTo("unknown");
        assertThat(classifier.classify(List.of())).isEqualTo("unknown");
    }
}
