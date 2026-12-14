package com.pharmastock.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Static access to the logged-in user's details. */
public final class CurrentUser {
    private CurrentUser() {}

    public static AppUserDetails details() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails d) {
            return d;
        }
        return null;
    }

    public static Long id() {
        AppUserDetails d = details();
        return d == null ? null : d.getId();
    }

    public static String username() {
        AppUserDetails d = details();
        return d == null ? "system" : d.getUsername();
    }

    public static boolean isManagerOrAdmin() {
        AppUserDetails d = details();
        return d != null && d.isManagerOrAdmin();
    }

    public static boolean isAdmin() {
        AppUserDetails d = details();
        return d != null && d.isAdmin();
    }
}
