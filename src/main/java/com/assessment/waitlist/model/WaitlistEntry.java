package com.assessment.waitlist.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "waitlist_entries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_waitlist_offering_learner",
                columnNames = {"offering_id", "learner_id"}
        )
)
public class WaitlistEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offering_id", nullable = false, length = 64)
    private String offeringId;

    @Column(name = "learner_id", nullable = false, length = 64)
    private String learnerId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WaitlistEntry() {
    }

    public WaitlistEntry(String offeringId, String learnerId, Instant createdAt) {
        this.offeringId = offeringId;
        this.learnerId = learnerId;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getOfferingId() {
        return offeringId;
    }

    public String getLearnerId() {
        return learnerId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
