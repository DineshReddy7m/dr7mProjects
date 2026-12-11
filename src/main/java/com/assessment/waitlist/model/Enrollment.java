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
        name = "enrollments",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_enrollment_offering_learner",
                columnNames = {"offering_id", "learner_id"}
        )
)
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "offering_id", nullable = false, length = 64)
    private String offeringId;

    @Column(name = "learner_id", nullable = false, length = 64)
    private String learnerId;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    protected Enrollment() {
    }

    public Enrollment(String offeringId, String learnerId, Instant enrolledAt) {
        this.offeringId = offeringId;
        this.learnerId = learnerId;
        this.enrolledAt = enrolledAt;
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

    public Instant getEnrolledAt() {
        return enrolledAt;
    }
}
