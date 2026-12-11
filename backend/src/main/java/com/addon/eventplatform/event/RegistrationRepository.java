package com.addon.eventplatform.event;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import javax.persistence.LockModeType;

/** Queries guest registrations for capacity checks, dashboards, and participant lists. */
public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    long countByTicketCategoryId(Long ticketCategoryId);
    long countByEventId(Long eventId);
    List<Registration> findAllByEventIdOrderByRegisteredAtDesc(Long eventId);

    /**
     * Locks registrations for one ticket category during a capacity-sensitive operation.
     * Use within a transaction so concurrent updates cannot bypass the category limit.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Registration r where r.ticketCategory.id = :categoryId")
    List<Registration> lockRegistrationsForCategory(@Param("categoryId") Long categoryId);
}
