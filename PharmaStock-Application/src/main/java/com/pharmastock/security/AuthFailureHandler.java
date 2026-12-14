package com.pharmastock.security;

import com.pharmastock.service.AuditService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class AuthFailureHandler extends SimpleUrlAuthenticationFailureHandler {
    private final AuditService auditService;

    public AuthFailureHandler(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException, ServletException {
        String username = request.getParameter("username");
        boolean disabled = exception instanceof DisabledException;
        auditService.logFor(null, username, "LOGIN_FAILED",
                disabled ? "Login attempt on deactivated account" : "Invalid login attempt", null, request.getRemoteAddr());
        setDefaultFailureUrl(disabled ? "/login?disabled" : "/login?error");
        super.onAuthenticationFailure(request, response, exception);
    }
}
