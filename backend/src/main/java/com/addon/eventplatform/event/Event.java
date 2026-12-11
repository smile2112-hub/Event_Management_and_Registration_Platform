package com.addon.eventplatform.event;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

/** Stores one organization's event details, page definition, and ticket categories. */
@Entity
@Table(name = "events", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"slug"})
})
public class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organization_id", nullable = false)
    private Long organizationId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String slug;

    @Column(length = 4000)
    private String description;

    private String category;
    private LocalDate eventDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String venue;
    private boolean online;
    private String contactEmail;
    private String contactPhone;
    private String bannerUrl;
    private String themePrimary = "#2f725c";
    private String themeFont = "DM Sans";
    private boolean published;
    private LocalDateTime registrationStart;
    private LocalDateTime registrationEnd;
    private Integer capacity;

    @Column(length = 30000)
    private String pageSectionsJson = "[]";

    @Column(length = 30000)
    private String registrationFieldsJson = "[]";

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<TicketCategory> ticketCategories = new ArrayList<>();

    protected Event() {
    }

    public Event(Long organizationId, String name, String slug) {
        this.organizationId = organizationId;
        this.name = name;
        this.slug = slug;
    }

    /**
     * Applies normalized event data and reconciles ticket categories by ID.
     * Existing category IDs are retained so registrations keep their original ticket relationship.
     */
    public void update(ApiModels.EventData data, String slug) {
        this.name = data.name;
        this.slug = slug;
        this.description = data.description;
        this.category = data.category;
        this.eventDate = data.eventDate;
        this.startTime = data.startTime;
        this.endTime = data.endTime;
        this.venue = data.venue;
        this.online = data.online;
        this.contactEmail = data.contactEmail;
        this.contactPhone = data.contactPhone;
        this.bannerUrl = data.bannerUrl;
        this.themePrimary = data.themePrimary;
        this.themeFont = data.themeFont;
        this.published = data.published;
        this.registrationStart = data.registrationStart;
        this.registrationEnd = data.registrationEnd;
        this.capacity = data.capacity;
        this.pageSectionsJson = data.pageSectionsJson;
        this.registrationFieldsJson = data.registrationFieldsJson;
        List<TicketCategory> retained = new ArrayList<>();
        for (ApiModels.TicketCategoryRequest item : data.ticketCategories) {
            TicketCategory match = null;
            if (item.id != null) {
                for (TicketCategory existing : this.ticketCategories) {
                    if (existing.getId().equals(item.id)) {
                        match = existing;
                        break;
                    }
                }
            }
            if (match == null) {
                retained.add(new TicketCategory(this, item.name, item.quantity));
            } else {
                match.update(item.name, item.quantity);
                retained.add(match);
            }
        }
        this.ticketCategories.clear();
        this.ticketCategories.addAll(retained);
    }

    public Long getId() { return id; }
    public Long getOrganizationId() { return organizationId; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public LocalDate getEventDate() { return eventDate; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public String getVenue() { return venue; }
    public boolean isOnline() { return online; }
    public String getContactEmail() { return contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public String getBannerUrl() { return bannerUrl; }
    public String getThemePrimary() { return themePrimary; }
    public String getThemeFont() { return themeFont; }
    public boolean isPublished() { return published; }
    public LocalDateTime getRegistrationStart() { return registrationStart; }
    public LocalDateTime getRegistrationEnd() { return registrationEnd; }
    public Integer getCapacity() { return capacity; }
    public String getPageSectionsJson() { return pageSectionsJson; }
    public String getRegistrationFieldsJson() { return registrationFieldsJson; }
    public List<TicketCategory> getTicketCategories() { return ticketCategories; }
}
