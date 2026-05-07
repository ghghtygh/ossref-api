package com.ossref.api.dto;

import com.ossref.core.application.repo.SubmitRepoCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitRepoRequest(
        @NotBlank(message = "url은 필수입니다.")
        @Size(max = 255)
        String url,

        @Size(max = 1000, message = "note는 최대 1000자까지 가능합니다.")
        String note,

        @Size(max = 64)
        String fw,

        @Size(max = 64)
        String arch,

        @Size(max = 1000)
        String archDescription
) {
    public SubmitRepoCommand toCommand() {
        return new SubmitRepoCommand(url, note, fw, arch, archDescription);
    }
}
