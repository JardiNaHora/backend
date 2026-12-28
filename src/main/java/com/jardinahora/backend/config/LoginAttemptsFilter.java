package com.jardinahora.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Recusa a tentativa antes de conferir a senha, mesmo que ela esteja certa. */
class LoginAttemptsFilter extends OncePerRequestFilter {

    private static final RequestMatcher SIGN_IN = new AntPathRequestMatcher("/sign-in", "POST");

    private final LoginAttempts attempts;
    private final String loginUrl;

    LoginAttemptsFilter(LoginAttempts attempts, String loginUrl) {
        this.attempts = attempts;
        this.loginUrl = loginUrl;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !SIGN_IN.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (attempts.blocked(request.getParameter("username"), request.getRemoteAddr())) {
            response.sendRedirect(loginUrl + "?error=limite");
            return;
        }
        chain.doFilter(request, response);
    }
}
