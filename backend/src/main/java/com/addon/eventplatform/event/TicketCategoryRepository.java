package com.addon.eventplatform.event;

import java.util.Optional;
import javax.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

/** Finds ticket categories only within their parent event and locks them during sign-up. */
public interface TicketCategoryRepository extends JpaRepository<TicketCategory, Long> {
    Optional<TicketCategory> findByIdAndEventId(Long id, Long eventId);

    /** Locks one category for the owning event so ticket capacity checks remain consistent. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TicketCategory c where c.id = :id and c.event.id = :eventId")
    Optional<TicketCategory> lockByIdAndEventId(@Param("id") Long id, @Param("eventId") Long eventId);
}
