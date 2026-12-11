package com.addon.eventplatform.organization;

import java.util.Collections;
import java.util.Collection;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Adapts the organization record to Spring Security's authenticated principal.
 * Controllers use the organization ID from this object to scope database access.
 */
public class OrganizationPrincipal implements UserDetails {
    private final Organization organization;

    public OrganizationPrincipal(Organization organization) {
        this.organization = organization;
    }

    /** Returns the database ID used by services to enforce organization ownership. */
    public Long getOrganizationId() {
        return organization.getId();
    }

    /** Returns the organization name for authenticated UI labels. */
    public String getOrganizationName() {
        return organization.getName();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.singletonList(new SimpleGrantedAuthority("ROLE_ORGANIZATION"));
    }

    @Override
    public String getPassword() { return organization.getPasswordHash(); }

    @Override
    public String getUsername() { return organization.getEmail(); }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return organization.isActive(); }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return organization.isActive(); }
}
