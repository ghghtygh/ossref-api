package com.ossref.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitRepoRequest(
        @NotBlank(message = "url은 필수입니다.")
        @Size(max = 255)
        String url,

        @Size(max = 1000, message = "note는 최대 1000자까지 가능합니다.")
        String note
) {}
