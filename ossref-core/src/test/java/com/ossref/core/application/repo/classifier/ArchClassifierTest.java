package com.ossref.core.application.repo.classifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ArchClassifier 단위 테스트")
class ArchClassifierTest {

    private final ArchClassifier classifier = new ArchClassifier();

    @Test
    @DisplayName("adapter/in/ + adapter/out/이 있으면 hexagonal")
    void hexagonal() {
        List<String> tree = List.of(
                "src/main/java/account/adapter/in/web/Controller.java",
                "src/main/java/account/adapter/out/persistence/Adapter.java",
                "src/main/java/account/application/service/Service.java"
        );
        assertThat(classifier.classify(tree)).isEqualTo("hexagonal");
    }

    @Test
    @DisplayName("usecase/ + entity/가 있으면 clean")
    void clean() {
        List<String> tree = List.of(
                "src/usecase/CreateOrder.java",
                "src/entity/Order.java"
        );
        assertThat(classifier.classify(tree)).isEqualTo("clean");
    }

    @Test
    @DisplayName("controller/ + service/ + repository/가 있으면 layered")
    void layered() {
        List<String> tree = List.of(
                "src/main/java/com/foo/controller/UserController.java",
                "src/main/java/com/foo/service/UserService.java",
                "src/main/java/com/foo/repository/UserRepository.java"
        );
        assertThat(classifier.classify(tree)).isEqualTo("layered");
    }

    @Test
    @DisplayName("features/<name>/ui|api|model 패턴은 feature-sliced")
    void feature_sliced() {
        List<String> tree = List.of(
                "src/features/auth/ui/LoginForm.tsx",
                "src/features/auth/api/login.ts",
                "src/features/cart/model/store.ts"
        );
        assertThat(classifier.classify(tree)).isEqualTo("feature-sliced");
    }

    @Test
    @DisplayName("매칭되는 패턴이 없으면 unknown")
    void unknown() {
        List<String> tree = List.of("src/index.ts", "README.md");
        assertThat(classifier.classify(tree)).isEqualTo("unknown");
    }

    @Test
    @DisplayName("같은 부모 디렉토리에 service/models/views가 반복되면 modular (Netflix/dispatch 패턴)")
    void modular_python_dispatch_pattern() {
        List<String> tree = List.of(
                "src/dispatch/auth/",
                "src/dispatch/auth/service.py",
                "src/dispatch/auth/models.py",
                "src/dispatch/auth/views.py",
                "src/dispatch/case/",
                "src/dispatch/case/service.py",
                "src/dispatch/case/models.py",
                "src/dispatch/case/views.py",
                "src/dispatch/incident/",
                "src/dispatch/incident/service.py",
                "src/dispatch/incident/models.py"
        );
        assertThat(classifier.classify(tree)).isEqualTo("modular");
    }

    @Test
    @DisplayName("modular 후보지만 모듈 부모 디렉토리가 임계값(3) 미만이면 unknown")
    void below_modular_threshold_falls_back_to_unknown() {
        List<String> tree = List.of(
                "src/foo/",
                "src/foo/service.py",
                "src/bar/",
                "src/bar/service.py"
        );
        assertThat(classifier.classify(tree)).isEqualTo("unknown");
    }

    @Test
    @DisplayName("layered 패턴이 있으면 modular보다 layered가 우선")
    void layered_takes_precedence_over_modular() {
        List<String> tree = List.of(
                "src/main/java/com/foo/controller/",
                "src/main/java/com/foo/controller/UserController.java",
                "src/main/java/com/foo/service/",
                "src/main/java/com/foo/service/UserService.java",
                "src/main/java/com/foo/repository/",
                "src/main/java/com/foo/repository/UserRepository.java",
                "src/main/python/auth/service.py",
                "src/main/python/auth/models.py",
                "src/main/python/case/service.py",
                "src/main/python/case/models.py",
                "src/main/python/incident/service.py"
        );
        assertThat(classifier.classify(tree)).isEqualTo("layered");
    }
}
