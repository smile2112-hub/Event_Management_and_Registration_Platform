package com.addon.eventplatform.organization;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Provides case-insensitive email lookups for registration and authentication. */
public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    Optional<Organization> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
