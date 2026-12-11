package com.addon.eventplatform.event;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/** Stores a ticket option and its maximum registration quantity for one event. */
@Entity
@Table(name = "ticket_categories")
public class TicketCategory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer quantity;

    protected TicketCategory() {
    }

    public TicketCategory(Event event, String name, Integer quantity) {
        this.event = event;
        this.name = name;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public Event getEvent() { return event; }
    public String getName() { return name; }
    public Integer getQuantity() { return quantity; }

    /** Updates the displayed option while preserving its ID for existing registrations. */
    public void update(String name, Integer quantity) {
        this.name = name;
        this.quantity = quantity;
    }
}
