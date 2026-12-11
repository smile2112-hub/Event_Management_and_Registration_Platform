package com.addon.eventplatform.event;

import com.addon.eventplatform.organization.OrganizationPrincipal;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Coordinates event ownership, configurable event content, and capacity-safe participant registration.
 */
@Service
public class EventService {
    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{7,20}$");
    private static final Pattern COLOR_PATTERN = Pattern.compile("#[0-9a-fA-F]{6}");

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final TicketCategoryRepository categories;
    private final ObjectMapper objectMapper;

    public EventService(EventRepository events, RegistrationRepository registrations,
                        TicketCategoryRepository categories, ObjectMapper objectMapper) {
        this.events = events;
        this.registrations = registrations;
        this.categories = categories;
        this.objectMapper = objectMapper;
    }

    /** Lists only events owned by the authenticated organization. */
    @Transactional(readOnly = true)
    public List<ApiModels.EventView> list(OrganizationPrincipal principal) {
        List<ApiModels.EventView> result = new ArrayList<>();
        for (Event event : events.findAllByOrganizationIdOrderByEventDateAsc(principal.getOrganizationId())) {
            result.add(toView(event));
        }
        return result;
    }

    /** Loads an event only when its organization matches the current principal. */
    @Transactional(readOnly = true)
    public ApiModels.EventView get(OrganizationPrincipal principal, Long id) {
        return toView(ownedEvent(principal, id));
    }

