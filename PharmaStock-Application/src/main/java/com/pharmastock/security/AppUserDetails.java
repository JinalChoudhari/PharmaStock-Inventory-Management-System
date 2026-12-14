package com.pharmastock.security;

import com.pharmastock.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

public class AppUserDetails implements UserDetails {
    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String fullName;
    private final String password;
    private final String roleName;
    private final boolean active;

    public AppUserDetails(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.fullName = user.getFullName();
        this.password = user.getPasswordHash();
        this.roleName = user.getRole().getName();
        this.active = user.isActive();
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getRoleName() { return roleName; }
    public boolean isAdmin() { return "ADMIN".equals(roleName); }
    public boolean isManagerOrAdmin() { return "ADMIN".equals(roleName) || "MANAGER".equals(roleName); }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + roleName));
    }

    @Override public String getPassword() { return password; }
    @Override public String getUsername() { return username; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return active; }

    @Override
    public boolean equals(Object o) {
        return o instanceof AppUserDetails other && username.equalsIgnoreCase(other.username);
    }

    @Override
    public int hashCode() { return username.toLowerCase().hashCode(); }
}
