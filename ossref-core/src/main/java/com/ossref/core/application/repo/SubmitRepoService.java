package com.ossref.core.application.repo;

import com.ossref.core.application.repo.classifier.ArchClassifier;
import com.ossref.core.application.repo.classifier.ConventionSignature;
import com.ossref.core.application.repo.classifier.ConventionSignatureExtractor;
import com.ossref.core.application.repo.classifier.FrameworkClassifier;
import com.ossref.core.domain.repo.GithubPort;
import com.ossref.core.domain.repo.GithubPort.GithubRepoInfo;
import com.ossref.core.domain.repo.Repo;
import com.ossref.core.domain.repo.RepoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubmitRepoService {

    private static final Pattern URL_PATTERN = Pattern.compile(
            "https?://github\\.com/([^/\\s]+)/([^/\\s.]+?)(?:\\.git)?/?$"
    );

    private static final List<String> CANDIDATE_BUILD_FILES = List.of(
            "build.gradle", "build.gradle.kts", "pom.xml",
            "package.json", "pyproject.toml", "requirements.txt",
            "go.mod", "Cargo.toml", "Gemfile", "composer.json"
    );

    private final GithubPort githubPort;
    private final RepoRepository repoRepository;
    private final ConventionSignatureExtractor signatureExtractor;
    private final FrameworkClassifier frameworkClassifier;
    private final ArchClassifier archClassifier;

    @Transactional
    public Repo submit(String url, String note) {
        Matcher m = URL_PATTERN.matcher(url == null ? "" : url.trim());
        if (!m.find()) {
            throw new IllegalArgumentException("올바른 GitHub URL이 아닙니다: " + url);
        }
        String owner = m.group(1);
        String name = m.group(2);

        GithubRepoInfo info = githubPort.getRepositoryInfo(owner, name)
                .orElseThrow(() -> new IllegalStateException(
                        "GitHub에서 정보 조회 실패: " + owner + "/" + name));

        List<String> treePaths = githubPort.fetchTreePaths(owner, name);

        List<String> buildContents = new ArrayList<>();
        for (String candidate : CANDIDATE_BUILD_FILES) {
            if (!treePaths.contains(candidate)) continue;
            githubPort.fetchFileContent(owner, name, candidate).ifPresent(buildContents::add);
            if (buildContents.size() >= 2) break;
        }

        ConventionSignature signature = signatureExtractor.extract(treePaths);
        String fw = frameworkClassifier.classify(buildContents);
        String arch = archClassifier.classify(treePaths);

        String archDescription = (note != null && !note.isBlank())
                ? note.trim()
                : composeArchDescription(arch, signature);

        log.info("submit: {}/{} → fw={}, arch={}, buildTool={}", owner, name, fw, arch, signature.buildTool());

        return repoRepository.findByOwnerAndName(owner, name)
                .map(existing -> {
                    existing.updateClassification(fw, arch, archDescription, info.description());
                    existing.updateFromGithub(
                            info.description(), info.stars(), info.lastCommit(),
                            info.tree(), info.readme(), info.topics(), info.license(),
                            info.contributors(), info.forks(), info.language()
                    );
                    return repoRepository.save(existing);
                })
                .orElseGet(() -> repoRepository.save(Repo.builder()
                        .owner(owner)
                        .name(name)
                        .url("https://github.com/" + owner + "/" + name)
                        .desc(info.description())
                        .stars(info.stars())
                        .forks(info.forks())
                        .lang(defaultIfBlank(info.language(), "unknown"))
                        .commit(info.lastCommit())
                        .tree(info.tree())
                        .readme(info.readme())
                        .topics(info.topics())
                        .license(info.license())
                        .contributors(info.contributors())
                        .fw(fw)
                        .arch(arch)
                        .archDescription(archDescription)
                        .build()));
    }

    private String composeArchDescription(String arch, ConventionSignature sig) {
        StringBuilder sb = new StringBuilder();
        sb.append("unknown".equals(arch) ? "구조 미분류" : arch + " 구조");
        sb.append(". 빌드: ").append(sig.buildTool().name().toLowerCase());
        if (sig.testConvention() != ConventionSignature.TestConvention.UNKNOWN) {
            sb.append(", 테스트: ").append(sig.testConvention().name().toLowerCase().replace('_', '-'));
        }
        if (!sig.ciTools().isEmpty()) {
            sb.append(", CI: ").append(String.join("·", sig.ciTools()));
        }
        if (!sig.styleTools().isEmpty()) {
            sb.append(", 스타일: ").append(String.join("·", sig.styleTools()));
        }
        sb.append(".");
        return sb.toString();
    }

    private String defaultIfBlank(String s, String fallback) {
        return (s == null || s.isBlank()) ? fallback : s;
    }
}
