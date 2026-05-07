package com.ossref.api.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("AdminTokenFilter 단위 테스트")
class AdminTokenFilterTest {

    @Test
    @DisplayName("관리자 경로가 아니면 토큰 검사 없이 통과")
    void non_admin_path_bypasses_check() throws Exception {
        AdminTokenFilter filter = new AdminTokenFilter("secret");
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/repos");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        verify(chain, times(1)).doFilter(any(), any());
        assertThat(res.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("관리자 경로 + 올바른 토큰이면 통과")
    void admin_path_with_valid_token_passes() throws Exception {
        AdminTokenFilter filter = new AdminTokenFilter("secret");
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/admin/repos");
        req.addHeader("X-Admin-Token", "secret");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        verify(chain, times(1)).doFilter(any(), any());
    }

    @Test
    @DisplayName("관리자 경로 + 잘못된 토큰이면 401")
    void admin_path_with_invalid_token_returns_401() throws Exception {
        AdminTokenFilter filter = new AdminTokenFilter("secret");
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/admin/repos");
        req.addHeader("X-Admin-Token", "wrong");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(res.getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("admin.token이 비어있으면 503으로 비활성 응답")
    void empty_configured_token_returns_503() throws Exception {
        AdminTokenFilter filter = new AdminTokenFilter("");
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/admin/repos");
        req.addHeader("X-Admin-Token", "any");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(res.getStatus()).isEqualTo(503);
    }
}
