package com.ossref.core.application.repo.classifier;

import java.util.List;

public record ConventionSignature(
        BuildTool buildTool,
        TestConvention testConvention,
        List<String> ciTools,
        List<String> styleTools,
        boolean hasContributingDoc,
        boolean hasAdrFolder,
        int directoryDepth
) {
    public enum BuildTool {
        GRADLE, MAVEN, NPM, PNPM, YARN, POETRY, PIP, GO_MODULES, CARGO, UNKNOWN
    }

    public enum TestConvention {
        SAME_DIRECTORY,
        TEST_DIRECTORY,
        TESTS_FOLDER,
        SPEC_SUFFIX,
        UNKNOWN
    }
}
