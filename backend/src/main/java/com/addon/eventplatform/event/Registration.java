package com.addon.eventplatform.event;

import java.time.LocalDateTime;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/** Persists one guest's normalized contact fields and complete submitted answers. */
@Entity
@Table(name = "registrations")
public class Registration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String registrationCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_category_id", nullable = false)
    private TicketCategory ticketCategory;

    @Column(nullable = false)
    private String participantName;

    @Column(nullable = false)
    private String participantEmail;

    private String participantPhone;

    @Column(length = 30000, nullable = false)
    private String answersJson;

    @Column(nullable = false)
    private LocalDateTime registeredAt;

    protected Registration() {
    }

    public Registration(String registrationCode, Event event, TicketCategory ticketCategory,
                        String participantName, String participantEmail, String participantPhone,
                        String answersJson, LocalDateTime registeredAt) {
        this.registrationCode = registrationCode;
        this.event = event;
        this.ticketCategory = ticketCategory;
        this.participantName = participantName;
        this.participantEmail = participantEmail;
        this.participantPhone = participantPhone;
        this.answersJson = answersJson;
        this.registeredAt = registeredAt;
    }

    public Long getId() { return id; }
    public String getRegistrationCode() { return registrationCode; }
    public Event getEvent() { return event; }
    public TicketCategory getTicketCategory() { return ticketCategory; }
    public String getParticipantName() { return participantName; }
    public String getParticipantEmail() { return participantEmail; }
    public String getParticipantPhone() { return participantPhone; }
    public String getAnswersJson() { return answersJson; }
    public LocalDateTime getRegisteredAt() { return registeredAt; }
}
