package com.pharmastock.service;

import com.pharmastock.entity.ActivityLog;
import com.pharmastock.repository.ActivityLogRepository;
import com.pharmastock.repository.UserRepository;
import com.pharmastock.security.AppUserDetails;
import com.pharmastock.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditService {
    private final ActivityLogRepository repository;
    private final UserRepository userRepository;

    public AuditService(ActivityLogRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    /** Records an action by the currently logged-in user. */
    @Transactional
    public void log(String action, String description, String entityRef) {
        AppUserDetails d = CurrentUser.details();
        logFor(d == null ? null : d.getId(), d == null ? "system" : d.getUsername(), action, description, entityRef, currentIp());
    }

    @Transactional
    public void logFor(Long userId, String username, String action, String description, String entityRef, String ip) {
        ActivityLog log = new ActivityLog();
        if (userId != null) log.setUser(userRepository.getReferenceById(userId));
        log.setUsername(username == null ? null : (username.length() > 50 ? username.substring(0, 50) : username));
        log.setAction(action);
        log.setDescription(description.length() > 500 ? description.substring(0, 497) + "..." : description);
        log.setEntityRef(entityRef);
        log.setIpAddress(ip);
        repository.save(log);
    }

    @Transactional(readOnly = true)
    public List<ActivityLog> search(LocalDate from, LocalDate to, String q) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        return repository.search(start, end, q == null ? "" : q.trim(), org.springframework.data.domain.PageRequest.of(0, 500));
    }

    @Transactional(readOnly = true)
    public List<ActivityLog> recent() {
        return repository.findTop8ByOrderByIdDesc();
    }

    private String currentIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest().getRemoteAddr();
        }
        return null;
    }
}