    /** Creates an event and its ticket categories for the current organization. */
    @Transactional
    public ApiModels.EventView create(OrganizationPrincipal principal, ApiModels.EventRequest request) {
        validateRequest(request);
        String slug = normalizeSlug(request.slug);
        if (events.existsBySlugIgnoreCase(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That public URL is already in use");
        }
        Event event = new Event(principal.getOrganizationId(), request.name.trim(), slug);
        event.update(toData(request), slug);
        return toView(events.save(event));
    }

    /** Updates an owned event while protecting categories that already have registrations. */
    @Transactional
    public ApiModels.EventView update(OrganizationPrincipal principal, Long id, ApiModels.EventRequest request) {
        validateRequest(request);
        Event event = ownedEvent(principal, id);
        String slug = normalizeSlug(request.slug);
        if (!event.getSlug().equals(slug)
            && events.existsBySlugIgnoreCase(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That public URL is already in use");
        }

        for (TicketCategory existing : event.getTicketCategories()) {
            boolean retained = false;
            for (ApiModels.TicketCategoryRequest requested : request.ticketCategories) {
                if (existing.getId().equals(requested.id)) {
                    retained = true;
                    if (requested.quantity < registrations.countByTicketCategoryId(existing.getId())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Ticket quantity cannot be lower than registrations already received");
                    }
                    break;
                }
            }
            if (!retained && registrations.countByTicketCategoryId(existing.getId()) > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A ticket category with registrations cannot be removed");
            }
        }
        for (ApiModels.TicketCategoryRequest requested : request.ticketCategories) {
            if (requested.id != null && !categories.findByIdAndEventId(requested.id, id).isPresent()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket category does not belong to this event");
            }
        }

        event.update(toData(request), slug);
        return toView(events.save(event));
    }

    /** Deletes an event only when it has no participant registrations. */
    @Transactional
    public void delete(OrganizationPrincipal principal, Long id) {
        Event event = ownedEvent(principal, id);
        if (registrations.countByEventId(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Events with registrations cannot be deleted; unpublish the event instead");
        }
        events.delete(event);
    }

    /** Returns public content only for a published event. */
    @Transactional(readOnly = true)
    public ApiModels.EventView getPublic(String slug) {
        Event event = events.findBySlugIgnoreCaseAndPublishedTrue(slug)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published event not found"));
        return toView(event);
    }

    /** Registers a guest after locking the event and checking dates and ticket capacity. */
    @Transactional
    public ApiModels.RegistrationView register(String slug, ApiModels.RegistrationRequest request) {
        if (request.ticketCategoryId == null || request.answers == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a ticket and complete the form");
        }
        Event event = events.lockPublishedBySlug(slug)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Published event not found"));
        LocalDateTime now = LocalDateTime.now();
        if (event.getRegistrationStart() != null && now.isBefore(event.getRegistrationStart())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration has not opened yet");
        }
        if (event.getRegistrationEnd() != null && now.isAfter(event.getRegistrationEnd())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is closed");
        }
        if (event.getEventDate() != null && event.getEventDate().isBefore(now.toLocalDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is closed for past events");
        }
        if (event.getCapacity() != null && registrations.countByEventId(event.getId()) >= event.getCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event is full");
        }
        TicketCategory category = categories.lockByIdAndEventId(request.ticketCategoryId, event.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid ticket category"));
        if (registrations.countByTicketCategoryId(category.getId()) >= category.getQuantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This ticket category is full");
        }

        List<ApiModels.FormField> fields = readJson(event.getRegistrationFieldsJson(),
            new TypeReference<List<ApiModels.FormField>>() { });
        validateAnswers(fields, request.answers);
        String name = answer(request.answers, fields, "name", "full-name", "fullname");
        String email = answer(request.answers, fields, "email");
        String phone = answer(request.answers, fields, "phone");
        if (name == null || name.trim().isEmpty() || email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A valid name and email address are required");
        }

        Registration registration = new Registration(
            UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT),
            event, category, name.trim(), email.trim(), phone,
            writeJson(request.answers), now);
        return registrationView(registrations.save(registration));
    }

    /** Searches and filters participant data after verifying event ownership. */
    @Transactional(readOnly = true)
    public List<ApiModels.RegistrationView> participants(OrganizationPrincipal principal, Long eventId,
                                                          String search, Long categoryId,
                                                          LocalDateTime from, LocalDateTime to) {
        Event event = ownedEvent(principal, eventId);
        List<ApiModels.RegistrationView> result = new ArrayList<>();
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        for (Registration registration : registrations.findAllByEventIdOrderByRegisteredAtDesc(event.getId())) {
            boolean textMatches = query.isEmpty()
                || registration.getParticipantName().toLowerCase(Locale.ROOT).contains(query)
                || registration.getParticipantEmail().toLowerCase(Locale.ROOT).contains(query)
                || (registration.getParticipantPhone() != null
                    && registration.getParticipantPhone().toLowerCase(Locale.ROOT).contains(query));
            boolean categoryMatches = categoryId == null
                || registration.getTicketCategory().getId().equals(categoryId);
            boolean dateMatches = (from == null || !registration.getRegisteredAt().isBefore(from))
                && (to == null || !registration.getRegisteredAt().isAfter(to));
            if (textMatches && categoryMatches && dateMatches) {
                result.add(registrationView(registration));
            }
        }
        return result;
    }

    /** Builds organization-wide event and registration counts from owned records. */
    @Transactional(readOnly = true)
    public ApiModels.DashboardView dashboard(OrganizationPrincipal principal) {
        ApiModels.DashboardView result = new ApiModels.DashboardView();
        result.events = list(principal);
        result.totalEvents = result.events.size();
        LocalDateTime now = LocalDateTime.now();
        List<Registration> recent = new ArrayList<>();
        for (ApiModels.EventView event : result.events) {
            if (event.published && (event.eventDate == null || !event.eventDate.isBefore(now.toLocalDate()))) {
                result.activeEvents++;
            }
            result.totalRegistrations += event.registrations;
            Event eventEntity = ownedEvent(principal, event.id);
            recent.addAll(registrations.findAllByEventIdOrderByRegisteredAtDesc(eventEntity.getId()));
        }
        recent.sort((left, right) -> right.getRegisteredAt().compareTo(left.getRegisteredAt()));
        for (int i = 0; i < Math.min(5, recent.size()); i++) {
            result.recentRegistrations.add(registrationView(recent.get(i)));
        }
        return result;
    }

    /** Returns every registration for an owned event; CSV export uses this after ownership is checked. */
    @Transactional(readOnly = true)
    public List<ApiModels.RegistrationView> eventRegistrations(OrganizationPrincipal principal, Long eventId) {
        return participants(principal, eventId, null, null, null, null);
    }

    /**
     * Finds an event only within the signed-in organization's records.
     * Returning 404 for another organization's ID avoids disclosing that event exists.
     */
    private Event ownedEvent(OrganizationPrincipal principal, Long id) {
        return events.findByOrganizationIdAndId(principal.getOrganizationId(), id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
    }

    /**
     * Checks event dates, theme values, and ticket quantities before persistence.
     * Invalid requests stop here and return a client error instead of saving partial event data.
     */
    private void validateRequest(ApiModels.EventRequest request) {
        if (request.ticketCategories == null) {
            request.ticketCategories = Collections.emptyList();
        }
        if (request.sections == null) {
            request.sections = Collections.emptyList();
        }
        if (request.fields == null) {
            request.fields = Collections.emptyList();
        }
        if (request.registrationStart != null && request.registrationEnd != null
            && request.registrationEnd.isBefore(request.registrationStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Registration end must be after registration start");
        }
        if (request.themePrimary != null && !COLOR_PATTERN.matcher(request.themePrimary).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Theme color must be a six-digit hex color");
        }
        if (request.themeFont != null && !java.util.Arrays.asList("DM Sans", "Manrope", "Georgia", "Arial")
            .contains(request.themeFont)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a supported event font");
        }
        for (ApiModels.TicketCategoryRequest category : request.ticketCategories) {
            if (category.name == null || category.name.trim().isEmpty()
                || category.quantity == null || category.quantity < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ticket categories require a name and a positive quantity");
            }
        }
    }

    /**
     * Converts a public slug to lowercase and rejects characters that could make an unstable URL.
     * The normalized value is stored and used by public event routes.
     */
    private String normalizeSlug(String slug) {
        String normalized = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        if (!SLUG_PATTERN.matcher(normalized).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Public URL must use lowercase letters, numbers, and single hyphens");
        }
        return normalized;
    }

    /**
     * Copies the validated request into the internal event model and JSON columns.
     * Ticket category objects remain structured so the entity can persist their relationships.
     */
    private ApiModels.EventData toData(ApiModels.EventRequest request) {
        ApiModels.EventData data = new ApiModels.EventData();
        data.name = request.name.trim();
        data.description = request.description;
        data.category = request.category;
        data.eventDate = request.eventDate;
        data.startTime = request.startTime;
        data.endTime = request.endTime;
        data.venue = request.venue;
        data.online = request.online;
        data.contactEmail = request.contactEmail;
        data.contactPhone = request.contactPhone;
        data.bannerUrl = request.bannerUrl;
        data.themePrimary = request.themePrimary == null ? "#2f725c" : request.themePrimary;
        data.themeFont = request.themeFont == null ? "DM Sans" : request.themeFont;
        data.published = request.published;
        data.registrationStart = request.registrationStart;
        data.registrationEnd = request.registrationEnd;
        data.capacity = request.capacity;
        data.ticketCategories = request.ticketCategories;
        data.pageSectionsJson = writeJson(request.sections);
        data.registrationFieldsJson = writeJson(request.fields);
        return data;
    }

    /**
     * Builds the API event response, including ticket availability and registration state.
     * Changes here affect the dashboard, event editor, preview, and public registration page.
     */
    private ApiModels.EventView toView(Event event) {
        ApiModels.EventView view = new ApiModels.EventView();
        view.id = event.getId();
        view.name = event.getName();
        view.slug = event.getSlug();
        view.description = event.getDescription();
        view.category = event.getCategory();
        view.eventDate = event.getEventDate();
        view.startTime = event.getStartTime();
        view.endTime = event.getEndTime();
        view.venue = event.getVenue();
        view.online = event.isOnline();
        view.contactEmail = event.getContactEmail();
        view.contactPhone = event.getContactPhone();
        view.bannerUrl = event.getBannerUrl();
        view.themePrimary = event.getThemePrimary();
        view.themeFont = event.getThemeFont();
        view.published = event.isPublished();
        view.registrationStart = event.getRegistrationStart();
        view.registrationEnd = event.getRegistrationEnd();
        view.capacity = event.getCapacity();
        view.registrations = registrations.countByEventId(event.getId());
        view.sections = readJson(event.getPageSectionsJson(),
            new TypeReference<List<ApiModels.Section>>() { });
        view.fields = readJson(event.getRegistrationFieldsJson(),
            new TypeReference<List<ApiModels.FormField>>() { });
        for (TicketCategory category : event.getTicketCategories()) {
            ApiModels.TicketCategoryView categoryView = new ApiModels.TicketCategoryView();
            categoryView.id = category.getId();
            categoryView.name = category.getName();
            categoryView.quantity = category.getQuantity();
            categoryView.remaining = Math.max(0, category.getQuantity()
                - registrations.countByTicketCategoryId(category.getId()));
            view.ticketCategories.add(categoryView);
        }
        LocalDateTime now = LocalDateTime.now();
        boolean withinRegistrationWindow =
            (event.getRegistrationStart() == null || !now.isBefore(event.getRegistrationStart()))
                && (event.getRegistrationEnd() == null || !now.isAfter(event.getRegistrationEnd()))
                && (event.getEventDate() == null || !event.getEventDate().isBefore(now.toLocalDate()));
        boolean eventHasCapacity = event.getCapacity() == null || view.registrations < event.getCapacity();
        boolean ticketAvailable = view.ticketCategories.stream().anyMatch(ticket -> ticket.remaining > 0);
        view.registrationOpen = event.isPublished() && withinRegistrationWindow
            && eventHasCapacity && ticketAvailable;
        return view;
    }

    /**
     * Validates guest answers against the event's saved field definitions.
     * This server-side check prevents clients from bypassing required, email, phone, and option rules.
     */
    private void validateAnswers(List<ApiModels.FormField> fields, Map<String, Object> answers) {
        for (ApiModels.FormField field : fields) {
            if (field.id == null || field.id.trim().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event form contains an invalid field");
            }
            Object value = answers.get(field.id);
            boolean empty = value == null || (value instanceof String && ((String) value).trim().isEmpty())
                || (value instanceof List && ((List<?>) value).isEmpty());
            if (field.required && empty) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " is required");
            }
            if (empty) {
                continue;
            }
            String text = value instanceof String ? ((String) value).trim() : null;
            String type = field.type == null ? "text" : field.type.toLowerCase(Locale.ROOT);
            if ("email".equals(type) && (text == null || !EMAIL_PATTERN.matcher(text).matches())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid email");
            }
            if ("phone".equals(type) && (text == null || !PHONE_PATTERN.matcher(text).matches())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field.label + " must be a valid phone number");
            }
            if (("dropdown".equals(type) || "radio".equals(type))
                && (text == null || field.options == null || !field.options.contains(text))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a valid option for " + field.label);
            }
            if ("checkbox".equals(type) && value instanceof List && field.options != null) {
                for (Object option : (List<?>) value) {
                    if (!field.options.contains(String.valueOf(option))) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Choose valid options for " + field.label);
                    }
                }
            }
        }
    }

    /**
     * Finds a guest's standard name, email, or phone answer using common field IDs and labels.
     * These normalized values power the guest list and participant search.
     */
    private String answer(Map<String, Object> answers, List<ApiModels.FormField> fields, String... names) {
        for (ApiModels.FormField field : fields) {
            String candidate = (field.id + " " + field.label).toLowerCase(Locale.ROOT);
            for (String name : names) {
                if (candidate.contains(name) && answers.get(field.id) != null) {
                    return String.valueOf(answers.get(field.id));
                }
            }
        }
        for (String name : names) {
            Object value = answers.get(name);
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    /** Maps a saved registration to its public response without exposing persistence-only fields. */
    private ApiModels.RegistrationView registrationView(Registration registration) {
        ApiModels.RegistrationView view = new ApiModels.RegistrationView();
        view.registrationCode = registration.getRegistrationCode();
        view.participantName = registration.getParticipantName();
        view.participantEmail = registration.getParticipantEmail();
        view.participantPhone = registration.getParticipantPhone();
        view.ticketCategory = registration.getTicketCategory().getName();
        view.registeredAt = registration.getRegisteredAt();
        view.answers = readJson(registration.getAnswersJson(), new TypeReference<Map<String, Object>>() { });
        return view;
    }

    /**
     * Serializes configurable page and form data for the event JSON columns.
     * Serialization failures are surfaced so an event is never reported as saved when it was not.
     */
    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not save event data", exception);
        }
    }

    /**
     * Restores a typed page, field, or answer list from its JSON column.
     * Invalid stored JSON raises an error instead of silently returning incomplete event data.
     */
    private <T> T readJson(String value, TypeReference<T> type) {
        try {
            return objectMapper.readValue(value, type);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored event data is invalid", exception);
        }
    }
}
