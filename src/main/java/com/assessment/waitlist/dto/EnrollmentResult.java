package com.assessment.waitlist.dto;

public record EnrollmentResult(
        Status status,
        String offeringId,
        String learnerId,
        String message
) {
    public enum Status {
        ENROLLED,
        WAITLISTED,
        ALREADY_ENROLLED,
        ALREADY_WAITLISTED,
        PREREQUISITE_NOT_MET,
        INVALID_REQUEST
    }
}
