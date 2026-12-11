package com.addon.eventplatform.organization;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/** Stores organization profile data and the encoded password used for sign-in. */
@Entity
@Table(name = "organizations")
public class Organization {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    private String phone;
    private String passwordHash;
    private String logoUrl;
    @Column(length = 2000)
    private String description;
    private boolean active = true;

    protected Organization() {
    }

    public Organization(String name, String email, String phone, String passwordHash,
                        String logoUrl, String description) {
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.logoUrl = logoUrl;
        this.description = description;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public String getLogoUrl() { return logoUrl; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
}
