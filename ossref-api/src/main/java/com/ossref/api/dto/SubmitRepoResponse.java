package com.ossref.api.dto;

import com.ossref.core.domain.repo.Repo;

public record SubmitRepoResponse(
        Long id,
        String owner,
        String name,
        String url,
        String fw,
        String arch,
        String archDescription
) {
    public static SubmitRepoResponse from(Repo repo) {
        return new SubmitRepoResponse(
                repo.getId(),
                repo.getOwner(),
                repo.getName(),
                repo.getUrl(),
                repo.getFw(),
                repo.getArch(),
                repo.getArchDescription()
        );
    }
}
