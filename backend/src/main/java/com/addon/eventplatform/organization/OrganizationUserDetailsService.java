package com.addon.eventplatform.organization;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Loads an organization account for Spring Security authentication. */
@Service
public class OrganizationUserDetailsService implements UserDetailsService {
    private final OrganizationRepository repository;

    public OrganizationUserDetailsService(OrganizationRepository repository) {
        this.repository = repository;
    }

    /** Performs a case-insensitive email lookup and reports missing accounts as authentication failures. */
    @Override
    public UserDetails loadUserByUsername(String email) {
        Organization organization = repository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("Organization account not found"));
        return new OrganizationPrincipal(organization);
    }
}
