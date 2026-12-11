package com.addon.eventplatform.event;

import com.addon.eventplatform.organization.OrganizationPrincipal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import javax.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes organization-scoped event and participant endpoints.
 * The principal is passed to the service on every protected operation to enforce ownership.
 */
@RestController
@RequestMapping("/api/events")
public class EventController {
    private final EventService service;

    public EventController(EventService service) {
        this.service = service;
    }

    /** Lists events owned by the authenticated organization. */
    @GetMapping
    public List<ApiModels.EventView> list(@AuthenticationPrincipal OrganizationPrincipal principal) {
        return service.list(principal);
    }

    /** Creates an event for the authenticated organization. */
    @PostMapping
    public ResponseEntity<ApiModels.EventView> create(@AuthenticationPrincipal OrganizationPrincipal principal,
                                                       @Valid @RequestBody ApiModels.EventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal, request));
    }

    /** Reads an event after checking organization ownership. */
    @GetMapping("/{id}")
    public ApiModels.EventView get(@AuthenticationPrincipal OrganizationPrincipal principal,
                                   @PathVariable Long id) {
        return service.get(principal, id);
    }

    /** Updates an owned event and its configurable registration data. */
    @PutMapping("/{id}")
    public ApiModels.EventView update(@AuthenticationPrincipal OrganizationPrincipal principal,
                                      @PathVariable Long id,
                                      @Valid @RequestBody ApiModels.EventRequest request) {
        return service.update(principal, id, request);
    }

    /** Deletes an owned event when it has no registrations. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal OrganizationPrincipal principal,
                                       @PathVariable Long id) {
        service.delete(principal, id);
        return ResponseEntity.noContent().build();
    }

    /** Searches and filters participant registrations for an owned event. */
    @GetMapping("/{id}/registrations")
    public List<ApiModels.RegistrationView> participants(
        @AuthenticationPrincipal OrganizationPrincipal principal,
        @PathVariable Long id,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) LocalDate from,
        @RequestParam(required = false) LocalDate to) {
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.atTime(LocalTime.MAX);
        return service.participants(principal, id, search, categoryId, fromTime, toTime);
    }

    /** Exports the participants of an owned event as spreadsheet-safe CSV. */
    @GetMapping(value = "/{id}/registrations.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportParticipants(
        @AuthenticationPrincipal OrganizationPrincipal principal, @PathVariable Long id) {
        List<ApiModels.RegistrationView> participants = service.eventRegistrations(principal, id);
        StringBuilder csv = new StringBuilder("Registration ID,Name,Email,Phone,Ticket,Registered At\r\n");
        for (ApiModels.RegistrationView participant : participants) {
            csv.append(cell(participant.registrationCode)).append(',')
                .append(cell(participant.participantName)).append(',')
                .append(cell(participant.participantEmail)).append(',')
                .append(cell(participant.participantPhone)).append(',')
                .append(cell(participant.ticketCategory)).append(',')
                .append(cell(String.valueOf(participant.registeredAt))).append("\r\n");
        }
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"participants-" + id + ".csv\"")
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Quotes one CSV value and prefixes formula-like text before spreadsheet import.
     * This keeps participant-provided names and contact details from being treated as formulas.
     */
    private String cell(String value) {
        String safe = value == null ? "" : value;
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe;
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
