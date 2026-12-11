package com.addon.eventplatform.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import com.addon.eventplatform.organization.OrganizationPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class EventServiceTest {
    @Test
    void organizationCannotReadAnotherOrganizationsEvent() {
        EventRepository events = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketCategoryRepository categories = mock(TicketCategoryRepository.class);
        EventService service = new EventService(events, registrations, categories, new ObjectMapper());
        OrganizationPrincipal principal = mock(OrganizationPrincipal.class);

        when(principal.getOrganizationId()).thenReturn(12L);
        when(events.findByOrganizationIdAndId(12L, 91L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.get(principal, 91L));

        assertEquals(404, error.getStatus().value());
    }

    @Test
    void createRejectsMalformedPublicSlug() {
        EventRepository events = mock(EventRepository.class);
        EventService service = new EventService(events, mock(RegistrationRepository.class),
            mock(TicketCategoryRepository.class), new ObjectMapper());
        OrganizationPrincipal principal = mock(OrganizationPrincipal.class);
        ApiModels.EventRequest request = new ApiModels.EventRequest();
        request.name = "Annual meeting";
        request.slug = "Annual Meeting";

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.create(principal, request));

        assertEquals(400, error.getStatus().value());
        verify(events, never()).save(org.mockito.ArgumentMatchers.any(Event.class));
    }

    @Test
    void registrationRejectsRequestsWithoutATicketOrAnswers() {
        EventRepository events = mock(EventRepository.class);
        EventService service = new EventService(events, mock(RegistrationRepository.class),
            mock(TicketCategoryRepository.class), new ObjectMapper());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.register("annual-meeting", new ApiModels.RegistrationRequest()));

        assertEquals(400, error.getStatus().value());
        verify(events, never()).lockPublishedBySlug(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void registrationRejectsAnEventBeforeItsRegistrationWindowOpens() {
        EventRepository events = mock(EventRepository.class);
        TicketCategoryRepository categories = mock(TicketCategoryRepository.class);
        EventService service = new EventService(events, mock(RegistrationRepository.class),
            categories, new ObjectMapper());
        Event event = new Event(12L, "Annual meeting", "annual-meeting");
        ReflectionTestUtils.setField(event, "id", 91L);
        ReflectionTestUtils.setField(event, "published", true);
        ReflectionTestUtils.setField(event, "eventDate", LocalDate.now().plusDays(2));
        ReflectionTestUtils.setField(event, "registrationStart", LocalDateTime.now().plusDays(1));
        ApiModels.RegistrationRequest request = new ApiModels.RegistrationRequest();
        request.ticketCategoryId = 3L;
        request.answers = Collections.singletonMap("fullName", "Ada Lovelace");
        when(events.lockPublishedBySlug("annual-meeting")).thenReturn(Optional.of(event));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.register("annual-meeting", request));

        assertEquals(409, error.getStatus().value());
        verify(categories, never()).lockByIdAndEventId(3L, 91L);
    }

    @Test
    void registrationRejectsAnEventThatHasReachedItsCapacity() {
        EventRepository events = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketCategoryRepository categories = mock(TicketCategoryRepository.class);
        EventService service = new EventService(events, registrations, categories, new ObjectMapper());
        Event event = new Event(12L, "Annual meeting", "annual-meeting");
        ReflectionTestUtils.setField(event, "id", 91L);
        ReflectionTestUtils.setField(event, "published", true);
        ReflectionTestUtils.setField(event, "eventDate", LocalDate.now().plusDays(2));
        ReflectionTestUtils.setField(event, "capacity", 1);
        ApiModels.RegistrationRequest request = new ApiModels.RegistrationRequest();
        request.ticketCategoryId = 3L;
        request.answers = Collections.singletonMap("fullName", "Ada Lovelace");
        when(events.lockPublishedBySlug("annual-meeting")).thenReturn(Optional.of(event));
        when(registrations.countByEventId(91L)).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.register("annual-meeting", request));

        assertEquals(409, error.getStatus().value());
        verify(categories, never()).lockByIdAndEventId(3L, 91L);
    }

    @Test
    void registrationRejectsMissingRequiredAnswersBeforeSaving() {
        EventRepository events = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        TicketCategoryRepository categories = mock(TicketCategoryRepository.class);
        EventService service = new EventService(events, registrations, categories, new ObjectMapper());
        Event event = new Event(12L, "Annual meeting", "annual-meeting");
        ReflectionTestUtils.setField(event, "id", 91L);
        ReflectionTestUtils.setField(event, "published", true);
        ReflectionTestUtils.setField(event, "eventDate", LocalDate.now().plusDays(2));
        ReflectionTestUtils.setField(event, "registrationFieldsJson",
            "[{\"id\":\"fullName\",\"label\":\"Full name\",\"type\":\"short-text\",\"required\":true},"
                + "{\"id\":\"email\",\"label\":\"Email\",\"type\":\"email\",\"required\":true}]");
        TicketCategory category = new TicketCategory(event, "General", 10);
        ReflectionTestUtils.setField(category, "id", 3L);
        ApiModels.RegistrationRequest request = new ApiModels.RegistrationRequest();
        request.ticketCategoryId = 3L;
        request.answers = Collections.singletonMap("fullName", "Ada Lovelace");
        when(events.lockPublishedBySlug("annual-meeting")).thenReturn(Optional.of(event));
        when(categories.lockByIdAndEventId(3L, 91L)).thenReturn(Optional.of(category));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.register("annual-meeting", request));

        assertEquals(400, error.getStatus().value());
        verify(registrations, never()).save(any(Registration.class));
    }

    @Test
    void updateRejectsReducingTicketQuantityBelowExistingRegistrations() {
        EventRepository events = mock(EventRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        EventService service = new EventService(events, registrations,
            mock(TicketCategoryRepository.class), new ObjectMapper());
        OrganizationPrincipal principal = mock(OrganizationPrincipal.class);
        Event event = new Event(12L, "Annual meeting", "annual-meeting");
        ReflectionTestUtils.setField(event, "id", 91L);
        TicketCategory category = new TicketCategory(event, "General", 10);
        ReflectionTestUtils.setField(category, "id", 3L);
        event.getTicketCategories().add(category);
        ApiModels.EventRequest request = new ApiModels.EventRequest();
        request.name = "Annual meeting";
        request.slug = "annual-meeting";
        ApiModels.TicketCategoryRequest categoryRequest = new ApiModels.TicketCategoryRequest();
        categoryRequest.id = 3L;
        categoryRequest.name = "General";
        categoryRequest.quantity = 1;
        request.ticketCategories = Collections.singletonList(categoryRequest);
        when(principal.getOrganizationId()).thenReturn(12L);
        when(events.findByOrganizationIdAndId(12L, 91L)).thenReturn(Optional.of(event));
        when(registrations.countByTicketCategoryId(3L)).thenReturn(2L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.update(principal, 91L, request));

        assertEquals(409, error.getStatus().value());
        verify(events, never()).save(any(Event.class));
    }
}
