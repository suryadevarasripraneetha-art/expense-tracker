package com.expensetracker.security;

import com.expensetracker.user.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Adapter between our {@link User} entity and Spring Security's {@link UserDetails}.
 * Spring Security only understands UserDetails, so login wraps the entity in this class.
 * <p>
 * Roles become authorities with the "ROLE_" prefix (ADMIN becomes "ROLE_ADMIN"),
 * which is what {@code hasRole('ADMIN')} checks.
 */
public class AppUserDetails implements UserDetails {

    private final Long id;
    private final String email;
    private final String passwordHash;
    private final List<GrantedAuthority> authorities;
    private final boolean enabled;
    private final boolean locked;

    public AppUserDetails(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.passwordHash = user.getPasswordHash();
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        this.enabled = user.isEnabled();
        this.locked = user.isLocked();
    }

    public Long getId() {
        return id;
    }

    @Override
    public String getUsername() {
        return email; // we log in with email
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isEnabled() {
        return enabled; // false -> DisabledException at login
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked; // false -> LockedException at login (checked BEFORE the password)
    }
}
