package com.pharmastock.controller;

import com.pharmastock.entity.Notification;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("notifications", notificationService.history(CurrentUser.id()));
        return "alerts/notifications";
    }

    /** Marks the notification read and jumps to the related module. */
    @GetMapping("/{id}/open")
    public String open(@PathVariable Long id) {
        Notification n = notificationService.markRead(id, CurrentUser.id());
        String link = n.getLink();
        return "redirect:" + (link != null && link.startsWith("/") && !link.startsWith("//") ? link : "/notifications");
    }

    @PostMapping("/{id}/read")
    public String read(@PathVariable Long id) {
        notificationService.markRead(id, CurrentUser.id());
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    public String readAll(RedirectAttributes ra) {
        notificationService.markAllRead(CurrentUser.id());
        ra.addFlashAttribute("success", "All notifications marked as read.");
        return "redirect:/notifications";
    }
}
