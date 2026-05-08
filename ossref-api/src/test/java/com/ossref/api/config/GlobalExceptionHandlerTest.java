package com.ossref.api.config;

import com.ossref.api.dto.ErrorResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler 단위 테스트")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("IllegalArgumentException은 400 BAD_REQUEST + 메시지 노출")
    void illegal_argument_maps_to_400() {
        ResponseEntity<ErrorResponse> response = handler.handleIllegalArgument(
                new IllegalArgumentException("올바르지 않은 GitHub URL"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getError()).isEqualTo("BAD_REQUEST");
        assertThat(response.getBody().getMessage()).isEqualTo("올바르지 않은 GitHub URL");
    }

    @Test
    @DisplayName("IllegalStateException은 502 UPSTREAM_ERROR + 메시지 노출 (외부 의존성 문제)")
    void illegal_state_maps_to_502() {
        ResponseEntity<ErrorResponse> response = handler.handleIllegalState(
                new IllegalStateException("GitHub에서 정보 조회 실패: foo/bar"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody().getError()).isEqualTo("UPSTREAM_ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("GitHub에서 정보 조회 실패: foo/bar");
    }

    @Test
    @DisplayName("그 외 Exception은 500 INTERNAL_ERROR + 일반 메시지")
    void generic_exception_maps_to_500() {
        ResponseEntity<ErrorResponse> response = handler.handleException(new RuntimeException("내부 오류"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getError()).isEqualTo("INTERNAL_ERROR");
    }
}
