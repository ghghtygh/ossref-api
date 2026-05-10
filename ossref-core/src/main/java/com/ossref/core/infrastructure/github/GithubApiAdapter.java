package com.ossref.core.infrastructure.github;

import com.ossref.core.domain.repo.GithubPort;
import com.ossref.core.infrastructure.github.dto.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class GithubApiAdapter implements GithubPort {

    static final int TREE_MAX_LENGTH = 30000;
    static final int TREE_MAX_DEPTH = 5;
    private static final String TREE_ELLIPSIS = "|...|";

    private static final Set<String> ROOT_BUILD_FILES = Set.of(
            "build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "pom.xml",
            "package.json", "pyproject.toml", "requirements.txt", "setup.py", "setup.cfg",
            "go.mod", "Cargo.toml", "Gemfile", "composer.json"
    );

    private static final Set<String> CODE_DIRS = Set.of(
            "src", "app", "lib", "internal", "pkg", "services", "modules", "cmd",
            "core", "domain", "application", "infrastructure", "features", "packages", "apps"
    );

    private static final Set<String> CODE_EXTENSIONS = Set.of(
            ".java", ".kt", ".scala", ".groovy",
            ".ts", ".tsx", ".js", ".jsx", ".vue", ".svelte",
            ".py", ".go", ".rb", ".rs", ".php", ".swift", ".cs", ".m", ".mm", ".clj", ".ex", ".exs"
    );

    /**
     * 의존성 캐시·빌드 산출물·언어 캐시·가상환경 등 학습 가치 없는 디렉토리.
     * path의 어느 segment에라도 등장하면 그 path 전체가 트리에서 제외된다.
     * 새 패턴 발견 시 PR로 추가.
     */
    private static final Set<String> IGNORED_DIR_NAMES = Set.of(
            // dependencies
            "node_modules", "vendor", "bower_components",
            // build outputs
            "dist", "build", "out", "target",
            // python caches / envs
            "__pycache__", "venv", "env",
            // test coverage
            "coverage", "htmlcov", ".nyc_output",
            // doc site builds
            "_site", "site"
    );

    private final RestClient restClient;

    public GithubApiAdapter(@Value("${github.token:}") String token) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(15));

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://api.github.com")
                .requestFactory(requestFactory);

        if (token != null && !token.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }

        this.restClient = builder
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github.v3+json")
                .build();
    }

    @Override
    public Optional<GithubRepoInfo> getRepositoryInfo(String owner, String repo) {
        try {
            GithubRepoResponse ghRepo = fetchRepository(owner, repo);
            if (ghRepo == null) return Optional.empty();

            String stars = formatCount(ghRepo.getStargazersCount());
            String forks = formatCount(ghRepo.getForksCount());
            String lastCommit = fetchLastCommitDate(owner, repo)
                    .map(GithubApiAdapter::formatRelativeTime).orElse(null);
            List<String> treeList = fetchTreeStructure(owner, repo);
            String tree = treeList.isEmpty() ? null : joinPathsWithLimit(treeList, TREE_MAX_LENGTH);
            String readme = fetchReadme(owner, repo).orElse(null);
            String topics = (ghRepo.getTopics() != null && !ghRepo.getTopics().isEmpty())
                    ? String.join(",", ghRepo.getTopics()) : null;
            String license = (ghRepo.getLicense() != null) ? ghRepo.getLicense().getSpdxId() : null;
            int contributors = fetchContributorCount(owner, repo);
            String language = ghRepo.getLanguage();
            String description = ghRepo.getDescription();

            return Optional.of(new GithubRepoInfo(
                    description, stars, forks, language, lastCommit,
                    tree, readme, topics, license, contributors
            ));
        } catch (Exception e) {
            log.error("GitHub 레포지토리 정보 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return Optional.empty();
        }
    }

    private GithubRepoResponse fetchRepository(String owner, String repo) {
        try {
            return restClient.get()
                    .uri("/repos/{owner}/{repo}", owner, repo)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        int status = res.getStatusCode().value();
                        String reason = switch (status) {
                            case 401 -> "GitHub API 인증 실패 (토큰 무효/만료)";
                            case 403 -> "GitHub API rate limit 초과 또는 권한 부족";
                            case 404 -> "GitHub 레포 없음 또는 비공개";
                            default -> "GitHub API 오류";
                        };
                        throw new GithubApiException(reason + " [HTTP " + status + "]");
                    })
                    .body(GithubRepoResponse.class);
        } catch (GithubApiException e) {
            log.error("{}/{} 동기화 중단: {}", owner, repo, e.getMessage());
            return null;
        } catch (Exception e) {
            log.warn("GitHub API 호출 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return null;
        }
    }

    private Optional<OffsetDateTime> fetchLastCommitDate(String owner, String repo) {
        try {
            List<GithubCommitResponse> commits = restClient.get()
                    .uri("/repos/{owner}/{repo}/commits?per_page=1", owner, repo)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch commits: " + res.getStatusCode());
                    })
                    .body(new ParameterizedTypeReference<>() {});

            if (commits != null && !commits.isEmpty()) {
                return Optional.ofNullable(commits.get(0).getCommit().getCommitter().getDate());
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("커밋 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return Optional.empty();
        }
    }

    private List<String> fetchTreeStructure(String owner, String repo) {
        try {
            GithubTreeResponse treeResponse = restClient.get()
                    .uri("/repos/{owner}/{repo}/git/trees/HEAD?recursive=1", owner, repo)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch tree: " + res.getStatusCode());
                    })
                    .body(GithubTreeResponse.class);

            if (treeResponse == null || treeResponse.getTree() == null) {
                return Collections.emptyList();
            }

            return treeResponse.getTree().stream()
                    .filter(node -> !node.getPath().startsWith("."))
                    .filter(node -> node.getPath().chars().filter(c -> c == '/').count() <= TREE_MAX_DEPTH)
                    .filter(GithubApiAdapter::isMeaningfulTreeNode)
                    .map(node -> {
                        String path = node.getPath();
                        return "tree".equals(node.getType()) ? path + "/" : path;
                    })
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("트리 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 디렉토리 구조와 핵심 소스만 트리에 포함시키기 위한 화이트리스트 필터.
     * - 디렉토리(tree)는 항상 포함 (folder structure 보존)
     * - 루트의 빌드/매니페스트 파일은 포함 (어떤 빌드 도구를 쓰는지 한눈에)
     * - 코드 디렉토리(src/app/lib 등) 안의 코드 확장자 파일은 포함
     * - 그 외 (Dockerfile, LICENSE, README, MANIFEST.in, bin/run.py, data/sample 등) 제외
     */
    static boolean isMeaningfulTreeNode(GithubTreeResponse.TreeNode node) {
        String type = node.getType();
        String path = node.getPath();

        if (containsIgnoredSegment(path)) return false;

        if ("tree".equals(type)) return true;

        int firstSlash = path.indexOf('/');
        if (firstSlash < 0) {
            return ROOT_BUILD_FILES.contains(path);
        }

        String topDir = path.substring(0, firstSlash);
        if (!CODE_DIRS.contains(topDir)) return false;

        return CODE_EXTENSIONS.stream().anyMatch(path::endsWith);
    }

    static boolean containsIgnoredSegment(String path) {
        if (path == null || path.isEmpty()) return false;
        for (String seg : path.split("/")) {
            if (IGNORED_DIR_NAMES.contains(seg)) return true;
        }
        return false;
    }

    @Override
    public List<String> fetchTreePaths(String owner, String repo) {
        try {
            GithubTreeResponse treeResponse = restClient.get()
                    .uri("/repos/{owner}/{repo}/git/trees/HEAD?recursive=1", owner, repo)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch tree: " + res.getStatusCode());
                    })
                    .body(GithubTreeResponse.class);

            if (treeResponse == null || treeResponse.getTree() == null) return Collections.emptyList();
            return treeResponse.getTree().stream()
                    .map(node -> node.getPath())
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("전체 트리 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public Optional<String> fetchFileContent(String owner, String repo, String path) {
        try {
            String content = restClient.get()
                    .uri("/repos/{owner}/{repo}/contents/{path}", owner, repo, path)
                    .header(HttpHeaders.ACCEPT, "application/vnd.github.raw")
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch file: " + res.getStatusCode());
                    })
                    .body(String.class);
            return Optional.ofNullable(content);
        } catch (Exception e) {
            log.warn("파일 조회 실패 - {}/{}:{}: {}", owner, repo, path, e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<String> fetchReadme(String owner, String repo) {
        try {
            String readme = restClient.get()
                    .uri("/repos/{owner}/{repo}/readme", owner, repo)
                    .header(HttpHeaders.ACCEPT, "application/vnd.github.raw+json")
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch readme: " + res.getStatusCode());
                    })
                    .body(String.class);

            if (readme != null && readme.length() > 5000) {
                readme = readme.substring(0, 5000) + "\n\n... (truncated)";
            }
            return Optional.ofNullable(readme);
        } catch (Exception e) {
            log.warn("README 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return Optional.empty();
        }
    }

    private int fetchContributorCount(String owner, String repo) {
        try {
            List<GithubContributorResponse> contributors = restClient.get()
                    .uri("/repos/{owner}/{repo}/contributors?per_page=100&anon=true", owner, repo)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        throw new GithubApiException("Failed to fetch contributors: " + res.getStatusCode());
                    })
                    .body(new ParameterizedTypeReference<>() {});

            return contributors != null ? contributors.size() : 0;
        } catch (Exception e) {
            log.warn("컨트리뷰터 조회 실패 - {}/{}: {}", owner, repo, e.getMessage());
            return 0;
        }
    }

    /**
     * 경로를 '|'로 join하되 maxLength를 넘으면 양쪽에서 path 단위로 보존하고 가운데에 |...| 삽입.
     * - 양 끝 path는 항상 온전히 유지 (path 중간 절단 없음)
     * - 결과 길이는 maxLength 이하 보장
     * - 단일 path가 maxLength보다 크면 그 path를 substring으로 잘라 반환
     */
    static String joinPathsWithLimit(List<String> paths, int maxLength) {
        if (paths == null || paths.isEmpty()) return null;
        String full = String.join("|", paths);
        if (full.length() <= maxLength) return full;

        int budget = maxLength - TREE_ELLIPSIS.length();
        if (budget <= 0) {
            return full.substring(0, Math.min(full.length(), maxLength));
        }
        int half = budget / 2;

        StringBuilder front = new StringBuilder();
        int i = 0;
        while (i < paths.size()) {
            String p = paths.get(i);
            int candidate = front.length() + (front.length() == 0 ? 0 : 1) + p.length();
            if (candidate > half) break;
            if (front.length() > 0) front.append('|');
            front.append(p);
            i++;
        }

        StringBuilder back = new StringBuilder();
        int j = paths.size() - 1;
        while (j >= i) {
            String p = paths.get(j);
            int candidate = back.length() + (back.length() == 0 ? 0 : 1) + p.length();
            if (candidate > half) break;
            if (back.length() > 0) back.insert(0, '|');
            back.insert(0, p);
            j--;
        }

        if (front.length() == 0 && back.length() == 0) {
            return full.substring(0, Math.min(full.length(), maxLength));
        }

        return front + TREE_ELLIPSIS + back;
    }

    static String formatCount(int count) {
        if (count >= 1000) {
            double value = count / 1000.0;
            if (value == (int) value) {
                return (int) value + "k";
            }
            return String.format("%.1fk", value);
        }
        return String.valueOf(count);
    }

    static String formatRelativeTime(OffsetDateTime dateTime) {
        if (dateTime == null) return null;

        OffsetDateTime now = OffsetDateTime.now();
        long days = ChronoUnit.DAYS.between(dateTime, now);

        if (days == 0) return "오늘";
        if (days == 1) return "어제";
        if (days < 7) return days + "일 전";
        if (days < 30) return (days / 7) + "주 전";
        if (days < 365) return (days / 30) + "개월 전";
        return (days / 365) + "년 전";
    }

    static class GithubApiException extends RuntimeException {
        GithubApiException(String message) {
            super(message);
        }
    }
}
