package com.ossref.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
public class AdminTokenFilter extends OncePerRequestFilter {

    private static final String ADMIN_PATH_PREFIX = "/api/admin/";
    private static final String HEADER = "X-Admin-Token";

    private final String configuredToken;

    public AdminTokenFilter(@Value("${admin.token:}") String configuredToken) {
        this.configuredToken = configuredToken;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith(ADMIN_PATH_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        if (configuredToken == null || configuredToken.isBlank()) {
            log.warn("admin.token이 설정되지 않았습니다. {} 요청 거부.", request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"ADMIN_DISABLED\",\"message\":\"admin endpoint가 비활성화되어 있습니다.\"}");
            return;
        }

        String submitted = request.getHeader(HEADER);
        if (submitted == null || !configuredToken.equals(submitted)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"X-Admin-Token 헤더가 유효하지 않습니다.\"}");
            return;
        }

        chain.doFilter(request, response);
    }
}
