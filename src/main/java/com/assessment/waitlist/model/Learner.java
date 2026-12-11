package com.assessment.waitlist.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "learners")
public class Learner {

    @Id
    @Column(name = "learner_id", nullable = false, length = 64)
    private String learnerId;

    @Column(nullable = false)
    private String name;

    @Column(name = "prerequisite_completed", nullable = false)
    private boolean prerequisiteCompleted;

    protected Learner() {
    }

    public Learner(String learnerId, String name, boolean prerequisiteCompleted) {
        this.learnerId = learnerId;
        this.name = name;
        this.prerequisiteCompleted = prerequisiteCompleted;
    }

    public String getLearnerId() {
        return learnerId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isPrerequisiteCompleted() {
        return prerequisiteCompleted;
    }

    public void setPrerequisiteCompleted(boolean prerequisiteCompleted) {
        this.prerequisiteCompleted = prerequisiteCompleted;
    }
}
