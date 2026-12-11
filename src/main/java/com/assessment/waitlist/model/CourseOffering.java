package com.assessment.waitlist.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "course_offerings")
public class CourseOffering {

    @Id
    @Column(name = "offering_id", nullable = false, length = 64)
    private String offeringId;

    @Column(name = "course_code", nullable = false)
    private String courseCode;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private int capacity;

    protected CourseOffering() {
    }

    public CourseOffering(String offeringId, String courseCode, String title, int capacity) {
        this.offeringId = offeringId;
        this.courseCode = courseCode;
        this.title = title;
        this.capacity = capacity;
    }

    public String getOfferingId() {
        return offeringId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getTitle() {
        return title;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }
}
