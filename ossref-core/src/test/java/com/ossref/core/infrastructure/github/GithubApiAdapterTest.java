package com.ossref.core.infrastructure.github;

import com.ossref.core.infrastructure.github.dto.GithubTreeResponse.TreeNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GithubApiAdapter 정적 헬퍼 단위 테스트")
class GithubApiAdapterTest {

    @Nested
    @DisplayName("isMeaningfulTreeNode (트리 화이트리스트 필터)")
    class IsMeaningfulTreeNodeTest {

        @Test
        @DisplayName("디렉토리는 항상 포함된다")
        void directories_always_included() {
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("src", "tree"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("data", "tree"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("docker", "tree"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("bin", "tree"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("src/dispatch/auth", "tree"))).isTrue();
        }

        @Test
        @DisplayName("루트의 빌드/매니페스트 파일은 포함된다")
        void root_build_files_included() {
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("build.gradle", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("package.json", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("pyproject.toml", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("go.mod", "blob"))).isTrue();
        }

        @Test
        @DisplayName("루트의 운영/문서 잡파일은 제외된다")
        void root_noise_files_excluded() {
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("Dockerfile", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("LICENSE", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("README.md", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("MANIFEST.in", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("CHANGELOG.md", "blob"))).isFalse();
        }

        @Test
        @DisplayName("코드 디렉토리 안의 코드 확장자 파일은 포함된다")
        void source_files_in_code_dirs_included() {
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("src/dispatch/auth/service.py", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("src/main/java/com/foo/UserService.java", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("app/components/Header.tsx", "blob"))).isTrue();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("internal/handler/user.go", "blob"))).isTrue();
        }

        @Test
        @DisplayName("코드 디렉토리가 아닌 곳의 파일은 제외된다 (data/, bin/, docker/ 안의 잡파일)")
        void files_outside_code_dirs_excluded() {
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("data/sample-data.dump", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("data/update-example.sh", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("bin/run.py", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("docker/Dockerfile.api", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("docs/intro.md", "blob"))).isFalse();
        }

        private TreeNode node(String path, String type) {
            try {
                TreeNode n = new TreeNode();
                Field pf = TreeNode.class.getDeclaredField("path");
                Field tf = TreeNode.class.getDeclaredField("type");
                pf.setAccessible(true);
                tf.setAccessible(true);
                pf.set(n, path);
                tf.set(n, type);
                return n;
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Nested
    @DisplayName("containsIgnoredSegment (의존성·산출물 디렉토리 차단)")
    class IgnoredSegmentTest {

        @Test
        @DisplayName("어느 segment에든 ignored 디렉토리가 있으면 true")
        void detects_ignored_segment_anywhere() {
            assertThat(GithubApiAdapter.containsIgnoredSegment("node_modules/foo/bar.js")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("src/node_modules/inner.js")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("packages/web/dist/index.js")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("src/__pycache__/cache.pyc")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("vendor/github.com/foo/bar.go")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("target/classes/Foo.class")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("coverage/lcov.info")).isTrue();
            assertThat(GithubApiAdapter.containsIgnoredSegment("venv/lib/site-packages/foo.py")).isTrue();
        }

        @Test
        @DisplayName("정상 path는 false")
        void allows_normal_paths() {
            assertThat(GithubApiAdapter.containsIgnoredSegment("src/main/java/Foo.java")).isFalse();
            assertThat(GithubApiAdapter.containsIgnoredSegment("app/components/Header.tsx")).isFalse();
            assertThat(GithubApiAdapter.containsIgnoredSegment("internal/handler/user.go")).isFalse();
            assertThat(GithubApiAdapter.containsIgnoredSegment("README.md")).isFalse();
        }

        @Test
        @DisplayName("isMeaningfulTreeNode가 ignored 경로를 차단한다 (디렉토리든 파일이든)")
        void isMeaningfulTreeNode_blocks_ignored() {
            // ignored 디렉토리 자체
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("node_modules", "tree"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("target", "tree"))).isFalse();

            // ignored 안의 파일
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("node_modules/react/index.js", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("src/__pycache__/foo.cpython-311.pyc", "blob"))).isFalse();
            assertThat(GithubApiAdapter.isMeaningfulTreeNode(node("packages/web/dist/main.js", "blob"))).isFalse();
        }

        private com.ossref.core.infrastructure.github.dto.GithubTreeResponse.TreeNode node(String path, String type) {
            try {
                var n = new com.ossref.core.infrastructure.github.dto.GithubTreeResponse.TreeNode();
                var pf = n.getClass().getDeclaredField("path");
                var tf = n.getClass().getDeclaredField("type");
                pf.setAccessible(true);
                tf.setAccessible(true);
                pf.set(n, path);
                tf.set(n, type);
                return n;
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Nested
    @DisplayName("joinPathsWithLimit")
    class JoinPathsWithLimitTest {

        @Test
        @DisplayName("null 또는 빈 리스트는 null 반환")
        void null_or_empty() {
            assertThat(GithubApiAdapter.joinPathsWithLimit(null, 100)).isNull();
            assertThat(GithubApiAdapter.joinPathsWithLimit(List.of(), 100)).isNull();
        }

        @Test
        @DisplayName("max 이하 길이는 그대로 join")
        void within_limit_returns_full_join() {
            List<String> paths = List.of("a", "b", "c");
            String result = GithubApiAdapter.joinPathsWithLimit(paths, 100);
            assertThat(result).isEqualTo("a|b|c");
        }

        @Test
        @DisplayName("max 초과 시 가운데에 |...| 삽입")
        void exceeds_limit_inserts_ellipsis() {
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                paths.add("path/segment/file" + i + ".java");
            }
            String result = GithubApiAdapter.joinPathsWithLimit(paths, 200);

            assertThat(result).contains("|...|");
            assertThat(result.length()).isLessThanOrEqualTo(200);
        }

        @Test
        @DisplayName("양쪽 끝의 path는 절대 잘리지 않고 온전히 보존된다")
        void both_ends_preserved_intact() {
            List<String> paths = new ArrayList<>();
            paths.add("FIRST_PATH_PRESERVED.txt");
            for (int i = 0; i < 100; i++) {
                paths.add("middle/junk/file" + i + ".java");
            }
            paths.add("LAST_PATH_PRESERVED.txt");

            String result = GithubApiAdapter.joinPathsWithLimit(paths, 300);

            assertThat(result).startsWith("FIRST_PATH_PRESERVED.txt");
            assertThat(result).endsWith("LAST_PATH_PRESERVED.txt");
            assertThat(result).contains("|...|");
        }

        @Test
        @DisplayName("결과 문자열은 maxLength를 절대 초과하지 않는다")
        void result_never_exceeds_max_length() {
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                paths.add("very/deep/nested/structure/of/the/repository/file" + i + ".extension");
            }

            for (int max : new int[]{50, 100, 500, 1000, 1900}) {
                String result = GithubApiAdapter.joinPathsWithLimit(paths, max);
                assertThat(result.length())
                        .as("max=%d 일 때 결과 길이", max)
                        .isLessThanOrEqualTo(max);
            }
        }

        @Test
        @DisplayName("운영 디폴트 (TREE_MAX_LENGTH) 한도를 초과하지 않고 양 끝 path 보존")
        void operates_with_default_max_length() {
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < 2000; i++) {
                paths.add("src/main/java/com/example/feature" + i + "/Service.java");
            }

            String result = GithubApiAdapter.joinPathsWithLimit(paths, GithubApiAdapter.TREE_MAX_LENGTH);

            assertThat(result.length()).isLessThanOrEqualTo(GithubApiAdapter.TREE_MAX_LENGTH);
            assertThat(result).contains("|...|");
            assertThat(result).startsWith("src/main/java/com/example/feature0/Service.java");
        }
    }
}
