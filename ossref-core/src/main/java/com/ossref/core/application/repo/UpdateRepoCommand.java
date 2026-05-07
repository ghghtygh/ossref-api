package com.ossref.core.application.repo;

public record UpdateRepoCommand(
        String fw,
        String arch,
        String archDescription,
        String desc
) {}
