package com.pharmastock.security;

import com.pharmastock.service.AuditService;
import com.pharmastock.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class AuthSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {
    private final UserService userService;
    private final AuditService auditService;

    public AuthSuccessHandler(UserService userService, AuditService auditService) {
        this.userService = userService;
        this.auditService = auditService;
        setDefaultTargetUrl("/dashboard");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        if (authentication.getPrincipal() instanceof AppUserDetails details) {
            userService.recordLogin(details.getId());
            auditService.logFor(details.getId(), details.getUsername(), "LOGIN", "User logged in", null, request.getRemoteAddr());
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
