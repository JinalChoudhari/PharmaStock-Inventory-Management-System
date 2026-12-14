package com.pharmastock.service;

import com.pharmastock.dto.UserForm;
import com.pharmastock.entity.NotificationPriority;
import com.pharmastock.entity.NotificationType;
import com.pharmastock.entity.Role;
import com.pharmastock.entity.User;
import com.pharmastock.exception.BusinessException;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.RoleRepository;
import com.pharmastock.repository.UserRepository;
import com.pharmastock.security.AppUserDetails;
import com.pharmastock.security.CurrentUser;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final SessionRegistry sessionRegistry;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder,
                       AuditService auditService, NotificationService notificationService, SessionRegistry sessionRegistry) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.sessionRegistry = sessionRegistry;
    }

    /** The logged-in user as a managed entity. */
    @Transactional(readOnly = true)
    public User current() {
        Long id = CurrentUser.id();
        if (id == null) throw new BusinessException("You must be logged in");
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public List<User> list() { return userRepository.findAllByOrderByFullNameAsc(); }

    @Transactional(readOnly = true)
    public List<Role> roles() { return roleRepository.findAll(); }

    @Transactional(readOnly = true)
    public User get(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public UserForm toForm(User u) {
        UserForm f = new UserForm();
        f.setId(u.getId());
        f.setFullName(u.getFullName());
        f.setUsername(u.getUsername());
        f.setEmail(u.getEmail());
        f.setRoleId(u.getRole().getId());
        f.setActive(u.isActive());
        return f;
    }

    @Transactional
    public User save(UserForm f) {
        Role role = roleRepository.findById(f.getRoleId()).orElseThrow(() -> new BusinessException("Invalid role"));
        String username = f.getUsername().trim();
        String email = f.getEmail().trim();
        User u;
        if (f.getId() == null) {
            if (userRepository.existsByUsernameIgnoreCase(username)) throw new BusinessException("Username already exists");
            if (userRepository.existsByEmailIgnoreCase(email)) throw new BusinessException("Email already registered");
            validatePassword(f.getPassword());
            u = new User();
            u.setUsername(username);
            u.setPasswordHash(passwordEncoder.encode(f.getPassword()));
            u.setActive(f.isActive());
        } else {
            u = get(f.getId());
            userRepository.findByUsernameIgnoreCase(username).filter(o -> !o.getId().equals(u.getId()))
                    .ifPresent(o -> { throw new BusinessException("Username already exists"); });
            userRepository.findByEmailIgnoreCase(email).filter(o -> !o.getId().equals(u.getId()))
                    .ifPresent(o -> { throw new BusinessException("Email already registered"); });
            boolean self = u.getId().equals(CurrentUser.id());
            if (self && !u.getRole().getId().equals(role.getId())) throw new BusinessException("You cannot change your own role");
            if (self && !f.isActive()) throw new BusinessException("You cannot deactivate your own account");
            guardLastAdmin(u, role, f.isActive());
            u.setUsername(username);
            u.setActive(f.isActive());
        }
        u.setFullName(f.getFullName().trim());
        u.setEmail(email);
        u.setRole(role);
        boolean created = f.getId() == null;
        userRepository.save(u);
        auditService.log(created ? "USER_CREATE" : "USER_UPDATE",
                (created ? "Created user " : "Updated user ") + u.getUsername() + " (" + role.getName() + ")", "user:" + u.getId());
        if (!u.isActive()) expireSessions(u.getUsername());
        return u;
    }

    @Transactional
    public void toggleActive(Long id) {
        User u = get(id);
        if (u.getId().equals(CurrentUser.id())) throw new BusinessException("You cannot deactivate your own account");
        boolean newState = !u.isActive();
        guardLastAdmin(u, u.getRole(), newState);
        u.setActive(newState);
        userRepository.save(u);
        if (!newState) expireSessions(u.getUsername());
        auditService.log(newState ? "USER_ACTIVATE" : "USER_DEACTIVATE",
                (newState ? "Activated user " : "Deactivated user ") + u.getUsername(), "user:" + u.getId());
        notificationService.notifyRoles(Set.of("ADMIN"), NotificationType.USER_EVENT, NotificationPriority.MEDIUM,
                newState ? "User activated" : "User deactivated", "Account '" + u.getUsername() + "' was " + (newState ? "activated" : "deactivated") + " by " + CurrentUser.username(),
                "/users", null);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        validatePassword(newPassword);
        User u = get(id);
        u.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(u);
        expireSessions(u.getUsername());
        auditService.log("PASSWORD_RESET", "Password reset for user " + u.getUsername(), "user:" + u.getId());
    }

    @Transactional
    public void changeOwnPassword(String current, String newPassword, String confirm) {
        User u = current();
        if (current == null || !passwordEncoder.matches(current, u.getPasswordHash()))
            throw new BusinessException("Current password is incorrect");
        if (newPassword == null || !newPassword.equals(confirm)) throw new BusinessException("New password and confirmation do not match");
        validatePassword(newPassword);
        u.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(u);
        auditService.log("PASSWORD_CHANGE", "User changed own password", "user:" + u.getId());
    }

    @Transactional
    public void recordLogin(Long id) {
        userRepository.findById(id).ifPresent(u -> {
            u.setLastLogin(LocalDateTime.now());
            userRepository.save(u);
        });
    }

    private void validatePassword(String p) {
        if (p == null || p.length() < 8) throw new BusinessException("Password must be at least 8 characters");
        if (p.length() > 72) throw new BusinessException("Password must be at most 72 characters");
        boolean letter = p.chars().anyMatch(Character::isLetter);
        boolean digit = p.chars().anyMatch(Character::isDigit);
        if (!letter || !digit) throw new BusinessException("Password must contain at least one letter and one digit");
    }

    /** Prevents removing the last active administrator. */
    private void guardLastAdmin(User u, Role newRole, boolean newActive) {
        boolean wasActiveAdmin = u.isActive() && "ADMIN".equals(u.getRole().getName());
        boolean willBeActiveAdmin = newActive && "ADMIN".equals(newRole.getName());
        if (wasActiveAdmin && !willBeActiveAdmin && userRepository.countByRoleNameAndActiveTrue("ADMIN") <= 1)
            throw new BusinessException("At least one active administrator is required");
    }

    /** Ends live sessions of a user (used on deactivation / password reset). */
    private void expireSessions(String username) {
        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof AppUserDetails d && d.getUsername().equalsIgnoreCase(username)) {
                for (SessionInformation info : sessionRegistry.getAllSessions(principal, false)) {
                    info.expireNow();
                }
            }
        }
    }
}
