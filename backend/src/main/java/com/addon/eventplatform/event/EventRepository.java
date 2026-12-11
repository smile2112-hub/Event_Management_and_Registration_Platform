package com.addon.eventplatform.event;

import java.util.List;
import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

/** Provides organization-scoped event lookups and a lock used during guest registration. */
public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findAllByOrganizationIdOrderByEventDateAsc(Long organizationId);
    Optional<Event> findByOrganizationIdAndId(Long organizationId, Long id);
    Optional<Event> findBySlugIgnoreCaseAndPublishedTrue(String slug);
    boolean existsBySlugIgnoreCase(String slug);

    /**
     * Locks the published event while a registration checks its total capacity.
     * This serializes competing sign-ups for one event so they cannot exceed the limit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.slug = :slug and e.published = true")
    Optional<Event> lockPublishedBySlug(@Param("slug") String slug);
}
