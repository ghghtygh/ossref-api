package com.ossref.core.application.repo;

public record SubmitRepoCommand(
        String url,
        String note,
        String fw,
        String arch,
        String archDescription
) {
    public static SubmitRepoCommand auto(String url, String note) {
        return new SubmitRepoCommand(url, note, null, null, null);
    }
}
