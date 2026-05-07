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
import org.junit.jupiter.api.Nested;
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
import static org.mockito.Mockito.times;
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

    @Nested
    @DisplayName("submit (생성/upsert)")
    class SubmitTest {

        @Test
        @DisplayName("자동 분류로 fw/arch가 결정된다")
        void auto_classifies_fw_and_arch() {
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

            Repo result = service.submit(SubmitRepoCommand.auto(
                    "https://github.com/spring-projects/spring-petclinic", null));

            assertThat(result.getFw()).isEqualTo("spring");
            assertThat(result.getArch()).isEqualTo("layered");
            assertThat(result.getArchDescription()).contains("layered 구조", "gradle", "github-actions");
        }

        @Test
        @DisplayName("명시적 fw/arch가 주어지면 자동 분류 결과를 무시하고 명시값을 사용한다")
        void explicit_fw_arch_overrides_auto() {
            when(githubPort.getRepositoryInfo(anyString(), anyString()))
                    .thenReturn(Optional.of(stubInfo("desc")));
            when(githubPort.fetchTreePaths(anyString(), anyString()))
                    .thenReturn(List.of("build.gradle",
                            "src/main/java/com/foo/controller/X.java",
                            "src/main/java/com/foo/service/X.java",
                            "src/main/java/com/foo/repository/X.java"));
            when(githubPort.fetchFileContent(anyString(), anyString(), eq("build.gradle")))
                    .thenReturn(Optional.of("spring-boot-starter"));
            when(repoRepository.findByOwnerAndName(anyString(), anyString())).thenReturn(Optional.empty());
            when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

            Repo result = service.submit(new SubmitRepoCommand(
                    "https://github.com/foo/bar",
                    null,
                    "quarkus",          // 자동(spring) 무시
                    "hexagonal",         // 자동(layered) 무시
                    "수동 작성한 인사이트"
            ));

            assertThat(result.getFw()).isEqualTo("quarkus");
            assertThat(result.getArch()).isEqualTo("hexagonal");
            assertThat(result.getArchDescription()).isEqualTo("수동 작성한 인사이트");
        }

        @Test
        @DisplayName("archDescription 우선순위: 명시값 > note > 자동 생성")
        void archDescription_priority() {
            when(githubPort.getRepositoryInfo(anyString(), anyString()))
                    .thenReturn(Optional.of(stubInfo("desc")));
            when(githubPort.fetchTreePaths(anyString(), anyString())).thenReturn(List.of("src/main.go"));
            when(repoRepository.findByOwnerAndName(anyString(), anyString())).thenReturn(Optional.empty());
            when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

            Repo r1 = service.submit(new SubmitRepoCommand("https://github.com/a/b", "메모", null, null, "명시 설명"));
            assertThat(r1.getArchDescription()).isEqualTo("명시 설명");

            Repo r2 = service.submit(new SubmitRepoCommand("https://github.com/a/b", "메모만 있음", null, null, null));
            assertThat(r2.getArchDescription()).isEqualTo("메모만 있음");

            Repo r3 = service.submit(SubmitRepoCommand.auto("https://github.com/a/b", null));
            assertThat(r3.getArchDescription()).contains("미분류", "빌드");
        }

        @Test
        @DisplayName("이미 등록된 (owner, name)이면 update만 수행한다")
        void existing_repo_is_updated() {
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

            Repo result = service.submit(SubmitRepoCommand.auto("https://github.com/foo/bar", null));

            assertThat(result).isSameAs(existing);
            assertThat(result.getFw()).isEqualTo("spring");
        }

        @Test
        @DisplayName("GitHub URL이 아니면 IllegalArgumentException")
        void invalid_url_throws() {
            assertThatThrownBy(() -> service.submit(SubmitRepoCommand.auto("https://gitlab.com/foo/bar", null)))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(repoRepository, never()).save(any());
        }

        @Test
        @DisplayName("GitHub에서 정보 조회 실패 시 IllegalStateException")
        void github_lookup_failure_throws() {
            when(githubPort.getRepositoryInfo(eq("foo"), eq("bar"))).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.submit(SubmitRepoCommand.auto("https://github.com/foo/bar", null)))
                    .isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("update (PATCH)")
    class UpdateTest {

        @Test
        @DisplayName("주어진 필드만 갱신한다")
        void updates_only_given_fields() {
            Repo existing = Repo.builder()
                    .owner("foo").name("bar").url("https://github.com/foo/bar")
                    .fw("spring").arch("layered").lang("Java")
                    .desc("기존 설명").archDescription("기존 archDescription")
                    .build();
            when(repoRepository.findById(7L)).thenReturn(Optional.of(existing));
            when(repoRepository.save(any(Repo.class))).thenAnswer(inv -> inv.getArgument(0));

            Repo result = service.update(7L, new UpdateRepoCommand("quarkus", "hexagonal", null, null));

            assertThat(result.getFw()).isEqualTo("quarkus");
            assertThat(result.getArch()).isEqualTo("hexagonal");
            assertThat(result.getArchDescription()).isEqualTo("기존 archDescription");
            assertThat(result.getDesc()).isEqualTo("기존 설명");
        }

        @Test
        @DisplayName("id가 없으면 IllegalArgumentException")
        void unknown_id_throws() {
            when(repoRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.update(999L, new UpdateRepoCommand("a", "b", null, null)))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(repoRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("delete")
    class DeleteTest {

        @Test
        @DisplayName("정상 삭제")
        void deletes() {
            Repo existing = Repo.builder().owner("foo").name("bar").url("u").fw("a").arch("b").lang("Java").build();
            when(repoRepository.findById(7L)).thenReturn(Optional.of(existing));

            service.delete(7L);

            verify(repoRepository, times(1)).deleteById(7L);
        }

        @Test
        @DisplayName("id가 없으면 IllegalArgumentException, deleteById 미호출")
        void unknown_id_throws() {
            when(repoRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.delete(999L))
                    .isInstanceOf(IllegalArgumentException.class);
            verify(repoRepository, never()).deleteById(any());
        }
    }

    private GithubRepoInfo stubInfo(String description) {
        return new GithubRepoInfo(
                description, "1.2k", "300", "Java",
                "1주 전", "src/", "# Repo", "spring,boot",
                "Apache-2.0", 12
        );
    }
}
