package com.ossref.api.dto;

import com.ossref.core.application.repo.UpdateRepoCommand;
import jakarta.validation.constraints.Size;

public record UpdateRepoRequest(
        @Size(max = 64) String fw,
        @Size(max = 64) String arch,
        @Size(max = 1000) String archDescription,
        @Size(max = 1000) String desc
) {
    public UpdateRepoCommand toCommand() {
        return new UpdateRepoCommand(fw, arch, archDescription, desc);
    }
}
