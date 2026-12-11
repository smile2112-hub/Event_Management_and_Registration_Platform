package com.addon.eventplatform.event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.validation.constraints.Email;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * Holds the request and response shapes used by the REST API.
 * Keep these DTOs aligned with frontend/src/App.jsx and document any contract changes in README.md.
 */
public final class ApiModels {
    private ApiModels() {
    }

    /** Input for creating an organization account; validation runs before the controller saves it. */
    public static class OrganizationRequest {
        @NotBlank public String name;
        @NotBlank @Email public String email;
        public String phone;
        @NotBlank @Size(min = 8, max = 72) public String password;
        public String logoUrl;
        public String description;
    }

    /** Credentials submitted to start an authenticated organization session. */
    public static class LoginRequest {
        @NotBlank @Email public String email;
        @NotBlank public String password;
    }

    /** Safe organization profile returned to the frontend without password data. */
    public static class OrganizationView {
        public Long id;
        public String name;
        public String email;
        public String phone;
        public String logoUrl;
        public String description;
    }

    /** Event details and nested editable page, registration, and ticket settings. */
    public static class EventRequest {
        @NotBlank public String name;
        @NotBlank public String slug;
        public String description;
        public String category;
        public LocalDate eventDate;
        public LocalTime startTime;
        public LocalTime endTime;
        public String venue;
        public boolean online;
        @Email public String contactEmail;
        public String contactPhone;
        public String bannerUrl;
        public String themePrimary;
        public String themeFont;
        public boolean published;
        public LocalDateTime registrationStart;
        public LocalDateTime registrationEnd;
        @Min(1) public Integer capacity;
        public List<Section> sections = new ArrayList<>();
        public List<FormField> fields = new ArrayList<>();
        public List<TicketCategoryRequest> ticketCategories = new ArrayList<>();
    }

    /** Internal normalized event data prepared by EventService before persistence. */
    static class EventData {
        String name;
        String description;
        String category;
        LocalDate eventDate;
        LocalTime startTime;
        LocalTime endTime;
        String venue;
        boolean online;
        String contactEmail;
        String contactPhone;
        String bannerUrl;
        String themePrimary;
        String themeFont;
        boolean published;
        LocalDateTime registrationStart;
        LocalDateTime registrationEnd;
        Integer capacity;
        String pageSectionsJson;
        String registrationFieldsJson;
        List<TicketCategoryRequest> ticketCategories;
    }

    /** Event response including ticket availability and whether registration is currently open. */
    public static class EventView {
        public Long id;
        public String name;
        public String slug;
        public String description;
        public String category;
        public LocalDate eventDate;
        public LocalTime startTime;
        public LocalTime endTime;
        public String venue;
        public boolean online;
        public String contactEmail;
        public String contactPhone;
        public String bannerUrl;
        public String themePrimary;
        public String themeFont;
        public boolean published;
        public LocalDateTime registrationStart;
        public LocalDateTime registrationEnd;
        public Integer capacity;
        public boolean registrationOpen;
        public long registrations;
        public List<Section> sections = new ArrayList<>();
        public List<FormField> fields = new ArrayList<>();
        public List<TicketCategoryView> ticketCategories = new ArrayList<>();
    }

    /** One ordered content section displayed on the public event page. */
    public static class Section {
        public String id;
        public String type;
        public String heading;
        public String content;
        public List<String> items = new ArrayList<>();
    }

    /** One guest-registration input definition and its optional choices. */
    public static class FormField {
        public String id;
        public String label;
        public String type;
        public boolean required;
        public List<String> options = new ArrayList<>();
    }

    /** Ticket-category changes submitted while creating or editing an event. */
    public static class TicketCategoryRequest {
        public Long id;
        @NotBlank public String name;
        @Min(1) public Integer quantity;
    }

    /** Ticket category response with the remaining quantity calculated by the service. */
    public static class TicketCategoryView {
        public Long id;
        public String name;
        public Integer quantity;
        public long remaining;
    }

    /** Guest answers and selected ticket submitted to the public registration endpoint. */
    public static class RegistrationRequest {
        public Long ticketCategoryId;
        public Map<String, Object> answers;
    }

    /** Saved guest registration returned to the guest list and confirmation screen. */
    public static class RegistrationView {
        public String registrationCode;
        public String participantName;
        public String participantEmail;
        public String participantPhone;
        public String ticketCategory;
        public LocalDateTime registeredAt;
        public Map<String, Object> answers;
    }

    /** Aggregate counts and recent sign-ups for one organization. */
    public static class DashboardView {
        public long totalEvents;
        public long activeEvents;
        public long totalRegistrations;
        public List<EventView> events = new ArrayList<>();
        public List<RegistrationView> recentRegistrations = new ArrayList<>();
    }
}
