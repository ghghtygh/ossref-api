package com.ossref.core.infrastructure.github;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GithubApiAdapter 정적 헬퍼 단위 테스트")
class GithubApiAdapterTest {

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
        @DisplayName("운영 디폴트 (TREE_MAX_LENGTH=1900) 동작 확인")
        void operates_with_default_max_length() {
            List<String> paths = new ArrayList<>();
            for (int i = 0; i < 500; i++) {
                paths.add("src/main/java/com/example/feature" + i + "/Service.java");
            }

            String result = GithubApiAdapter.joinPathsWithLimit(paths, GithubApiAdapter.TREE_MAX_LENGTH);

            assertThat(result.length()).isLessThanOrEqualTo(GithubApiAdapter.TREE_MAX_LENGTH);
            assertThat(result).contains("|...|");
            assertThat(result).startsWith("src/main/java/com/example/feature0/Service.java");
        }
    }
}
