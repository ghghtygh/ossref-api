package com.ossref.core.domain.repo;

import java.util.List;
import java.util.Optional;

public interface GithubPort {

    Optional<GithubRepoInfo> getRepositoryInfo(String owner, String repo);

    Optional<String> fetchFileContent(String owner, String repo, String path);

    List<String> fetchTreePaths(String owner, String repo);

    record GithubRepoInfo(
            String description,
            String stars,
            String forks,
            String language,
            String lastCommit,
            String tree,
            String readme,
            String topics,
            String license,
            int contributors
    ) {}
}
