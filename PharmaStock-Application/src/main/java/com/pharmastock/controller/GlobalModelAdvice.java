package com.pharmastock.controller;

import com.pharmastock.entity.Notification;
import com.pharmastock.entity.PharmacyProfile;
import com.pharmastock.security.AppUserDetails;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.NotificationService;
import com.pharmastock.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.List;

/** Supplies layout data (pharmacy name, current user, notification bell) to every page. */
@ControllerAdvice(basePackages = "com.pharmastock.controller")
public class GlobalModelAdvice {
    private final ProfileService profileService;
    private final NotificationService notificationService;

    public GlobalModelAdvice(ProfileService profileService, NotificationService notificationService) {
        this.profileService = profileService;
        this.notificationService = notificationService;
    }

    private boolean skip(HttpServletRequest req) {
        return req.getRequestURI().startsWith("/api/") || CurrentUser.details() == null;
    }

    @ModelAttribute("pharmacy")
    public PharmacyProfile pharmacy(HttpServletRequest req) {
        return req.getRequestURI().startsWith("/api/") ? null : profileService.get();
    }

    @ModelAttribute("me")
    public AppUserDetails me() {
        return CurrentUser.details();
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest req) {
        return req.getRequestURI();
    }

    @ModelAttribute("unreadCount")
    public long unreadCount(HttpServletRequest req) {
        return skip(req) ? 0 : notificationService.unreadCount(CurrentUser.id());
    }

    @ModelAttribute("bellNotifications")
    public List<Notification> bell(HttpServletRequest req) {
        return skip(req) ? Collections.emptyList() : notificationService.recent(CurrentUser.id(), 6);
    }
}
