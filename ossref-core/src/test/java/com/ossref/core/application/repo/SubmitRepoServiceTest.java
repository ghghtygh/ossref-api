package com.ossref.core.application.repo;

import com.ossref.core.application.repo.classifier.ArchClassifier;
import com.ossref.core.application.repo.classifier.ConventionSignatureExtractor;
import com.ossref.core.application.repo.classifier.FrameworkClassifier;
import com.ossref.core.domain.repo.GithubPort;
import com.ossref.core.domain.repo.GithubPort.GithubRepoInfo;
import com.ossref.core.domain.repo.Repo;
import com.ossref.core.domain.repo.RepoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SubmitRepoService 단위 테스트")
class SubmitRepoServiceTest {

    @Mock
    private GithubPort githubPort;
    @Mock
    private RepoRepository repoRepository;

    private SubmitRepoService service;

    @BeforeEach
    void setUp() {
        service = new SubmitRepoService(
                githubPort,
                repoRepository,
                new ConventionSignatureExtractor(),
                new FrameworkClassifier(),
                new ArchClassifier()
        );
    }

    @Test
    @DisplayName("올바른 GitHub URL이면 메타·트리·빌드파일을 수집해 fw/arch를 분류하고 INSERT한다")
    void submit_inserts_with_classification() {
        when(githubPort.getRepositoryInfo("spring-projects", "spring-petclinic"))
                .thenReturn(Optional.of(stubInfo("Spring 공식 레퍼런스 앱")));
        when(githubPort.fetchTreePaths("spring-projects", "spring-petclinic"))
                .thenReturn(List.of(
                        "build.gradle",
                        "src/main/java/com/foo/controller/Controller.java",
                        "src/main/java/com/foo/service/Service.java",
                        "src/main/java/com/foo/repository/Repository.java",
                        "src/test/java/FooTest.java",
                        ".github/workflows/ci.yml"
                ));
        when(githubPort.fetchFileContent("spring-projects", "spring-petclinic", "build.gradle"))
                .thenReturn(Optional.of("implementation 'org.springframework.boot:spring-boot-starter-web'"));
        when(repoRepository.findByOwnerAndName("spring-projects", "spring-petclinic"))
                .thenReturn(Optional.empty());
        when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

        Repo result = service.submit("https://github.com/spring-projects/spring-petclinic", null);

        assertThat(result.getOwner()).isEqualTo("spring-projects");
        assertThat(result.getName()).isEqualTo("spring-petclinic");
        assertThat(result.getFw()).isEqualTo("spring");
        assertThat(result.getArch()).isEqualTo("layered");
        assertThat(result.getArchDescription())
                .contains("layered 구조", "gradle", "github-actions");
    }

    @Test
    @DisplayName("note가 주어지면 archDescription에 note가 우선 사용된다")
    void note_overrides_auto_archDescription() {
        when(githubPort.getRepositoryInfo(anyString(), anyString()))
                .thenReturn(Optional.of(stubInfo("desc")));
        when(githubPort.fetchTreePaths(anyString(), anyString()))
                .thenReturn(List.of("src/main.go"));
        when(repoRepository.findByOwnerAndName(anyString(), anyString())).thenReturn(Optional.empty());
        when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

        Repo result = service.submit(
                "https://github.com/foo/bar",
                "이 레포는 Spring AOT + virtual thread 활용 좋은 예시"
        );

        assertThat(result.getArchDescription())
                .isEqualTo("이 레포는 Spring AOT + virtual thread 활용 좋은 예시");
    }

    @Test
    @DisplayName("이미 등록된 (owner, name)이면 update만 수행한다")
    void existing_repo_is_updated_not_inserted() {
        Repo existing = Repo.builder()
                .owner("foo").name("bar").url("https://github.com/foo/bar")
                .fw("unknown").arch("unknown").lang("Java")
                .build();
        when(githubPort.getRepositoryInfo("foo", "bar"))
                .thenReturn(Optional.of(stubInfo("새 description")));
        when(githubPort.fetchTreePaths("foo", "bar")).thenReturn(List.of("pom.xml"));
        when(githubPort.fetchFileContent("foo", "bar", "pom.xml"))
                .thenReturn(Optional.of("<dependency>org.springframework.boot</dependency>"));
        when(repoRepository.findByOwnerAndName("foo", "bar")).thenReturn(Optional.of(existing));
        when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

        Repo result = service.submit("https://github.com/foo/bar", null);

        assertThat(result).isSameAs(existing);
        assertThat(result.getFw()).isEqualTo("spring");
        ArgumentCaptor<Repo> captor = ArgumentCaptor.forClass(Repo.class);
        verify(repoRepository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing);
    }

    @Test
    @DisplayName("GitHub URL이 아니면 IllegalArgumentException")
    void invalid_url_throws() {
        assertThatThrownBy(() -> service.submit("https://gitlab.com/foo/bar", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("올바른 GitHub URL");
        verify(repoRepository, never()).save(any());
    }

    @Test
    @DisplayName("GitHub에서 정보 조회 실패 시 IllegalStateException")
    void github_lookup_failure_throws() {
        when(githubPort.getRepositoryInfo(eq("foo"), eq("bar"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit("https://github.com/foo/bar", null))
                .isInstanceOf(IllegalStateException.class);
        verify(repoRepository, never()).save(any());
    }

    private GithubRepoInfo stubInfo(String description) {
        return new GithubRepoInfo(
                description, "1.2k", "300", "Java",
                "1주 전", "src/", "# Repo", "spring,boot",
                "Apache-2.0", 12
        );
    }
}
