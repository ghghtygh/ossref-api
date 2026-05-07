package com.ossref.core.application.repo.classifier;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

import static com.ossref.core.application.repo.classifier.ConventionSignature.BuildTool;
import static com.ossref.core.application.repo.classifier.ConventionSignature.TestConvention;

@Component
public class ConventionSignatureExtractor {

    public ConventionSignature extract(List<String> treePaths) {
        if (treePaths == null || treePaths.isEmpty()) {
            return new ConventionSignature(
                    BuildTool.UNKNOWN, TestConvention.UNKNOWN,
                    List.of(), List.of(), false, false, 0
            );
        }

        BuildTool buildTool = detectBuildTool(treePaths);
        TestConvention testConvention = detectTestConvention(treePaths);
        List<String> ciTools = detectCiTools(treePaths);
        List<String> styleTools = detectStyleTools(treePaths);
        boolean hasContributing = treePaths.stream().anyMatch(p -> p.equalsIgnoreCase("CONTRIBUTING.md"));
        boolean hasAdr = treePaths.stream().anyMatch(p -> p.toLowerCase().matches("(docs/)?adr/?.*|architecture/decisions/?.*"));
        int depth = treePaths.stream()
                .mapToInt(p -> (int) p.chars().filter(c -> c == '/').count())
                .max().orElse(0);

        return new ConventionSignature(buildTool, testConvention, ciTools, styleTools,
                hasContributing, hasAdr, depth);
    }

    private BuildTool detectBuildTool(List<String> paths) {
        if (anyMatches(paths, "build.gradle", "build.gradle.kts", "settings.gradle")) return BuildTool.GRADLE;
        if (anyMatches(paths, "pom.xml")) return BuildTool.MAVEN;
        if (anyMatches(paths, "pnpm-lock.yaml")) return BuildTool.PNPM;
        if (anyMatches(paths, "yarn.lock")) return BuildTool.YARN;
        if (anyMatches(paths, "package-lock.json", "package.json")) return BuildTool.NPM;
        if (anyMatches(paths, "pyproject.toml", "poetry.lock")) return BuildTool.POETRY;
        if (anyMatches(paths, "requirements.txt", "setup.py")) return BuildTool.PIP;
        if (anyMatches(paths, "go.mod")) return BuildTool.GO_MODULES;
        if (anyMatches(paths, "Cargo.toml")) return BuildTool.CARGO;
        return BuildTool.UNKNOWN;
    }

    private TestConvention detectTestConvention(List<String> paths) {
        if (paths.stream().anyMatch(p -> p.contains("__tests__/"))) return TestConvention.TESTS_FOLDER;
        if (paths.stream().anyMatch(p -> p.matches(".*src/test/.*"))) return TestConvention.TEST_DIRECTORY;
        if (paths.stream().anyMatch(p -> p.matches(".*\\.spec\\.(ts|js|tsx|jsx)$"))) return TestConvention.SPEC_SUFFIX;
        if (paths.stream().anyMatch(p -> p.matches(".*\\.test\\.(ts|js|tsx|jsx)$") ||
                                          p.matches(".*_test\\.go$"))) return TestConvention.SAME_DIRECTORY;
        return TestConvention.UNKNOWN;
    }

    private List<String> detectCiTools(List<String> paths) {
        List<String> tools = new ArrayList<>();
        if (paths.stream().anyMatch(p -> p.startsWith(".github/workflows/"))) tools.add("github-actions");
        if (paths.stream().anyMatch(p -> p.startsWith(".circleci/"))) tools.add("circleci");
        if (paths.stream().anyMatch(p -> p.equals(".gitlab-ci.yml"))) tools.add("gitlab-ci");
        if (paths.stream().anyMatch(p -> p.equals("Jenkinsfile"))) tools.add("jenkins");
        if (paths.stream().anyMatch(p -> p.equals(".travis.yml"))) tools.add("travis");
        return tools;
    }

    private List<String> detectStyleTools(List<String> paths) {
        List<String> tools = new ArrayList<>();
        if (anyMatches(paths, ".eslintrc", ".eslintrc.js", ".eslintrc.json", ".eslintrc.yml", "eslint.config.js")) tools.add("eslint");
        if (anyMatches(paths, ".prettierrc", ".prettierrc.json", ".prettierrc.js", "prettier.config.js")) tools.add("prettier");
        if (paths.stream().anyMatch(p -> p.contains("checkstyle"))) tools.add("checkstyle");
        if (paths.stream().anyMatch(p -> p.contains("spotless"))) tools.add("spotless");
        if (anyMatches(paths, ".rubocop.yml")) tools.add("rubocop");
        if (anyMatches(paths, "ruff.toml", ".ruff.toml")) tools.add("ruff");
        if (anyMatches(paths, ".golangci.yml", ".golangci.yaml")) tools.add("golangci-lint");
        return tools;
    }

    private boolean anyMatches(List<String> paths, String... names) {
        for (String name : names) {
            if (paths.contains(name)) return true;
        }
        return false;
    }
}
